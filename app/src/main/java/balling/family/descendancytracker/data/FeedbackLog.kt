package balling.family.descendancytracker.data

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import balling.family.descendancytracker.di.ApplicationScope
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID
import javax.inject.Inject
import javax.inject.Named
import javax.inject.Singleton

enum class FeedbackKind(val label: String, val plural: String) {
    BUG("Bug report", "Bug reports"),
    FEATURE("Feature request", "Feature requests"),
}

data class FeedbackEntry(
    val id: String = UUID.randomUUID().toString(),
    val kind: FeedbackKind,
    val text: String,
    val createdAt: Long = System.currentTimeMillis(),
    val appVersion: String = "",
    val done: Boolean = false,
)

/**
 * Bugs and feature requests noted on this device. Kept apart from the family data, so importing a backup or deleting
 * all data leaves them alone.
 */
@Singleton
class FeedbackLog @Inject constructor(
    @param:Named("feedback") private val store: DataStore<Preferences>,
    @ApplicationScope scope: CoroutineScope,
) {
    /** Newest first. */
    val entries: StateFlow<List<FeedbackEntry>> =
        store.data.map { p -> decode(p[KEY]).sortedByDescending { it.createdAt } }
            .stateIn(scope, SharingStarted.Eagerly, emptyList())

    /** Adds [entry], or replaces the one with its id. */
    suspend fun put(entry: FeedbackEntry) = change { all -> all.filterNot { it.id == entry.id } + entry }

    suspend fun setDone(id: String, done: Boolean) = change { all -> all.map { if (it.id == id) it.copy(done = done) else it } }

    suspend fun remove(id: String) = change { all -> all.filterNot { it.id == id } }

    private suspend fun change(transform: (List<FeedbackEntry>) -> List<FeedbackEntry>) {
        store.edit { p -> p[KEY] = encode(transform(decode(p[KEY]))) }
    }

    companion object {
        private val KEY = stringPreferencesKey("feedback_v1")

        private fun encode(entries: List<FeedbackEntry>): String = JSONArray(
            entries.map {
                JSONObject().put("id", it.id).put("kind", it.kind.name).put("text", it.text)
                    .put("createdAt", it.createdAt).put("appVersion", it.appVersion).put("done", it.done)
            },
        ).toString()

        private fun decode(text: String?): List<FeedbackEntry> {
            if (text == null) return emptyList()
            val array = JSONArray(text)
            return (0 until array.length()).map { array.getJSONObject(it) }.map { o ->
                FeedbackEntry(
                    id = o.getString("id"),
                    kind = FeedbackKind.valueOf(o.getString("kind")),
                    text = o.getString("text"),
                    createdAt = o.optLong("createdAt"),
                    appVersion = o.optString("appVersion"),
                    done = o.optBoolean("done"),
                )
            }
        }
    }
}
