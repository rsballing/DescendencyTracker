package balling.family.descendancytracker

import android.content.Context
import android.graphics.Bitmap
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import balling.family.descendancytracker.data.FeedbackKind
import balling.family.descendancytracker.di.AppEntryPoint
import dagger.hilt.android.EntryPointAccessors
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

/** Settings, Help: a bug and a feature request are noted, edited, ticked off, deleted and brought back. */
@RunWith(AndroidJUnit4::class)
class FeedbackTest {
    @get:Rule
    val rule = createAndroidComposeRule<MainActivity>()

    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val log = EntryPointAccessors.fromApplication(context, AppEntryPoint::class.java).feedbackLog()
    private val tag = (1..6).map { ('a'..'z').random() }.joinToString("")

    @After
    fun tearDown() = runBlocking { log.entries.value.filter { tag in it.text }.forEach { log.remove(it.id) } }

    private fun mine() = log.entries.value.filter { tag in it.text }

    @Test
    fun notesAreKeptEditedTickedAndDeleted() {
        rule.onNodeWithContentDescription("Settings").performClick()
        rule.onNodeWithTag("openFeedback").performScrollTo().performClick()
        rule.onNodeWithTag("feedbackSave").assertIsNotEnabled()
        rule.onNodeWithTag("feedbackText").performTextInput("Done hides $tag")
        rule.onNodeWithTag("feedbackSave").performClick()
        rule.waitUntil(5_000) { mine().singleOrNull()?.kind == FeedbackKind.BUG }
        rule.onNodeWithTag("feedbackKind-FEATURE").performClick()
        rule.onNodeWithTag("feedbackText").performTextInput("More themes $tag")
        rule.onNodeWithTag("feedbackSave").performClick()
        rule.waitUntil(5_000) { mine().any { it.kind == FeedbackKind.FEATURE } }
        screenshot("list")

        rule.onNodeWithText("Done hides $tag").performScrollTo().performClick()
        rule.onNodeWithTag("feedbackText").performScrollTo().performTextReplacement("Done hides things $tag")
        rule.onNodeWithTag("feedbackSave").performScrollTo().performClick()
        rule.waitUntil(5_000) { mine().size == 2 && mine().any { it.text == "Done hides things $tag" && it.kind == FeedbackKind.BUG } }

        rule.onNodeWithContentDescription("Done: Done hides things $tag").performScrollTo().performClick()
        rule.waitUntil(5_000) { mine().single { it.kind == FeedbackKind.BUG }.done }

        rule.onNodeWithContentDescription("Delete: More themes $tag").performScrollTo().performClick()
        rule.waitUntil(5_000) { mine().size == 1 }
        rule.waitUntil(5_000) { runCatching { rule.onNodeWithText("Undo").assertExists() }.isSuccess }
        rule.onNodeWithText("Undo").performClick()
        rule.waitUntil(5_000) { mine().size == 2 }
    }

    private fun screenshot(n: String) {
        rule.waitForIdle()
        val bitmap = InstrumentationRegistry.getInstrumentation().uiAutomation.takeScreenshot() ?: return
        File(context.getExternalFilesDir("feedback")!!, "$n.png").outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }
}
