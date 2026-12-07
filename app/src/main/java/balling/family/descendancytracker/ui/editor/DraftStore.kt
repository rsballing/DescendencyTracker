package balling.family.descendancytracker.ui.editor

import balling.family.descendancytracker.core.model.ChildrenListed
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import balling.family.descendancytracker.core.model.ExternalSite
import balling.family.descendancytracker.core.model.OrdinanceEntry
import balling.family.descendancytracker.core.model.OrdinanceStatus
import balling.family.descendancytracker.core.model.PersonOrdinances
import balling.family.descendancytracker.core.model.ReviewedStatus
import balling.family.descendancytracker.core.model.Sex
import balling.family.descendancytracker.core.model.StewardshipStatus
import balling.family.descendancytracker.data.Relation
import balling.family.descendancytracker.di.ApplicationScope
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID
import javax.inject.Inject
import javax.inject.Named
import javax.inject.Singleton

/** Either a person already in the database or an entry still being written. */
sealed interface PersonRef {
    data class Saved(val id: Long) : PersonRef
    data class Draft(val key: String) : PersonRef
}

/**
 * A relationship chosen in the editor that is not in the database yet: [to] is the [relation] of [from] (Parent means
 * [to] is [from]'s parent). It is linked by [FamilyRepository.linkRelative][balling.family.descendancytracker.data.FamilyRepository.linkRelative]
 * as soon as both people are saved; [error] says why it could not be, when it could not.
 */
data class PendingRelationship(
    val id: String = UUID.randomUUID().toString(),
    val from: PersonRef,
    val relation: Relation,
    val to: PersonRef,
    val mirror: List<Long> = emptyList(),
    val copyChildren: Boolean = false,
    val error: String? = null,
) {
    fun involves(ref: PersonRef) = from == ref || to == ref
}

/** Where a new entry came from, for its title and date suggestions: it is the [relation] of [relative]. */
data class DraftOrigin(val relation: Relation, val relative: PersonRef)

/** An entry being written. [form]'s personId is the record once it has been created. */
data class Draft(
    val key: String,
    val form: EditorForm,
    val origin: DraftOrigin? = null,
    val updatedAt: Long = System.currentTimeMillis(),
)

data class DraftsState(
    val drafts: Map<String, Draft> = emptyMap(),
    val relationships: List<PendingRelationship> = emptyList(),
    /** Entries that were finished, by key, with the record each became; an editor reopened on one edits that record. */
    val completed: Map<String, Long> = emptyMap(),
    val loaded: Boolean = false,
)

/**
 * Every unfinished entry and every relationship still waiting to be linked, kept on the device as it is typed. A write
 * is queued after each change and the latest state is written, so a fast typist costs one write at a time; if writing
 * fails, [writeError] says so and everything stays in memory for [retry].
 */
