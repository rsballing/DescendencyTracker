package balling.family.descendancytracker.ui

import androidx.lifecycle.ViewModel
import balling.family.descendancytracker.capture.CaptureOutcome
import balling.family.descendancytracker.capture.CaptureRouter
import balling.family.descendancytracker.capture.CaptureSession
import balling.family.descendancytracker.capture.CaptureState
import balling.family.descendancytracker.core.capture.CaptureField
import balling.family.descendancytracker.core.capture.ReviewItem
import balling.family.descendancytracker.data.Prefs
import balling.family.descendancytracker.data.UserPrefs
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import javax.inject.Inject

/** One-off messages for the app-wide snackbar. */
data class AppMessage(
    val text: String,
    val actionLabel: String? = null,
    val action: (() -> Unit)? = null,
    /** How long the message stays; null for the usual short time. */
    val durationMillis: Long? = null,
)

/** App-wide state: theme, Copy & Return results and the snackbar. */
@HiltViewModel
class AppViewModel @Inject constructor(
    userPrefs: UserPrefs,
    private val session: CaptureSession,
    private val router: CaptureRouter,
) : ViewModel() {
    val prefs: StateFlow<Prefs> = userPrefs.prefs
    val captureState: StateFlow<CaptureState?> = session.state

    private val _messages = Channel<AppMessage>(Channel.BUFFERED)
    val messages = _messages.receiveAsFlow()

    /** A review card or field choice raised by Copy & Return, shown as a dialog in the app. */
    private val _pendingCapture = MutableStateFlow<CaptureOutcome?>(null)
    val pendingCapture: StateFlow<CaptureOutcome?> = _pendingCapture.asStateFlow()

    /** Route the app should navigate to (the capture target editor), consumed once. */
    private val _navigateTo = Channel<String>(Channel.BUFFERED)
    val navigateTo = _navigateTo.receiveAsFlow()

    fun message(text: String, actionLabel: String? = null, action: (() -> Unit)? = null) {
        _messages.trySend(AppMessage(text, actionLabel, action))
    }

    /** What a paste put where, with Undo, for five seconds at the bottom of the screen. */
    private fun undoBubble(text: String) {
        _messages.trySend(AppMessage(text, "Undo", { session.undo() }, durationMillis = UNDO_BUBBLE_MILLIS))
    }

    fun onClipboardText(text: String) {
        when (val outcome = router.handle(text, clipHash = text.hashCode())) {
            is CaptureOutcome.Filled -> undoBubble(outcome.message)
            is CaptureOutcome.Review, is CaptureOutcome.AskWhere -> _pendingCapture.value = outcome
            else -> session.markClipConsumed(text.hashCode())
        }
    }

    fun applyReview(items: List<ReviewItem>) {
        val outcome = _pendingCapture.value as? CaptureOutcome.Review ?: return
        _pendingCapture.value = null
        undoBubble(router.applyReview(items, outcome.plan))
    }

    fun applyTo(field: CaptureField) {
        val outcome = _pendingCapture.value as? CaptureOutcome.AskWhere ?: return
        _pendingCapture.value = null
        undoBubble(router.applyTo(field, outcome.text, outcome.links))
    }

    fun dismissPendingCapture() {
        _pendingCapture.value = null
    }

    fun openCaptureTarget() {
        session.state.value?.let { _navigateTo.trySend(it.editorRoute) }
    }

    companion object {
        const val UNDO_BUBBLE_MILLIS = 5_000L
    }
}
