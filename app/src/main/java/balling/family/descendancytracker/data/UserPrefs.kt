package balling.family.descendancytracker.data

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import balling.family.descendancytracker.core.capture.CaptureField
import balling.family.descendancytracker.core.rules.DateOrder
import balling.family.descendancytracker.di.ApplicationScope
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject
import javax.inject.Named
import javax.inject.Singleton

enum class ThemeMode(val label: String) { SYSTEM("System"), LIGHT("Light"), DARK("Dark") }

/** The app's colour presets. Midnight is always dark; the others follow [ThemeMode]. */
enum class ThemePalette(val label: String, val alwaysDark: Boolean = false) {
    ULTRAMARINE("Ultramarine"),
    BLACKBERRY("Blackberry"),
    CANYON("Canyon"),
    FOREST("Forest"),
    HARBOR("Harbor"),
    GRAPHITE("Graphite"),
    SLATE("Slate"),
    CHARCOAL("Charcoal", alwaysDark = true),
    MIDNIGHT("Midnight", alwaysDark = true),
}

data class Prefs(
    val theme: ThemeMode = ThemeMode.SYSTEM,
    val palette: ThemePalette = ThemePalette.ULTRAMARINE,
    val pinned: List<Long> = emptyList(),
    val recent: List<Long> = emptyList(),
    val captureQueue: List<CaptureField> = CaptureField.DEFAULT_PERSON_QUEUE,
    val autoAdvance: Boolean = true,
    val armNewRelatives: Boolean = true,
    /** The first tap on Preferred name or PID opens FamilySearch (and waits for the copied text); later taps type. */
    val familySearchFirst: Boolean = true,
    val dateOrder: DateOrder = DateOrder.DAY_MONTH_YEAR,
    /** Most work ranking scales each score by closeness to the root person. */
    val scoreByCloseness: Boolean = true,
    /** The cloud file every change is saved to, replacing it each time; null when auto-save is off. */
    val cloudUri: String? = null,
    /** When the cloud file was last written, in epoch milliseconds. */
    val cloudSavedAt: Long? = null,
)

/** Per-device preferences: theme and palette, pinned and recent people, Capture options and date entry. */
@Singleton
class UserPrefs @Inject constructor(
    @param:Named("prefs") private val store: DataStore<Preferences>,
    @ApplicationScope scope: CoroutineScope,
) {
    private object Keys {
        val THEME = stringPreferencesKey("theme")
        val PALETTE = stringPreferencesKey("palette")
        val PINNED = stringPreferencesKey("pinned")
        val RECENT = stringPreferencesKey("recent")
        val QUEUE = stringPreferencesKey("capture_queue")
        val AUTO_ADVANCE = booleanPreferencesKey("auto_advance")
        val ARM_NEW = booleanPreferencesKey("arm_new_relatives")
        val FS_FIRST = booleanPreferencesKey("familysearch_first")
        val SCORE_BY_CLOSENESS = booleanPreferencesKey("score_by_closeness")
        val DATE_ORDER = stringPreferencesKey("date_order")
        val CLOUD_URI = stringPreferencesKey("cloud_uri")
        val CLOUD_SAVED_AT = longPreferencesKey("cloud_saved_at")
    }

    val prefs: StateFlow<Prefs> = store.data.map { p ->
        Prefs(
            theme = p[Keys.THEME]?.let { runCatching { ThemeMode.valueOf(it) }.getOrNull() } ?: ThemeMode.SYSTEM,
            palette = p[Keys.PALETTE]?.let { runCatching { ThemePalette.valueOf(it) }.getOrNull() } ?: ThemePalette.ULTRAMARINE,
            pinned = p[Keys.PINNED].toIds(),
            recent = p[Keys.RECENT].toIds(),
            captureQueue = p[Keys.QUEUE]?.split(',')?.mapNotNull { name -> CaptureField.entries.firstOrNull { it.name == name } }
                ?: CaptureField.DEFAULT_PERSON_QUEUE,
            autoAdvance = p[Keys.AUTO_ADVANCE] ?: true,
            armNewRelatives = p[Keys.ARM_NEW] ?: true,
            familySearchFirst = p[Keys.FS_FIRST] ?: true,
            scoreByCloseness = p[Keys.SCORE_BY_CLOSENESS] ?: true,
            dateOrder = p[Keys.DATE_ORDER]?.let { runCatching { DateOrder.valueOf(it) }.getOrNull() } ?: DateOrder.DAY_MONTH_YEAR,
            cloudUri = p[Keys.CLOUD_URI],
            cloudSavedAt = p[Keys.CLOUD_SAVED_AT],
        )
    }.stateIn(scope, SharingStarted.Eagerly, Prefs())

    private fun String?.toIds(): List<Long> = this?.split(',')?.mapNotNull { it.toLongOrNull() }.orEmpty()

    suspend fun setTheme(mode: ThemeMode) = store.edit { it[Keys.THEME] = mode.name }

    suspend fun setPalette(palette: ThemePalette) = store.edit { it[Keys.PALETTE] = palette.name }

    suspend fun togglePinned(personId: Long) = store.edit { p ->
        val pinned = p[Keys.PINNED].toIds()
        p[Keys.PINNED] = (if (personId in pinned) pinned - personId else pinned + personId).joinToString(",")
    }

    suspend fun addRecent(personId: Long) = store.edit { p ->
        p[Keys.RECENT] = (listOf(personId) + p[Keys.RECENT].toIds().filter { it != personId }).take(12).joinToString(",")
    }

    suspend fun setCaptureQueue(fields: List<CaptureField>) = store.edit { p ->
        // Keep the design's order whatever order the switches were flipped in.
        p[Keys.QUEUE] = CaptureField.entries.filter { it in fields }.joinToString(",") { it.name }
    }

    suspend fun setAutoAdvance(on: Boolean) = store.edit { it[Keys.AUTO_ADVANCE] = on }

    suspend fun setArmNewRelatives(on: Boolean) = store.edit { it[Keys.ARM_NEW] = on }
    suspend fun setFamilySearchFirst(on: Boolean) = store.edit { it[Keys.FS_FIRST] = on }
    suspend fun setScoreByCloseness(on: Boolean) = store.edit { it[Keys.SCORE_BY_CLOSENESS] = on }

    suspend fun setDateOrder(order: DateOrder) = store.edit { it[Keys.DATE_ORDER] = order.name }

    suspend fun setCloudUri(uri: String?) = store.edit { p ->
        if (uri == null) p.remove(Keys.CLOUD_URI) else p[Keys.CLOUD_URI] = uri
        p.remove(Keys.CLOUD_SAVED_AT)
    }

    suspend fun setCloudSavedAt(millis: Long) = store.edit { it[Keys.CLOUD_SAVED_AT] = millis }
}
