package balling.family.descendancytracker

import balling.family.descendancytracker.data.CloudSaver
import javax.inject.Inject
import android.content.ClipboardManager
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import balling.family.descendancytracker.ui.AppViewModel
import balling.family.descendancytracker.ui.DescendancyApp
import balling.family.descendancytracker.ui.theme.DescendancyTrackerTheme
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    private val appViewModel: AppViewModel by viewModels()

    @Inject lateinit var cloudSaver: CloudSaver

    /** Leaving the app saves any change still waiting to the cloud file. */
    override fun onStop() {
        super.onStop()
        cloudSaver.flush()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        if (savedInstanceState == null) handleIntent(intent)
        setContent {
            val prefs by appViewModel.prefs.collectAsStateWithLifecycle()
            DescendancyTrackerTheme(prefs) {
                DescendancyApp(appViewModel)
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleIntent(intent)
    }

    private fun handleIntent(intent: Intent) {
        if (intent.getBooleanExtra(EXTRA_OPEN_CAPTURE, false)) appViewModel.openCaptureTarget()
    }

    /**
     * Copy & Return. Android 10+ lets only the focused app read the clipboard, so the clip is read
     * when the window regains focus, and only while a field is armed and the clip is new since arming.
     */
    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (!hasFocus) return
        val session = appViewModel.captureState.value ?: return
        if (!session.isArmed) return
        val clipboard = getSystemService(ClipboardManager::class.java) ?: return
        val description = clipboard.primaryClipDescription ?: return
        // The description is readable without the Android 12 "pasted from" message; check it first.
        if (description.timestamp in 1 until session.armedAt) return
        val text = clipboard.primaryClip?.takeIf { it.itemCount > 0 }?.getItemAt(0)?.coerceToText(this)?.toString() ?: return
        if (text.isBlank() || text.hashCode() == session.lastClipHash) return
        appViewModel.onClipboardText(text)
    }

    companion object {
        const val EXTRA_OPEN_CAPTURE = "open_capture"
    }
}
