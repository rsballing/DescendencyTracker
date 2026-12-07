package balling.family.descendancytracker.ui.editor

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import balling.family.descendancytracker.capture.CaptureSession
import balling.family.descendancytracker.capture.CaptureState
import balling.family.descendancytracker.core.capture.CaptureField
import balling.family.descendancytracker.core.model.ExternalSite
import balling.family.descendancytracker.core.model.FamilyGraph
import balling.family.descendancytracker.core.model.OrdinanceKind
import balling.family.descendancytracker.core.model.Person
import balling.family.descendancytracker.core.model.StatusChoice
import balling.family.descendancytracker.core.rules.DateOrder
import balling.family.descendancytracker.core.rules.DateSuggestions
import balling.family.descendancytracker.core.rules.DateText
import balling.family.descendancytracker.core.rules.Pids
import balling.family.descendancytracker.core.rules.PlaceLibrary
import balling.family.descendancytracker.core.rules.SpouseSealing
import balling.family.descendancytracker.core.rules.SpouseSealings
import balling.family.descendancytracker.core.rules.ChildOrdinances
import balling.family.descendancytracker.core.rules.RelationshipRules
import balling.family.descendancytracker.core.rules.ValidationException
import balling.family.descendancytracker.data.FamilyRepository
import balling.family.descendancytracker.data.Relation
import balling.family.descendancytracker.data.UserPrefs
import balling.family.descendancytracker.ui.Routes
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.UUID
import javax.inject.Inject

/** One relationship as the editor shows it: [relation] is what the other person is to the person being edited. */
data class RelationshipItem(
    val key: String,
    val relation: Relation,
    val otherName: String,
    /** The other person's record, when they have one. */
    val otherId: Long? = null,
    /** Set while the link waits for a person to be saved, or could not be made. */
    val pendingId: String? = null,
    /** The database link, once linked. */
    val linkId: Long? = null,
    val error: String? = null,
) {
    val isPending: Boolean get() = pendingId != null
}

/** A person the relationship editor can link to. */
data class Candidate(val id: Long, val name: String, val details: String)

/** The editor's state against the database, for the status line. */
data class EditorStatus(val save: SaveStatus?, val writeError: String?, val created: Boolean)

/** The opposite side of a relationship: if B is A's child, A is B's parent. */
fun Relation.inverse(): Relation = when (this) {
    Relation.PARENT -> Relation.CHILD
    Relation.CHILD -> Relation.PARENT
    Relation.SPOUSE -> Relation.SPOUSE
}

/**
 * The person editor. There is no Save: every edit is kept in the [DraftStore] at once and handed to the [Autosaver],
 * which creates the person once the existing rules are met and keeps that record up to date.
 */
