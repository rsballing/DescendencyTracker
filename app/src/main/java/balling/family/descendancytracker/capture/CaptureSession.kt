package balling.family.descendancytracker.capture

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import balling.family.descendancytracker.core.capture.CaptureField
import balling.family.descendancytracker.core.capture.CapturePlanner
import balling.family.descendancytracker.core.capture.CapturedLink
import balling.family.descendancytracker.core.capture.FieldValue
import balling.family.descendancytracker.core.model.ExternalSite
import balling.family.descendancytracker.data.UserPrefs
import balling.family.descendancytracker.di.ApplicationScope
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.json.JSONArray
import org.json.JSONObject
import javax.inject.Inject
import javax.inject.Named
import javax.inject.Singleton

/** A value Capture put into a field. [revision] tells the editor which values it has not applied yet. */
data class CapturedValue(val value: String, val revision: Long)

data class UndoRecord(val previous: Map<CaptureField, String>, val previousArmed: CaptureField?, val linkCount: Int, val message: String)

data class CaptureState(
    /** Identifies the editor instance the captures belong to. */
    val targetKey: String,
    /** Shown in the banner and notification ("Mary Ann Jones" or "new person"). */
    val targetLabel: String,
    /** Navigation route that reopens the target editor. */
    val editorRoute: String,
    val queue: List<CaptureField>,
    val isPersonQueue: Boolean,
    /** The field waiting for text; null once the queue is finished. */
    val armed: CaptureField?,
    val skipped: Set<CaptureField> = emptySet(),
    val captured: Map<CaptureField, CapturedValue> = emptyMap(),
    /** The editor's current values, published as the user types, so typed fields are never overwritten silently. */
    val editorValues: Map<CaptureField, String> = emptyMap(),
    /** The captured revision the editor had applied for each field when it published [editorValues]. */
    val editorRevisions: Map<CaptureField, Long> = emptyMap(),
    val links: List<CapturedLink> = emptyList(),
    val undo: UndoRecord? = null,
    val armedAt: Long,
    val lastActivityAt: Long,
    /** Hash of the last clipboard text consumed, so returning to the app twice does not fill twice. */
    val lastClipHash: Int? = null,
) {
    val isArmed: Boolean get() = armed != null

    /** What each field holds now: the editor's value, or a captured value the editor has not applied yet. */
    val effectiveValues: Map<CaptureField, String>
        get() = editorValues + captured.filter { (field, c) -> (editorRevisions[field] ?: 0) < c.revision }.mapValues { it.value.value }
}

/**
 * Holds the armed field or person-capture queue. It is a process-wide singleton so the
 * translucent capture activities and the editor share it, and it is saved to DataStore so it
 * survives process death. Arming ends after 15 minutes without a capture.
 */
