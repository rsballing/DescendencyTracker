package balling.family.descendancytracker.capture

import android.content.Intent
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import balling.family.descendancytracker.MainActivity
import balling.family.descendancytracker.ui.capture.AskWhereCard
import balling.family.descendancytracker.ui.capture.MessageCard
import balling.family.descendancytracker.ui.capture.NoSessionCard
import balling.family.descendancytracker.ui.capture.ReviewCard
import balling.family.descendancytracker.ui.theme.DescendancyTrackerTheme
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

/**
 * Base for the translucent capture activities. A simple fill shows a short confirmation and
 * finishes at once, so the user stays in FamilySearch, Ancestry or Chrome; only a review card,
 * a "where does this go" choice or the no-session prompt draws a small card over the source app.
 */
abstract class CaptureEntryActivity : ComponentActivity() {
    @Inject lateinit var router: CaptureRouter
    @Inject lateinit var userPrefs: balling.family.descendancytracker.data.UserPrefs

    abstract fun extractText(intent: Intent): String?

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val text = extractText(intent)?.takeIf { it.isNotBlank() }
        if (text == null) {
            finish(); return
        }
        val outcome = router.handle(text)
        if (outcome is CaptureOutcome.Filled) {
            confirm(outcome.message); return
        }
        setContent {
            DescendancyTrackerTheme(userPrefs.prefs.value) {
                var current by remember { mutableStateOf(outcome) }
                Box(
                    Modifier.fillMaxSize().background(androidx.compose.material3.MaterialTheme.colorScheme.scrim.copy(alpha = 0.32f))
                        .clickable(remember { MutableInteractionSource() }, indication = null) { finish() },
                    contentAlignment = Alignment.BottomCenter,
                ) {
                    Surface(
                        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
                        tonalElevation = 6.dp,
                        modifier = Modifier.widthIn(max = 560.dp).fillMaxWidth()
                            .clickable(remember { MutableInteractionSource() }, indication = null) {},
                    ) {
                        Box(Modifier.navigationBarsPadding().padding(bottom = 8.dp)) {
                            when (val o = current) {
                                is CaptureOutcome.Review -> ReviewCard(o.plan, onApply = { confirm(router.applyReview(it, o.plan)) }, onCancel = ::finish)
                                is CaptureOutcome.AskWhere -> AskWhereCard(o.text, onPick = { confirm(router.applyTo(it, o.text, o.links)) }, onCancel = ::finish)
                                is CaptureOutcome.NoSession -> NoSessionCard(
                                    o.text,
                                    onNewPerson = {
                                        when (val next = router.startNewPerson(o.text)) {
                                            is CaptureOutcome.Filled -> confirm("New person · ${next.message}")
                                            else -> current = next
                                        }
                                    },
                                    onOpenApp = {
                                        startActivity(Intent(this@CaptureEntryActivity, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                                        finish()
                                    },
                                    onCancel = ::finish,
                                )
                                CaptureOutcome.NothingRecognised -> MessageCard("Nothing to fill", "The selected text did not contain anything Capture recognises.", ::finish)
                                is CaptureOutcome.Filled -> Unit
                            }
                        }
                    }
                }
            }
        }
    }

    private fun confirm(message: String) {
        Toast.makeText(applicationContext, message, Toast.LENGTH_SHORT).show()
        finish()
    }
}

/** Select & Fill: "Fill in DescendancyTracker" in any app's text-selection menu (ACTION_PROCESS_TEXT). */
@AndroidEntryPoint
class ProcessTextActivity : CaptureEntryActivity() {
    // No result is set, so the source app's text is never changed.
    override fun extractText(intent: Intent): String? = intent.getCharSequenceExtra(Intent.EXTRA_PROCESS_TEXT)?.toString()
}

/** Share a page: FamilySearch or Ancestry "Share" sends the page title and URL (ACTION_SEND text/plain). */
@AndroidEntryPoint
class ShareReceiverActivity : CaptureEntryActivity() {
    override fun extractText(intent: Intent): String? {
        val text = intent.getStringExtra(Intent.EXTRA_TEXT) ?: return null
        val subject = intent.getStringExtra(Intent.EXTRA_SUBJECT)?.takeIf { it.isNotBlank() && it !in text }
        return listOfNotNull(subject, text).joinToString("\n")
    }
}