@HiltViewModel
class EditorViewModel @Inject constructor(
    private val savedState: SavedStateHandle,
    private val repository: FamilyRepository,
    private val session: CaptureSession,
    private val prefs: UserPrefs,
    private val drafts: DraftStore,
    private val autosaver: Autosaver,
) : ViewModel() {
    private val routePersonId: Long? = savedState.get<Long>("personId")?.takeIf { it > 0 }
    private val routeRelation: Relation? = Relation.of(savedState.get<String>("relation"))
    private val routeRelativeId: Long? = savedState.get<Long>("relativeId")?.takeIf { it > 0 }
    private val mirror: List<Long> = savedState.get<String>("mirror")?.split(',')?.mapNotNull { it.toLongOrNull() }.orEmpty()
    private val copyChildren: Boolean = savedState.get<Boolean>("copyChildren") ?: false
    private val armOnOpen: Boolean = savedState.get<Boolean>("arm") ?: false
    /** A name typed while choosing to create this relative, so it does not have to be typed again. */
    private val routeName: String? = savedState.get<String>("name")?.trim()?.ifEmpty { null }
    /** The section to open straight away (the Family Map opens Birth for a missing birth date). */
    val directSection: String? = savedState.get<String>("section")

    /**
     * The draft's key, which also identifies this editor to the capture session. An existing person's unsaved changes
     * are found again by their record id; a new entry keeps its key through rotation and process death.
     */
    val key: String = savedState.get<String>("draft")
        ?: routePersonId?.let { id -> drafts.draftFor(id)?.key ?: "person-$id" }
        ?: savedState.get<String>("editorKey")
        ?: UUID.randomUUID().toString().also { savedState["editorKey"] = it }

    private var origin: DraftOrigin? = routeRelation?.let { r -> routeRelativeId?.let { DraftOrigin(r, PersonRef.Saved(it)) } }

    private val _form = MutableStateFlow(EditorForm())
    val form: StateFlow<EditorForm> = _form.asStateFlow()
    private val _loaded = MutableStateFlow(false)
    val loaded: StateFlow<Boolean> = _loaded.asStateFlow()
    private val _origin = MutableStateFlow(origin)

    /** Whether the entry started as a new person (its title says New person even after it is created). */
    var isNew: Boolean = routePersonId == null
        private set

    /** The capture session when it belongs to this editor. */
    val capture: StateFlow<CaptureState?> = session.state.map { it?.takeIf { s -> s.targetKey == key } }
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    val status: StateFlow<EditorStatus> = combine(autosaver.status, drafts.writeError, _form) { statuses, writeError, form ->
        EditorStatus(statuses[key], writeError, form.personId != 0L)
    }.stateIn(viewModelScope, SharingStarted.Eagerly, EditorStatus(null, null, false))

    val title: StateFlow<String> = combine(_origin, repository.graph, drafts.state) { o, graph, state ->
        val relative = o?.relative?.let { nameOf(it, graph, state) }
        when {
            !isNew -> "Edit person"
            o != null && relative != null -> "New ${o.relation.label.lowercase()} of $relative"
            else -> "New person"
        }
    }.stateIn(viewModelScope, SharingStarted.Eagerly, if (isNew) "New person" else "Edit person")

    /**
     * The FamilySearch PID of the person this new parent, child or spouse is being added to (the focus person), or
     * null when this is not a new relative or that person has no PID yet.
     */
    val relativePid: StateFlow<String?> = combine(_origin, repository.graph, drafts.state) { o, graph, state ->
        if (!isNew) return@combine null
        when (val r = o?.relative) {
            is PersonRef.Saved -> graph?.person(r.id)?.fsPid
            is PersonRef.Draft -> state.drafts[r.key]?.form?.fsPid
            null -> null
        }?.trim()?.takeIf { it.isNotEmpty() }
    }.stateIn(viewModelScope, SharingStarted.Eagerly, null)

    /** A new parent, child or spouse: the PID comes first on the form, found from the focus person's page. */
    val isNewRelative: StateFlow<Boolean> = _origin.map { isNew && it != null }
        .stateIn(viewModelScope, SharingStarted.Eagerly, isNew && origin != null)

    /** A marriage date is asked for when this entry was started as someone's spouse. */
    val askMarriage: StateFlow<Boolean> = _origin.map { it?.relation == Relation.SPOUSE }
        .stateIn(viewModelScope, SharingStarted.Eagerly, routeRelation == Relation.SPOUSE)

    /** This person's sealing to each spouse they are linked to; each marriage keeps its own status. */
    val spouseSealings: StateFlow<List<SpouseSealing>> = combine(repository.graph, _form) { graph, form ->
        if (graph == null || form.personId == 0L) emptyList() else SpouseSealings.of(graph, form.personId)
    }.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    fun setSpouseSealing(linkId: Long, choice: StatusChoice) = viewModelScope.launch { repository.setSpouseSealing(linkId, choice) }

    /** Every birth and death place in the tree, for suggesting places as they are typed. */
    val places: StateFlow<PlaceLibrary> = repository.graph.map { PlaceLibrary.of(it?.people.orEmpty()) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, PlaceLibrary.of(repository.graph.value?.people.orEmpty()))

    /** How all-number dates such as "3 4 1904" are read, from Settings. */
    /** Whether the first tap on Preferred name or PID goes to FamilySearch, from Settings. */
    val familySearchFirst: StateFlow<Boolean> = prefs.prefs.map { it.familySearchFirst }
        .stateIn(viewModelScope, SharingStarted.Eagerly, prefs.prefs.value.familySearchFirst)

    val dateOrder: StateFlow<DateOrder> = prefs.prefs.map { it.dateOrder }
        .stateIn(viewModelScope, SharingStarted.Eagerly, prefs.prefs.value.dateOrder)

    /**
     * Where the birth date wheels start: two years after the youngest sibling, else a generation after the mother's
     * or father's birth, else a generation before the oldest child. For a new relative the family it is being added to stands in for the one it does not have yet.
     */
    val suggestedBirthYear: StateFlow<Int?> = combine(repository.graph, _form, _origin) { graph, form, o -> graph?.let { suggestBirthYear(it, form.personId, o) } }
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    private fun suggestBirthYear(graph: FamilyGraph, personId: Long, o: DraftOrigin?): Int? {
        if (personId != 0L && graph.person(personId) != null) {
            DateSuggestions.birthYear(graph, personId)?.let { return it }
        }
        val relative = graph.person((o?.relative as? PersonRef.Saved)?.id) ?: return null
        return when (o?.relation) {
            Relation.PARENT -> DateSuggestions.birthYear(listOf(relative), emptyList())
            // A new child comes two years after the youngest of the children already there, else a generation after the parents.
            Relation.CHILD -> (listOf(relative) + mirror.mapNotNull(graph::person)).let { parents ->
                DateSuggestions.birthYear(emptyList(), parents, DateSuggestions.siblingsThrough(graph, parents))
            }
            // A spouse is usually of the same generation as the person they marry.
            Relation.SPOUSE -> DateSuggestions.birthYear(if (copyChildren) graph.childrenOf(relative.id) else emptyList(), emptyList())
                ?: DateText.extractYear(relative.birthDateText)
            null -> null
        }
    }

    /** This person's relationships: linked ones from the database and ones still waiting, in one list. */
    val relationships: StateFlow<List<RelationshipItem>> = combine(repository.graph, drafts.state, _form) { graph, state, form ->
        relationshipsOf(graph ?: FamilyGraph.EMPTY, state, form.personId)
    }.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    private val selfRefs: List<PersonRef> get() = listOfNotNull(PersonRef.Draft(key), _form.value.personId.takeIf { it > 0 }?.let { PersonRef.Saved(it) })

    private fun relationshipsOf(graph: FamilyGraph, state: DraftsState, personId: Long): List<RelationshipItem> {
        val linked = if (personId == 0L || graph.person(personId) == null) emptyList() else buildList {
            graph.parentLinksOf(personId).forEach { add(RelationshipItem("pc${it.id}", Relation.PARENT, graph.person(it.parentId)!!.displayName, it.parentId, linkId = it.id)) }
            graph.spouseLinksOf(personId).forEach { link ->
                graph.person(link.otherId(personId))?.let { add(RelationshipItem("s${link.id}", Relation.SPOUSE, it.displayName, it.id, linkId = link.id)) }
            }
            graph.childLinksOf(personId).forEach { add(RelationshipItem("pc${it.id}", Relation.CHILD, graph.person(it.childId)!!.displayName, it.childId, linkId = it.id)) }
        }
        val me = listOfNotNull(PersonRef.Draft(key), personId.takeIf { it > 0 }?.let { PersonRef.Saved(it) })
        val waiting = state.relationships.mapNotNull { r ->
            when {
                r.from in me -> RelationshipItem("p${r.id}", r.relation, nameOf(r.to, graph, state), (r.to as? PersonRef.Saved)?.id, pendingId = r.id, error = r.error)
                r.to in me -> RelationshipItem("p${r.id}", r.relation.inverse(), nameOf(r.from, graph, state), (r.from as? PersonRef.Saved)?.id, pendingId = r.id, error = r.error)
                else -> null
            }
        }
        return (linked + waiting).sortedBy { it.relation.ordinal }
    }

    private fun nameOf(ref: PersonRef, graph: FamilyGraph?, state: DraftsState): String = when (ref) {
        is PersonRef.Saved -> graph?.person(ref.id)?.displayName ?: state.drafts.values.firstOrNull { it.form.personId == ref.id }?.form?.preferredName ?: "(removed)"
        is PersonRef.Draft -> state.drafts[ref.key]?.form?.preferredName?.trim()?.ifBlank { null } ?: "Unnamed person"
    }

    /** For a person with one parent (linked or waiting), that parent's spouses, offered first. */
    fun parentSuggestions(): List<Candidate> {
        val graph = repository.graph.value ?: return emptyList()
        val parents = relationships.value.filter { it.relation == Relation.PARENT }.mapNotNull { it.otherId }
        if (relationships.value.count { it.relation == Relation.PARENT } != 1) return emptyList()
        return balling.family.descendancytracker.ui.person.parentSuggestions(graph, listOf(_form.value.personId), parents)
    }

    /** People who could be linked: everyone but this person and those already related, matching [query]. */
    fun candidates(query: String): List<Candidate> {
        val graph = repository.graph.value ?: return emptyList()
        val related = relationships.value.mapNotNull { it.otherId }.toSet()
        val selfId = _form.value.personId
        val q = query.trim()
        return graph.people.asSequence()
            .filter { it.id != selfId && it.id !in related }
            .filter { q.isEmpty() || it.displayName.contains(q, ignoreCase = true) || it.fsPid?.contains(q, ignoreCase = true) == true }
            .take(40)
            .map { Candidate(it.id, it.displayName, listOfNotNull(it.lifeSpan.ifEmpty { null }, it.fsPid).joinToString(" · ")) }
            .toList()
    }

    private val appliedRevisions = HashMap<CaptureField, Long>()
    private val appliedLinks = HashSet<String>()

    init {
        viewModelScope.launch {
            val state = drafts.awaitLoaded()
            val draft = state.drafts[key]
            val finishedId = state.completed[key]
            when {
                draft != null -> {
                    _form.value = draft.form
                    draft.origin?.let { origin = it; _origin.value = it }
                    isNew = routePersonId == null && (draft.form.personId == 0L || draft.key != "person-${draft.form.personId}")
                }
                routePersonId != null || finishedId != null -> {
                    val id = routePersonId ?: finishedId!!
                    val graph = repository.awaitGraph { it.person(id) != null }
                    graph.person(id)?.let { person -> _form.value = formFrom(person, graph) }
                }
                else -> _form.value = EditorForm(
                    stableUuid = savedState.get<String>("uuid") ?: UUID.randomUUID().toString().also { savedState["uuid"] = it },
                    preferredName = routeName.orEmpty(),
                )
            }
            _loaded.value = true
            // Named before it opened: kept, linked and saved like any other entry, without retyping the name.
            if (draft == null && routeName != null && _form.value.personId == 0L) commit(_form.value)
            // A named relative opened from another entry is saved straight away; it has nothing more to wait for.
            if (draft != null && draft.form.personId == 0L && !draft.form.isBlank()) autosaver.request(key)
            // After process death, restore what was typed before the captured values are layered on.
            session.state.value?.takeIf { it.targetKey == key }?.let { restored ->
                _form.update { form -> restored.editorValues.entries.fold(form) { f, (field, value) -> if (f.get(field).isEmpty()) f.with(field, value) else f } }
            }
            if (armOnOpen && isNew && prefs.prefs.value.armNewRelatives && savedState.get<Boolean>("armed") != true) {
                savedState["armed"] = true
                capturePerson()
            }
            launch { session.state.collect { s -> if (s?.targetKey == key) applyCaptured(s) } }
            // Learn the record's id as soon as the person is created, so later edits update it.
            autosaver.created.collect { created -> created[key]?.let { id -> if (_form.value.personId != id) _form.update { it.copy(personId = id) } } }
        }
    }

    private fun formFrom(person: Person, graph: FamilyGraph): EditorForm {
        val links = graph.externalLinksOf(person.id).map { PendingLink(it.id, it.site, it.value) }
        return EditorForm.from(person, graph.ordinances(person.id), links)
    }

    private fun applyCaptured(state: CaptureState) {
        var form = _form.value
        for ((field, captured) in state.captured) {
            if ((appliedRevisions[field] ?: 0) >= captured.revision) continue
            appliedRevisions[field] = captured.revision
            form = form.with(field, captured.value)
        }
        val sessionUrls = state.links.map { it.url }.toSet()
        val added = state.links.filter { it.url !in appliedLinks && form.links.none { l -> l.value.equals(it.url, true) } }
        val removed = appliedLinks - sessionUrls
        form = form.copy(links = form.links.filterNot { it.id == null && it.value in removed } + added.map { PendingLink(null, it.site, it.url) })
        appliedLinks.clear(); appliedLinks.addAll(sessionUrls)
        if (form != _form.value) commit(form) else publish()
    }

    /** Tells the session what the fields hold now, so typed values are never overwritten silently. */
    private fun publish() = session.updateEditorValues(key, label(), _form.value.captureValues(), appliedRevisions.toMap())

    private fun label(form: EditorForm = _form.value) = form.preferredName.ifBlank { if (isNew) "new person" else "this person" }

    private fun route() = Routes.editor(routePersonId, routeRelation?.name, routeRelativeId, mirror, copyChildren) + "&draft=$key"

    private fun hasRelationships() = drafts.state.value.relationships.any { r -> selfRefs.any { r.involves(it) } }

    /** Keeps [form] (on the device at once) and asks for it to be saved. A blank new form is never kept. */
    /** Whether this person died before 8, so only the sealing to parents applies. */
    private fun diedYoung(form: EditorForm): Boolean {
        val order = prefs.prefs.value.dateOrder
        return ChildOrdinances.applies(
            form.toPerson().copy(birthDateText = DateText.normalize(form.birthDate, order), deathDateText = DateText.normalize(form.deathDate, order)),
        )
    }

    val childRule: StateFlow<Boolean> = _form.map(::diedYoung).stateIn(viewModelScope, SharingStarted.Eagerly, false)

    private fun commit(entered: EditorForm) {
        // A child who died before 8: every ordinance but the sealing to parents is Not applicable, shown at once.
        val form = if (diedYoung(entered)) entered.copy(ordinances = ChildOrdinances.apply(entered.ordinances)) else entered
        _form.value = form
        publish()
        if (!_loaded.value) return
        if (form.personId == 0L && form.isBlank() && !hasRelationships()) {
            drafts.state.value.drafts[key]?.let { drafts.remove(key) }
            return
        }
        val firstKeep = drafts.draft(key) == null && form.personId == 0L
        drafts.put(key, form, origin)
        // A new relative's link to the person it was added from is kept with the entry's first value.
        if (firstKeep && origin != null && savedState.get<Boolean>("originKept") != true && routeRelativeId != null && routeRelation != null) {
            savedState["originKept"] = true
            drafts.addRelationship(
                PendingRelationship(from = PersonRef.Saved(routeRelativeId), relation = routeRelation, to = PersonRef.Draft(key), mirror = mirror, copyChildren = copyChildren)
            )
        }
        autosaver.request(key)
    }

    fun edit(transform: (EditorForm) -> EditorForm) = commit(transform(_form.value))

    fun setField(field: CaptureField, value: String) = edit { it.with(field, value) }

    /** PID paste splitting: a pasted URL or "ID: kwj1 abc" becomes "KWJ1-ABC". */
    fun setPid(value: String) = edit { it.copy(fsPid = Pids.parse(value, lenient = value.length >= 7) ?: value.uppercase()) }

    fun setOrdinance(kind: OrdinanceKind, choice: StatusChoice) = edit { it.copy(ordinances = it.ordinances.with(kind, choice.toEntry())) }

    fun armField(field: CaptureField) {
        val current = capture.value
        if (current != null && current.queue.contains(field)) session.rearm(field)
        else session.armField(key, label(), route(), field, _form.value.captureValues())
    }

    fun capturePerson() = session.armPerson(key, label(), route(), _form.value.captureValues())

    fun skip() = session.skip()
    fun stopCapture() = session.stop()
    fun undoCapture() = session.undo()

    fun addLink(site: ExternalSite, value: String) {
        if (value.isBlank()) return
        edit { it.copy(links = it.links + PendingLink(null, if (site == ExternalSite.OTHER) Pids.siteOf(value) else site, value.trim())) }
    }

    fun removeLink(link: PendingLink) = edit { it.copy(links = it.links - link) }

    /** Saves again now, after a failure. */
    fun retry() {
        drafts.retry()
        autosaver.request(key, delayMs = 0)
    }

    /**
     * Leaving the editor: anything typed is already kept. A form left blank leaves nothing behind; otherwise the save
     * runs at once instead of after the typing pause.
     */
    fun leave() {
        session.stopFor(key)
        val form = _form.value
        if (form.personId == 0L && form.isBlank() && !hasRelationships()) drafts.remove(key)
        else if (drafts.draft(key) != null) autosaver.request(key, delayMs = 0)
    }

    private fun me(): PersonRef = _form.value.personId.takeIf { it > 0 }?.let { PersonRef.Saved(it) } ?: PersonRef.Draft(key)

    /** Makes sure this entry is kept, so a relationship can point at it even before it has a name. */
    private fun keepSelf() {
        if (drafts.draft(key) == null && _form.value.personId == 0L) drafts.put(key, _form.value, origin)
    }

    /** Links [otherId] as this person's [relation]. Returns why it cannot be, or null. */
    fun addRelationship(relation: Relation, otherId: Long): String? {
        val candidate = PendingRelationship(from = me(), relation = relation, to = PersonRef.Saved(otherId))
        try {
            Autosaver.check(repository.graph.value ?: FamilyGraph.EMPTY, drafts.state.value, candidate)
        } catch (e: ValidationException) {
            return e.message
        }
        keepSelf()
        drafts.addRelationship(candidate)
        autosaver.request(null, delayMs = 0)
        return null
    }

    /**
     * Starts a new person as this person's [relation], named [name] if given, linked once both are saved. Returns the
     * new entry's key to open.
     */
    fun createRelative(relation: Relation, name: String): String {
        keepSelf()
        val newKey = UUID.randomUUID().toString()
        drafts.put(newKey, EditorForm(stableUuid = UUID.randomUUID().toString(), preferredName = name.trim()), DraftOrigin(relation, me()))
        drafts.addRelationship(PendingRelationship(from = me(), relation = relation, to = PersonRef.Draft(newKey)))
        // Its own editor opens next and saves it from there (at once on leaving), so it opens on its draft and origin.
        return newKey
    }

    /** Removes a relationship; neither person is deleted. */
    fun removeRelationship(item: RelationshipItem) {
        item.pendingId?.let { drafts.removeRelationship(it); return }
        val linkId = item.linkId ?: return
        viewModelScope.launch {
            if (item.relation == Relation.SPOUSE) repository.removeSpouse(linkId) else repository.removeParentChild(linkId)
        }
    }

    /** Changes what the other person is to this one. Returns why it cannot be, or null; on failure nothing changes. */
    fun changeRelationship(item: RelationshipItem, to: Relation, onResult: (String?) -> Unit) {
        if (to == item.relation) return onResult(null)
        item.pendingId?.let { id ->
            val r = drafts.state.value.relationships.firstOrNull { it.id == id } ?: return onResult(null)
            // Stored from whichever side started it; flip the new type back to that side's view.
            val stored = if (selfRefs.any { r.from == it }) to else to.inverse()
            val candidate = r.copy(relation = stored, error = null)
            try {
                Autosaver.check(repository.graph.value ?: FamilyGraph.EMPTY, drafts.state.value, candidate, ignoring = id)
            } catch (e: ValidationException) {
                return onResult(e.message)
            }
            drafts.updateRelationship(id) { candidate }
            autosaver.request(null, delayMs = 0)
            return onResult(null)
        }
        val linkId = item.linkId ?: return onResult(null)
        val selfId = _form.value.personId
        viewModelScope.launch {
            val graph = repository.currentGraph()
            val otherId = when (item.relation) {
                Relation.PARENT -> graph.parentLinks.firstOrNull { it.id == linkId }?.parentId
                Relation.CHILD -> graph.parentLinks.firstOrNull { it.id == linkId }?.childId
                Relation.SPOUSE -> graph.spouseLinks.firstOrNull { it.id == linkId }?.otherId(selfId)
            } ?: return@launch onResult(null)
            // Checked before the old link goes, so a change that is not allowed never loses it.
            val without = FamilyGraph(
                graph.people,
                graph.parentLinks.filterNot { item.relation != Relation.SPOUSE && it.id == linkId },
                graph.spouseLinks.filterNot { item.relation == Relation.SPOUSE && it.id == linkId },
                emptyList(),
            )
            try {
                when (to) {
                    Relation.PARENT -> RelationshipRules.validateParentChild(without, parentId = otherId, childId = selfId)
                    Relation.CHILD -> RelationshipRules.validateParentChild(without, parentId = selfId, childId = otherId)
                    Relation.SPOUSE -> RelationshipRules.validateSpouse(without, selfId, otherId)
                }
            } catch (e: ValidationException) {
                return@launch onResult(e.message)
            }
            val remove: suspend () -> Unit = { if (item.relation == Relation.SPOUSE) repository.removeSpouse(linkId) else repository.removeParentChild(linkId) }
            remove()
            repository.awaitGraph { g -> g.parentLinks.none { it.id == linkId && item.relation != Relation.SPOUSE } && g.spouseLinks.none { it.id == linkId && item.relation == Relation.SPOUSE } }
            try {
                repository.linkRelative(selfId, to, otherId)
                onResult(null)
            } catch (e: ValidationException) {
                // Put the original link back: a correction that breaks a rule changes nothing.
                runCatching { repository.linkRelative(selfId, item.relation, otherId) }
                onResult(e.message)
            }
        }
    }
}
