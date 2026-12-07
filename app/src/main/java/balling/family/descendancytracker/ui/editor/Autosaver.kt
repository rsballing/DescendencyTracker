package balling.family.descendancytracker.ui.editor

import balling.family.descendancytracker.core.model.FamilyGraph
import balling.family.descendancytracker.core.model.ParentChildLink
import balling.family.descendancytracker.core.model.Person
import balling.family.descendancytracker.core.model.SpouseLink
import balling.family.descendancytracker.core.rules.DateText
import balling.family.descendancytracker.core.rules.RelationshipRules
import balling.family.descendancytracker.core.rules.ValidationException
import balling.family.descendancytracker.data.FamilyRepository
import balling.family.descendancytracker.data.Relation
import balling.family.descendancytracker.data.UserPrefs
import balling.family.descendancytracker.di.ApplicationScope
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

/** Where an entry stands against the database. */
sealed interface SaveStatus {
    data object Saving : SaveStatus
    data object Saved : SaveStatus
    /** The entry breaks a rule; the record, if there is one, keeps its last valid version. */
    data class Invalid(val message: String) : SaveStatus
    /** Writing failed; the entry is kept for a retry. */
    data class Failed(val message: String) : SaveStatus
}

/**
 * Saves drafts as they are typed. Once an entry passes the existing validation its person is created, once, and every
 * later edit updates that same record; an edit that breaks a rule leaves the record as it was and stays in the draft.
 * Relationships waiting for a person are linked as soon as both people exist. Saves run one at a time in the
 * application scope, so leaving the screen never cuts one short.
 */