@Singleton
class DraftStore @Inject constructor(
    @param:Named("drafts") private val store: DataStore<Preferences>,
    @ApplicationScope private val scope: CoroutineScope,
) {
    private val _state = MutableStateFlow(DraftsState())
    val state: StateFlow<DraftsState> = _state.asStateFlow()

    private val _writeError = MutableStateFlow<String?>(null)
    val writeError: StateFlow<String?> = _writeError.asStateFlow()

    private val writes = Channel<Unit>(Channel.CONFLATED)

    init {
        scope.launch {
            val saved = runCatching { store.data.first()[KEY] }.getOrNull()
            val restored = saved?.let { runCatching { decode(it) }.getOrNull() } ?: DraftsState()
            // Anything changed before loading finished is kept on top of what was on disk.
            _state.update { now ->
                restored.copy(
                    drafts = restored.drafts + now.drafts, relationships = restored.relationships + now.relationships,
                    completed = restored.completed + now.completed, loaded = true,
                )
            }
            for (unit in writes) write()
        }
    }

    suspend fun awaitLoaded(): DraftsState = state.first { it.loaded }

    /** What is on the device now: exactly what the next launch will load. */
    suspend fun readFromDisk(): DraftsState = store.data.first()[KEY]?.let(::decode) ?: DraftsState(loaded = true)

    fun draft(key: String): Draft? = _state.value.drafts[key]

    /** The draft holding unsaved changes to [personId], if any. */
    fun draftFor(personId: Long): Draft? = _state.value.drafts.values.firstOrNull { it.form.personId == personId }

    /** Keeps [form] as [key]'s draft. A record id already learned is never replaced by an older form's 0. */
    fun put(key: String, form: EditorForm, origin: DraftOrigin?) = change { s ->
        val previous = s.drafts[key]
        val id = if (form.personId == 0L) previous?.form?.personId ?: 0L else form.personId
        s.copy(drafts = s.drafts + (key to Draft(key, form.copy(personId = id), origin ?: previous?.origin)))
    }

    /** Records that [key]'s person now exists as [personId], and points its pending relationships at the record. */
    fun created(key: String, personId: Long) = change { s ->
        val draft = s.drafts[key]
        val drafts = if (draft != null) s.drafts + (key to draft.copy(form = draft.form.copy(personId = personId))) else s.drafts
        val ref = PersonRef.Draft(key)
        val saved = PersonRef.Saved(personId)
        s.copy(
            drafts = drafts.mapValues { (_, d) -> if (d.origin?.relative == ref) d.copy(origin = d.origin.copy(relative = saved)) else d },
            relationships = s.relationships.map { r ->
                r.copy(from = if (r.from == ref) saved else r.from, to = if (r.to == ref) saved else r.to)
            },
        )
    }

    /** Drops [key]'s draft when it still holds [form], so an edit made while it was being saved is never lost. */
    fun removeIfUnchanged(key: String, form: EditorForm) = change { s ->
        if (s.drafts[key]?.form != form) s
        else s.copy(drafts = s.drafts - key, completed = (s.completed - key + (key to form.personId)).entries.toList().takeLast(50).associate { it.toPair() })
    }

    /** Drops [key]'s draft and any relationship that still needs it. */
    fun remove(key: String) = change { s ->
        val ref = PersonRef.Draft(key)
        s.copy(drafts = s.drafts - key, relationships = s.relationships.filterNot { it.involves(ref) })
    }

    fun addRelationship(relationship: PendingRelationship) = change { s -> s.copy(relationships = s.relationships + relationship) }

    fun updateRelationship(id: String, transform: (PendingRelationship) -> PendingRelationship) = change { s ->
        s.copy(relationships = s.relationships.map { if (it.id == id) transform(it) else it })
    }

    fun removeRelationship(id: String) = change { s -> s.copy(relationships = s.relationships.filterNot { it.id == id }) }

    fun retry() { writes.trySend(Unit) }

    private fun change(transform: (DraftsState) -> DraftsState) {
        _state.update(transform)
        writes.trySend(Unit)
    }

    private suspend fun write() {
        val snapshot = _state.value
        if (!snapshot.loaded) return
        try {
            val text = encode(snapshot)
            store.edit { it[KEY] = text }
            _writeError.value = null
        } catch (e: Exception) {
            _writeError.value = e.message ?: e.javaClass.simpleName
        }
    }

    companion object {
        private val KEY = stringPreferencesKey("drafts_v1")

        fun encode(state: DraftsState): String = JSONObject()
            .put("drafts", JSONArray(state.drafts.values.map { it.toJson() }))
            .put("relationships", JSONArray(state.relationships.map { it.toJson() }))
            .put("completed", JSONObject(state.completed.mapValues { it.value }))
            .toString()

        fun decode(text: String): DraftsState {
            val json = JSONObject(text)
            val drafts = json.optJSONArray("drafts").objects().map { it.toDraft() }.associateBy { it.key }
            val relationships = json.optJSONArray("relationships").objects().map { it.toRelationship() }
            val completed = json.optJSONObject("completed")?.let { o -> o.keys().asSequence().associateWith { o.getLong(it) } }.orEmpty()
            return DraftsState(drafts, relationships, completed, loaded = true)
        }

        private fun JSONArray?.objects(): List<JSONObject> = if (this == null) emptyList() else (0 until length()).map { getJSONObject(it) }

        private fun PersonRef.toJson(): JSONObject = when (this) {
            is PersonRef.Saved -> JSONObject().put("id", id)
            is PersonRef.Draft -> JSONObject().put("draft", key)
        }

        private fun JSONObject.toRef(): PersonRef = if (has("draft")) PersonRef.Draft(getString("draft")) else PersonRef.Saved(getLong("id"))

        private fun Draft.toJson(): JSONObject = JSONObject()
            .put("key", key)
            .put("form", form.toJson())
            .put("updatedAt", updatedAt)
            .apply { origin?.let { put("origin", JSONObject().put("relation", it.relation.name).put("relative", it.relative.toJson())) } }

        private fun JSONObject.toDraft() = Draft(
            key = getString("key"),
            form = getJSONObject("form").toForm(),
            origin = optJSONObject("origin")?.let { DraftOrigin(Relation.valueOf(it.getString("relation")), it.getJSONObject("relative").toRef()) },
            updatedAt = optLong("updatedAt"),
        )

        private fun PendingRelationship.toJson(): JSONObject = JSONObject()
            .put("id", id).put("from", from.toJson()).put("relation", relation.name).put("to", to.toJson())
            .put("mirror", JSONArray(mirror)).put("copyChildren", copyChildren)
            .apply { error?.let { put("error", it) } }

        private fun JSONObject.toRelationship() = PendingRelationship(
            id = getString("id"),
            from = getJSONObject("from").toRef(),
            relation = Relation.valueOf(getString("relation")),
            to = getJSONObject("to").toRef(),
            mirror = optJSONArray("mirror")?.let { a -> (0 until a.length()).map { a.getLong(it) } }.orEmpty(),
            copyChildren = optBoolean("copyChildren"),
            error = optString("error").ifEmpty { null },
        )

        private fun OrdinanceEntry.toJson() = JSONObject().put("status", status.name).put("reserved", reserved)
        private fun JSONObject?.toEntry() = if (this == null) OrdinanceEntry()
        else OrdinanceEntry(OrdinanceStatus.valueOf(optString("status", OrdinanceStatus.UNKNOWN.name)), optBoolean("reserved"))

        private fun EditorForm.toJson(): JSONObject = JSONObject()
            .put("personId", personId).put("stableUuid", stableUuid).put("isRoot", isRoot)
            .put("preferredName", preferredName).put("givenNames", givenNames).put("surname", surname).put("fsPid", fsPid)
            .put("sex", sex.name).put("isLiving", isLiving)
            .put("birthDate", birthDate).put("birthPlace", birthPlace).put("deathDate", deathDate).put("deathPlace", deathPlace)
            .put("marriageDate", marriageDate).put("notes", notes)
            .put("reviewedStatus", reviewedStatus.name).put("lastReviewedOn", lastReviewedOn ?: JSONObject.NULL)
            .put("stewardship", stewardship.name)
            .put("confirmedNoChildren", confirmedNoChildren).put("confirmedNoSpouse", confirmedNoSpouse)
            .put("nonBloodRelative", nonBloodRelative).put("noMoreFindable", noMoreFindable)
            .put("childrenListed", childrenListed.name)
            .put(
                "ordinances", JSONObject()
                    .put("baptism", ordinances.baptism.toJson()).put("confirmation", ordinances.confirmation.toJson())
                    .put("initiatory", ordinances.initiatory.toJson()).put("endowment", ordinances.endowment.toJson())
                    .put("sealedToParents", ordinances.sealedToParents.toJson())
                    .put("notes", ordinances.notes ?: JSONObject.NULL),
            )
            .put("links", JSONArray(links.map { l -> JSONObject().put("id", l.id ?: JSONObject.NULL).put("site", l.site.name).put("value", l.value) }))

        private fun JSONObject.str(name: String) = optString(name, "")
        private fun JSONObject.nullableStr(name: String) = if (isNull(name)) null else optString(name).ifEmpty { null }

        private fun JSONObject.toForm(): EditorForm {
            val personId = optLong("personId")
            val o = optJSONObject("ordinances")
            return EditorForm(
                personId = personId, stableUuid = str("stableUuid"), isRoot = optBoolean("isRoot"),
                preferredName = str("preferredName"), givenNames = str("givenNames"), surname = str("surname"), fsPid = str("fsPid"),
                sex = runCatching { Sex.valueOf(str("sex")) }.getOrDefault(Sex.UNKNOWN), isLiving = optBoolean("isLiving"),
                birthDate = str("birthDate"), birthPlace = str("birthPlace"), deathDate = str("deathDate"), deathPlace = str("deathPlace"),
                marriageDate = str("marriageDate"), notes = str("notes"),
                reviewedStatus = runCatching { ReviewedStatus.valueOf(str("reviewedStatus")) }.getOrDefault(ReviewedStatus.NOT_REVIEWED),
                lastReviewedOn = nullableStr("lastReviewedOn"),
                stewardship = runCatching { StewardshipStatus.valueOf(str("stewardship")) }.getOrDefault(StewardshipStatus.UNASSIGNED),
                confirmedNoChildren = optBoolean("confirmedNoChildren"), confirmedNoSpouse = optBoolean("confirmedNoSpouse"),
                nonBloodRelative = optBoolean("nonBloodRelative"), noMoreFindable = optBoolean("noMoreFindable"),
                childrenListed = runCatching { ChildrenListed.valueOf(str("childrenListed")) }.getOrDefault(ChildrenListed.UNKNOWN),
                ordinances = PersonOrdinances(
                    personId,
                    baptism = o?.optJSONObject("baptism").toEntry(), confirmation = o?.optJSONObject("confirmation").toEntry(),
                    initiatory = o?.optJSONObject("initiatory").toEntry(), endowment = o?.optJSONObject("endowment").toEntry(),
                    sealedToParents = o?.optJSONObject("sealedToParents").toEntry(),
                    notes = o?.nullableStr("notes"),
                ),
                links = optJSONArray("links").objects().map { l ->
                    PendingLink(
                        if (l.isNull("id")) null else l.getLong("id"),
                        runCatching { ExternalSite.valueOf(l.getString("site")) }.getOrDefault(ExternalSite.OTHER),
                        l.getString("value"),
                    )
                },
            )
        }
    }
}