@Singleton
class CaptureSession @Inject constructor(
    @param:Named("capture") private val store: DataStore<Preferences>,
    private val prefs: UserPrefs,
    @param:ApplicationScope private val scope: CoroutineScope,
) {
    private val key = stringPreferencesKey("session")
    private val _state = MutableStateFlow<CaptureState?>(null)
    val state: StateFlow<CaptureState?> = _state.asStateFlow()
    private var revision = System.currentTimeMillis()
    private var expiryJob: Job? = null

    init {
        // Restore synchronously so a capture activity started in a fresh process sees the armed field.
        _state.value = runBlocking { store.data.first()[key] }?.let(::decode)?.takeUnless { it.isExpired() }
        scheduleExpiry()
    }

    private fun CaptureState.isExpired(now: Long = System.currentTimeMillis()) = now - lastActivityAt > TIMEOUT_MS

    fun armField(targetKey: String, label: String, route: String, field: CaptureField, editorValues: Map<CaptureField, String>) {
        start(targetKey, label, route, listOf(field), isPersonQueue = false, editorValues, field)
    }

    fun armPerson(targetKey: String, label: String, route: String, editorValues: Map<CaptureField, String>) {
        val queue = prefs.prefs.value.captureQueue.ifEmpty { CaptureField.DEFAULT_PERSON_QUEUE }
        val first = CapturePlanner.nextEmpty(queue, editorValues) ?: queue.first()
        start(targetKey, label, route, queue, isPersonQueue = true, editorValues, first)
    }

    private fun start(
        targetKey: String, label: String, route: String, queue: List<CaptureField>, isPersonQueue: Boolean,
        editorValues: Map<CaptureField, String>, armed: CaptureField,
    ) {
        val now = System.currentTimeMillis()
        val previous = _state.value?.takeIf { it.targetKey == targetKey }
        update(
            CaptureState(
                targetKey = targetKey, targetLabel = label, editorRoute = route, queue = queue, isPersonQueue = isPersonQueue,
                armed = armed, captured = previous?.captured.orEmpty(), editorValues = editorValues,
                links = previous?.links.orEmpty(), armedAt = now, lastActivityAt = now, lastClipHash = previous?.lastClipHash,
            )
        )
    }

    /** The editor publishes its values as the user types. */
    fun updateEditorValues(targetKey: String, label: String, values: Map<CaptureField, String>, revisions: Map<CaptureField, Long>) {
        val current = _state.value ?: return
        if (current.targetKey != targetKey) return
        if (current.editorValues == values && current.editorRevisions == revisions && current.targetLabel == label) return
        update(current.copy(editorValues = values, editorRevisions = revisions, targetLabel = label), touch = false)
    }

    /** Applies fills to the target and advances the queue to the next empty field. */
    fun apply(fills: List<FieldValue>, links: List<CapturedLink>, message: String, clipHash: Int? = null) {
        val current = _state.value ?: return
        val effective = current.effectiveValues
        val previous = fills.associate { it.field to effective[it.field].orEmpty() }
        val captured = current.captured + fills.associate { it.field to CapturedValue(it.value, ++revision) }
        val newLinks = (current.links + links).distinctBy { it.url }
        var next = current.copy(
            captured = captured,
            links = newLinks,
            undo = UndoRecord(previous, current.armed, current.links.size, message),
            lastClipHash = clipHash ?: current.lastClipHash,
        )
        val armedWasFilled = current.armed != null && fills.any { it.field == current.armed }
        if (armedWasFilled && prefs.prefs.value.autoAdvance) {
            next = next.copy(armed = CapturePlanner.nextEmpty(next.queue, next.effectiveValues, next.skipped))
        } else if (armedWasFilled && !current.isPersonQueue) {
            next = next.copy(armed = null)
        }
        update(next)
    }

    fun undo(): String? {
        val current = _state.value ?: return null
        val record = current.undo ?: return null
        val captured = current.captured + record.previous.mapValues { CapturedValue(it.value, ++revision) }
        update(current.copy(captured = captured, links = current.links.take(record.linkCount), armed = record.previousArmed ?: current.armed, undo = null))
        return record.message
    }

    fun skip() {
        val current = _state.value ?: return
        val armed = current.armed ?: return
        val skipped = current.skipped + armed
        val next = current.queue.dropWhile { it != armed }.drop(1).firstOrNull { current.effectiveValues[it].isNullOrBlank() && it !in skipped }
            ?: CapturePlanner.nextEmpty(current.queue, current.effectiveValues, skipped)
        update(current.copy(skipped = skipped, armed = next))
    }

    /** Re-arms one field of the current target without discarding what was captured. */
    fun rearm(field: CaptureField) {
        val current = _state.value ?: return
        update(current.copy(armed = field, skipped = current.skipped - field))
    }

    fun markClipConsumed(hash: Int) {
        _state.value?.let { update(it.copy(lastClipHash = hash), touch = false) }
    }

    fun stop() = update(null)

    /** Ends the session if it belongs to [targetKey] (the editor saved or closed). */
    fun stopFor(targetKey: String) {
        if (_state.value?.targetKey == targetKey) stop()
    }

    private fun update(newState: CaptureState?, touch: Boolean = true) {
        val stamped = if (touch && newState != null) newState.copy(lastActivityAt = System.currentTimeMillis()) else newState
        _state.value = stamped
        scope.launch { store.edit { p -> if (stamped == null) p.remove(key) else p[key] = encode(stamped) } }
        scheduleExpiry()
    }

    private fun scheduleExpiry() {
        expiryJob?.cancel()
        val current = _state.value ?: return
        expiryJob = scope.launch {
            delay((current.lastActivityAt + TIMEOUT_MS - System.currentTimeMillis()).coerceAtLeast(0))
            if (_state.value?.lastActivityAt == current.lastActivityAt) stop()
        }
    }

    private fun encode(s: CaptureState): String = JSONObject().apply {
        put("targetKey", s.targetKey); put("targetLabel", s.targetLabel); put("editorRoute", s.editorRoute)
        put("queue", JSONArray(s.queue.map { it.name })); put("isPersonQueue", s.isPersonQueue)
        put("armed", s.armed?.name ?: JSONObject.NULL); put("skipped", JSONArray(s.skipped.map { it.name }))
        put("captured", JSONObject().apply { s.captured.forEach { (f, v) -> put(f.name, JSONObject().put("v", v.value).put("r", v.revision)) } })
        put("editorValues", JSONObject().apply { s.editorValues.forEach { (f, v) -> put(f.name, v) } })
        put("links", JSONArray(s.links.map { JSONObject().put("site", it.site.name).put("url", it.url) }))
        put("armedAt", s.armedAt); put("lastActivityAt", s.lastActivityAt); s.lastClipHash?.let { put("lastClipHash", it) }
    }.toString()

    private fun decode(text: String): CaptureState? = runCatching {
        val o = JSONObject(text)
        fun field(name: String) = CaptureField.entries.firstOrNull { it.name == name }
        fun fields(a: JSONArray) = (0 until a.length()).mapNotNull { field(a.getString(it)) }
        val captured = o.getJSONObject("captured").let { c ->
            c.keys().asSequence().mapNotNull { k -> field(k)?.let { f -> f to c.getJSONObject(k).let { CapturedValue(it.getString("v"), it.getLong("r")) } } }.toMap()
        }
        val editorValues = o.getJSONObject("editorValues").let { e -> e.keys().asSequence().mapNotNull { k -> field(k)?.let { it to e.getString(k) } }.toMap() }
        val links = o.getJSONArray("links").let { a ->
            (0 until a.length()).map { i -> a.getJSONObject(i).let { CapturedLink(ExternalSite.valueOf(it.getString("site")), it.getString("url")) } }
        }
        CaptureState(
            targetKey = o.getString("targetKey"), targetLabel = o.getString("targetLabel"), editorRoute = o.getString("editorRoute"),
            queue = fields(o.getJSONArray("queue")), isPersonQueue = o.getBoolean("isPersonQueue"),
            armed = if (o.isNull("armed")) null else field(o.getString("armed")), skipped = fields(o.getJSONArray("skipped")).toSet(),
            captured = captured, editorValues = editorValues, links = links,
            armedAt = o.getLong("armedAt"), lastActivityAt = o.getLong("lastActivityAt"),
            lastClipHash = if (o.has("lastClipHash")) o.getInt("lastClipHash") else null,
        ).also { s -> revision = maxOf(revision, s.captured.values.maxOfOrNull { it.revision } ?: 0) }
    }.getOrNull()

    companion object {
        const val TIMEOUT_MS = 15 * 60 * 1000L
    }
}
