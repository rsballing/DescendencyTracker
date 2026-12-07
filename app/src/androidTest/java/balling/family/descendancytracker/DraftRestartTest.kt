package balling.family.descendancytracker

import android.content.Context
import android.graphics.Bitmap
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import balling.family.descendancytracker.data.ThemePalette
import balling.family.descendancytracker.di.AppEntryPoint
import dagger.hilt.android.EntryPointAccessors
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.FixMethodOrder
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.MethodSorters
import java.io.File

/**
 * Reopening the app. Run [a_leaveADraftAndAPreset] and [b_afterARestartBothAreBack] as two separate instrumentation
 * runs: each run starts a new app process, so the second sees only what the first left on the device.
 */
@RunWith(AndroidJUnit4::class)
@FixMethodOrder(MethodSorters.NAME_ASCENDING)
class DraftRestartTest {
    @get:Rule
    val rule = createAndroidComposeRule<MainActivity>()

    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val entry = EntryPointAccessors.fromApplication(context, AppEntryPoint::class.java)
    private val note = File(context.filesDir, "restart-test.json")

    private fun screenshot(name: String) {
        rule.waitForIdle()
        val bitmap = InstrumentationRegistry.getInstrumentation().uiAutomation.takeScreenshot() ?: return
        File(context.getExternalFilesDir("editor-walkthrough")!!, "$name.png").outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    @Test
    fun a_leaveADraftAndAPreset() {
        val tag = ('A'..'Z').random() + (1..4).map { ('a'..'z').random() }.joinToString("")
        val pid = "ZR" + (1..2).map { ('A'..'Z').random() }.joinToString("") + "-" + (1..3).map { ('0'..'9').random() }.joinToString("")
        note.writeText(JSONObject().put("tag", tag).put("pid", pid).put("palette", entry.userPrefs().prefs.value.palette.name).toString())
        runBlocking { entry.userPrefs().setPalette(ThemePalette.CANYON) }

        rule.onNodeWithTag("addPerson").performClick()
        rule.onNodeWithTag("pid").performTextInput(pid)
        rule.onNodeWithTag("row-Notes").performScrollTo().performClick()
        rule.onNode(hasSetTextAction() and hasAnyAncestor(hasTestTag("sectionEditor"))).performTextInput("Typed before the restart $tag")
        // Written to the device as typed; the run ends here with the editor still open, as when the app is swiped away.
        rule.waitUntil(5_000) { runBlocking { entry.draftStore().readFromDisk() }.drafts.values.any { it.form.notes.contains(tag) && it.form.fsPid == pid } }
        rule.waitUntil(5_000) { runBlocking { entry.userPrefs().prefs.value.palette == ThemePalette.CANYON } }
        screenshot("14b-before-restart")
    }

    @Test
    fun b_afterARestartBothAreBack() {
        val saved = JSONObject(note.readText())
        val tag = saved.getString("tag")
        val pid = saved.getString("pid")
        val prefs = entry.userPrefs()
        try {
            // The preset chosen before the restart is still in use.
            rule.waitUntil(3_000) { prefs.prefs.value.palette == ThemePalette.CANYON }

            val draft = runBlocking { entry.draftStore().awaitLoaded() }.drafts.values.first { it.form.fsPid == pid }
            assertEquals("Typed before the restart $tag", draft.form.notes)
            rule.onNodeWithTag("drafts").assertIsDisplayed()
            screenshot("15-after-restart-resume-draft")
            rule.onNodeWithTag("resume-${draft.key}").performClick()
            rule.onNodeWithTag("pid").assertTextContains(pid)
            rule.onNodeWithTag("row-Notes").performScrollTo().assertTextContains("Typed before the restart", substring = true)

            val name = "After Restart $tag"
            rule.onNodeWithTag("preferredName").performScrollTo().performTextInput(name)
            val repository = entry.familyRepository()
            rule.waitUntil(6_000) { runBlocking { repository.currentGraph() }.people.any { it.preferredName == name && it.fsPid == pid } }
            assertTrue(runBlocking { repository.currentGraph() }.people.count { it.fsPid == pid } == 1)
            runBlocking { repository.currentGraph().people.filter { it.preferredName.contains(tag) }.forEach { repository.deletePerson(it.id) } }
        } finally {
            runBlocking { prefs.setPalette(ThemePalette.valueOf(saved.getString("palette"))) }
            note.delete()
        }
    }
}