@Singleton
class Autosaver @Inject constructor(
    private val store: DraftStore,
    private val repository: FamilyRepository,
    private val prefs: UserPrefs,
    @ApplicationScope private val scope: CoroutineScope,
) {
    private val mutex = Mutex()
    private val pending = HashMap<String, Job>()

    private val _status = MutableStateFlow<Map<String, SaveStatus>>(emptyMap())
    val status: StateFlow<Map<String, SaveStatus>> = _status.asStateFlow()

    /** The record each draft became, so an open editor learns its person's id. */
    private val _created = MutableStateFlow<Map<String, Long>>(emptyMap())
    val created: StateFlow<Map<String, Long>> = _created.asStateFlow()

    init {
        // Entries left from an earlier run (the app was closed mid-entry) are saved and linked when they can be.
        scope.launch {
            store.awaitLoaded().drafts.keys.forEach { request(it, delayMs = 0) }
            request(null, delayMs = 0)
        }
    }

    /** Saves [key]'s draft shortly, after typing pauses; null only links pending relationships. */
    fun request(key: String?, delayMs: Long = 300) {
        synchronized(pending) {
            val id = key ?: LINK_ONLY
            pending[id]?.cancel()
            pending[id] = scope.launch {
                delay(delayMs)
                // Once started, a save finishes even if a newer request arrives; the newer one runs after it.
                withContext(NonCancellable) { if (key == null) mutex.withLock { finalize() } else save(key) }
            }
        }
    }

    private fun setStatus(key: String, status: SaveStatus?) =
        _status.update { if (status == null) it - key else it + (key to status) }

    private suspend fun save(key: String) = mutex.withLock {
        val draft = store.draft(key) ?: return@withLock
        val form = draft.form
        if (form.personId == 0L && form.isBlank()) {
            setStatus(key, null); return@withLock
        }
        setStatus(key, SaveStatus.Saving)
        try {
            val order = prefs.prefs.value.dateOrder
            fun date(text: String) = DateText.normalize(text, order).orEmpty()
            val toSave = form.copy(birthDate = date(form.birthDate), deathDate = date(form.deathDate), marriageDate = date(form.marriageDate))
            val id = repository.savePerson(toSave.toPerson(), toSave.ordinances)
            if (form.personId != id) {
                store.created(key, id)
                _created.update { it + (key to id) }
            }
            syncLinks(id, form.links)
            finalize()
            val origin = draft.origin
            if (origin?.relation == Relation.SPOUSE && origin.relative is PersonRef.Saved && toSave.marriageDate.isNotBlank()) {
                repository.setMarriageDateBetween(origin.relative.id, id, toSave.marriageDate)
            }
            setStatus(key, SaveStatus.Saved)
            // A complete entry needs no draft; an edit that arrived during the save keeps it.
            store.removeIfUnchanged(key, form.copy(personId = id))
        } catch (e: ValidationException) {
            setStatus(key, SaveStatus.Invalid(e.message.orEmpty()))
        } catch (e: Exception) {
            setStatus(key, SaveStatus.Failed(e.message ?: e.javaClass.simpleName))
        }
    }

    /** Matches the person's online records to the form by value: new ones are added, removed ones removed. */
    private suspend fun syncLinks(personId: Long, links: List<PendingLink>) {
        val existing = repository.currentGraph().externalLinksOf(personId)
        existing.filter { e -> links.none { it.value.equals(e.value, ignoreCase = true) } }.forEach { repository.removeExternalLink(it.id) }
        links.filter { l -> existing.none { it.value.equals(l.value, ignoreCase = true) } }.forEach { repository.addExternalLink(personId, it.site, it.value) }
    }

    private fun resolve(ref: PersonRef): Long? = when (ref) {
        is PersonRef.Saved -> ref.id
        is PersonRef.Draft -> store.draft(ref.key)?.form?.personId?.takeIf { it > 0 }
    }

    /** Links every pending relationship whose two people both exist. One that breaks a rule stays, with the reason. */
    private suspend fun finalize() {
        for (relationship in store.state.value.relationships) {
            val a = resolve(relationship.from) ?: continue
            val b = resolve(relationship.to) ?: continue
            repository.awaitGraph { it.person(a) != null && it.person(b) != null }
            try {
                repository.linkRelative(a, relationship.relation, b, relationship.mirror, relationship.copyChildren)
                store.removeRelationship(relationship.id)
            } catch (e: ValidationException) {
                val message = e.message.orEmpty()
                // Already linked (by another route, or a retried save): nothing is left to do.
                if (message.contains("already exists")) store.removeRelationship(relationship.id)
                else store.updateRelationship(relationship.id) { it.copy(error = message) }
            }
        }
    }

    companion object {
        private const val LINK_ONLY = "\u0000link"

        /**
         * Checks [candidate] against the relationship rules as if every pending relationship were already linked and
         * every unfinished person already saved, so a mistake shows when it is made rather than when it is linked.
         * Throws [ValidationException]. [ignoring] leaves out a pending relationship that [candidate] replaces.
         */
        fun check(graph: FamilyGraph, state: DraftsState, candidate: PendingRelationship, ignoring: String? = null) {
            val fake = HashMap<String, Long>()
            fun idOf(ref: PersonRef): Long = when (ref) {
                is PersonRef.Saved -> ref.id
                is PersonRef.Draft -> state.drafts[ref.key]?.form?.personId?.takeIf { it > 0 }
                    ?: fake.getOrPut(ref.key) { -1L - fake.size }
            }
            val others = state.relationships.filter { it.id != ignoring && it.id != candidate.id }
            val parentLinks = ArrayList(graph.parentLinks)
            val spouseLinks = ArrayList(graph.spouseLinks)
            others.forEachIndexed { i, r ->
                val a = idOf(r.from); val b = idOf(r.to)
                val linkId = -10_000L - i
                when (r.relation) {
                    Relation.PARENT -> parentLinks += ParentChildLink(linkId, parentId = b, childId = a)
                    Relation.CHILD -> parentLinks += ParentChildLink(linkId, parentId = a, childId = b)
                    Relation.SPOUSE -> spouseLinks += SpouseLink(linkId, personAId = a, personBId = b)
                }
            }
            val a = idOf(candidate.from)
            val b = idOf(candidate.to)
            val placeholders = fake.map { (key, id) ->
                val form = state.drafts[key]?.form
                Person(
                    id = id, preferredName = form?.preferredName?.ifBlank { null } ?: "this person",
                    confirmedNoChildren = form?.confirmedNoChildren == true, confirmedNoSpouse = form?.confirmedNoSpouse == true,
                )
            }
            // What an open editor says now counts, even if it has not been saved yet.
            val edited = state.drafts.values.map { it.form }.filter { it.personId > 0 }.associateBy { it.personId }
            val people = graph.people.map { p ->
                edited[p.id]?.let { p.copy(confirmedNoChildren = it.confirmedNoChildren, confirmedNoSpouse = it.confirmedNoSpouse) } ?: p
            }
            val hypothetical = FamilyGraph(people + placeholders, parentLinks, spouseLinks, emptyList())
            when (candidate.relation) {
                Relation.PARENT -> RelationshipRules.validateParentChild(hypothetical, parentId = b, childId = a)
                Relation.CHILD -> RelationshipRules.validateParentChild(hypothetical, parentId = a, childId = b)
                Relation.SPOUSE -> RelationshipRules.validateSpouse(hypothetical, a, b)
            }
        }
    }
}
