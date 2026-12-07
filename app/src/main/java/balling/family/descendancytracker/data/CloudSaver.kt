package balling.family.descendancytracker.data

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.OpenableColumns
import balling.family.descendancytracker.di.ApplicationScope
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import javax.inject.Inject
import javax.inject.Singleton

/** Where cloud auto-save stands, for Settings. */
data class CloudState(
    val fileName: String? = null,
    /** The app that holds the file, such as Drive. */
    val provider: String? = null,
    val saving: Boolean = false,
    val error: String? = null,
)

/**
 * Cloud auto-save: once a file is chosen (in Drive, OneDrive, Dropbox or any other storage app), every change is
 * written to it a few seconds after the editing stops, replacing the whole file with the same backup Export writes.
 * Leaving the app saves anything still waiting straight away. The storage app does the uploading; this app still
 * needs no network permission.
 */
@Singleton
class CloudSaver @Inject constructor(
    @param:ApplicationContext private val context: Context,
    private val repository: FamilyRepository,
    private val backup: BackupManager,
    private val prefs: UserPrefs,
    @param:ApplicationScope private val scope: CoroutineScope,
) {
    private val _state = MutableStateFlow(CloudState())
    val state: StateFlow<CloudState> = _state.asStateFlow()

    private val writing = Mutex()
    private var pending: Job? = null
    @Volatile private var dirty = false
    private var started = false

    fun start() {
        if (started) return
        started = true
        scope.launch {
            prefs.prefs.map { it.cloudUri }.distinctUntilChanged().collect { uri ->
                _state.value = if (uri == null) CloudState() else describe(Uri.parse(uri))
            }
        }
        scope.launch {
            var last: Any? = null
            repository.graph.filterNotNull().collect { graph ->
                // The first graph is what is already saved; only later ones are changes.
                if (last != null && graph != last) schedule()
                last = graph
            }
        }
    }

    /** Points auto-save at [uri] and writes the current data there at once. */
    suspend fun choose(uri: Uri) {
        val flags = Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
        runCatching { context.contentResolver.takePersistableUriPermission(uri, flags) }
        prefs.prefs.value.cloudUri?.takeIf { it != uri.toString() }?.let { old ->
            runCatching { context.contentResolver.releasePersistableUriPermission(Uri.parse(old), flags) }
        }
        prefs.setCloudUri(uri.toString())
        _state.value = describe(uri)
        saveNow()
    }

    /** Stops auto-saving. The cloud file is left as it is. */
    suspend fun stop() {
        pending?.cancel()
        dirty = false
        prefs.prefs.value.cloudUri?.let { old ->
            runCatching {
                context.contentResolver.releasePersistableUriPermission(
                    Uri.parse(old), Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION,
                )
            }
        }
        prefs.setCloudUri(null)
    }

    /** Saves straight away if a change is still waiting, as when the app goes into the background. */
    fun flush() {
        if (!dirty) return
        pending?.cancel()
        scope.launch { saveNow() }
    }

    private fun schedule() {
        if (prefs.prefs.value.cloudUri == null) return
        dirty = true
        pending?.cancel()
        pending = scope.launch {
            delay(DEBOUNCE_MILLIS)
            saveNow()
        }
    }

    suspend fun saveNow() {
        val uri = prefs.prefs.value.cloudUri?.let(Uri::parse) ?: return
        writing.withLock {
            dirty = false
            _state.value = _state.value.copy(saving = true)
            val result = runCatching { backup.export(uri) }
            result.onSuccess { prefs.setCloudSavedAt(System.currentTimeMillis()) }
            _state.value = _state.value.copy(
                saving = false,
                error = result.exceptionOrNull()?.let {
                    dirty = true
                    if (it is SecurityException) "This app can no longer write to the file. Choose it again."
                    else "Could not save to the file: ${it.message ?: it.javaClass.simpleName}"
                },
            )
        }
    }

    private fun describe(uri: Uri): CloudState {
        val name = runCatching {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
                if (c.moveToFirst()) c.getString(0) else null
            }
        }.getOrNull()
        val provider = runCatching {
            context.packageManager.resolveContentProvider(uri.authority ?: "", 0)?.loadLabel(context.packageManager)?.toString()
        }.getOrNull()
        return _state.value.copy(fileName = name ?: uri.lastPathSegment, provider = provider)
    }

    companion object {
        const val DEBOUNCE_MILLIS = 5_000L
    }
}
