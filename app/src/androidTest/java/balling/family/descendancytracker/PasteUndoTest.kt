package balling.family.descendancytracker

import org.junit.Assert.assertTrue
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onAllNodesWithContentDescription
import android.content.Context
import android.content.Intent
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.ViewModelProvider
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import balling.family.descendancytracker.core.capture.CaptureField
import balling.family.descendancytracker.di.AppEntryPoint
import balling.family.descendancytracker.ui.AppViewModel
import dagger.hilt.android.EntryPointAccessors
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * With a PID entered, the first tap on Preferred name goes to FamilySearch with the field waiting; the copied name comes back with a
 * five-second Undo bubble; after the visit, a tap types in the field.
 */
@RunWith(AndroidJUnit4::class)
class PasteUndoTest {
    @get:Rule
    val rule = createAndroidComposeRule<MainActivity>()

    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val entry = EntryPointAccessors.fromApplication(context, AppEntryPoint::class.java)
    private val session = entry.captureSession()
    private val prefs = entry.userPrefs()
    private val tag = (1..5).map { ('a'..'z').random() }.joinToString("")
    private var familySearchFirst = true

    @Before
    fun setUp() {
        familySearchFirst = prefs.prefs.value.familySearchFirst
        runBlocking { prefs.setFamilySearchFirst(true) }
        session.stop()
    }

    @After
    fun tearDown() {
        runBlocking { prefs.setFamilySearchFirst(familySearchFirst) }
        session.stop()
        runBlocking {
            val repository = entry.familyRepository()
            repository.currentGraph().people.filter { it.preferredName.contains(tag, ignoreCase = true) }.forEach { repository.deletePerson(it.id) }
        }
        entry.draftStore().let { drafts ->
            drafts.state.value.drafts.filter { it.value.form.preferredName.contains(tag, ignoreCase = true) }.keys.forEach(drafts::remove)
        }
    }

    private fun paste(text: String) {
        val vm = ViewModelProvider(rule.activity)[AppViewModel::class.java]
        rule.runOnUiThread { vm.onClipboardText(text) }
    }

    private fun shown(text: String) = runCatching { rule.onNodeWithText(text).assertExists() }.isSuccess
    private fun nameValue() = session.state.value?.effectiveValues?.get(CaptureField.PREFERRED_NAME).orEmpty()

    @Test
    fun firstTapGoesToFamilySearchAndTheNameComesBackWithAnUndoBubble() {
        rule.onNodeWithTag("addPerson").performClick()
        // No PID yet: a tap on the name types, and FamilySearch stays closed.
        balling.family.descendancytracker.ui.components.lastFamilySearchUrl = null
        rule.onNodeWithTag("preferredName").performClick()
        rule.onNode(hasTestTag("preferredName") and hasSetTextAction()).assertIsFocused()
        assertEquals("", lastOpenedPage())
        rule.onNodeWithTag("openFamilySearch-PREFERRED_NAME").assertDoesNotExist()
        // Birth only opens its date entry.
        rule.onNodeWithTag("row-Birth").performScrollTo().performClick()
        rule.onNodeWithText("Exact").assertExists()
        rule.waitForIdle()
        assertEquals("", lastOpenedPage())
        assertTrue(session.state.value?.armed != CaptureField.BIRTH_DATE)
        rule.onNodeWithTag("sectionDone").performScrollTo().performClick()
        // With one, the tap goes to that person's page.
        val pid = "KWJ" + ('1'..'9').random() + "-" + (1..3).map { ('A'..'Z').random() }.joinToString("")
        rule.onNode(hasTestTag("pid") and hasSetTextAction()).performScrollTo().performTextInput(pid)
        rule.onNodeWithTag("openFamilySearch-PREFERRED_NAME").performClick()
        rule.waitUntil(5_000) { lastOpenedPage().endsWith("/tree/person/details/$pid") }
        // The field waits for the copied text while FamilySearch (or the web site) is open.
        rule.waitUntil(5_000) { session.state.value?.armed == CaptureField.PREFERRED_NAME }
        // FamilySearch, or the browser where the app is missing, comes to the front; then the user comes back.
        comeBack()


        paste("anders hansen$tag")
        rule.waitUntil(3_000) { shown("Undo") }
        rule.onNodeWithTag("preferredName").assertTextContains("Anders Hansen$tag")
        rule.onNodeWithText("Undo").performClick()
        rule.waitUntil(3_000) { nameValue().isEmpty() }

        session.rearm(CaptureField.PREFERRED_NAME)
        paste("anders hansen$tag")
        rule.waitUntil(3_000) { shown("Undo") }
        // The bubble goes by itself after five seconds; the name stays.
        // (Timers in a Compose test run on the test clock, so it is moved on by hand.)
        rule.mainClock.advanceTimeBy(3_500)
        rule.waitForIdle()
        assertEquals(true, shown("Undo"))
        rule.mainClock.advanceTimeBy(2_500)
        rule.waitUntil(4_000) { !shown("Undo") }
        rule.onNodeWithTag("preferredName").assertTextContains("Anders Hansen$tag")

        // Back from FamilySearch, a tap types in the field.
        rule.onNodeWithTag("preferredName").performClick()
        rule.onNode(hasTestTag("preferredName") and hasSetTextAction()).assertIsFocused()
    }

    /** The address of the page FamilySearch (or the browser standing in for it) was last asked to open. */
    private fun lastOpenedPage(): String = balling.family.descendancytracker.ui.components.lastFamilySearchUrl.orEmpty()

    /** The user switching back; started from the shell, as a backgrounded test process may not start activities. */
    private fun bringBack() {
        androidx.test.platform.app.InstrumentationRegistry.getInstrumentation().uiAutomation
            .executeShellCommand("am start -f 0x20000 -n ${context.packageName}/${MainActivity::class.java.name}").close()
    }

    /** Whether this app is the one in front, as the system sees it. */
    private fun inFront(): Boolean {
        val out = androidx.test.platform.app.InstrumentationRegistry.getInstrumentation().uiAutomation
            .executeShellCommand("dumpsys activity activities").let { pfd ->
                android.os.ParcelFileDescriptor.AutoCloseInputStream(pfd).bufferedReader().readText()
            }
        return Regex("""topResumedActivity=\S+ \S+ (\S+)/""").find(out)?.groupValues?.get(1) == context.packageName
    }

    private fun comeBack() {
        runCatching { rule.waitUntil(10_000) { !inFront() } }
        // Asked again until it holds: a page still opening can come up over the first request.
        var asked = 0L
        rule.waitUntil(20_000) {
            inFront() || false.also {
                if (System.currentTimeMillis() - asked > 2_000) { bringBack(); asked = System.currentTimeMillis() }
            }
        }
        rule.waitForIdle()
    }

    @Test
    fun aNewChildsPidStartsAtTheParentsPageAndTheNameAtTheChildsPage() {
        val repository = entry.familyRepository()
        val parentPid = "KWJ" + (1..1).map { ('1'..'9').random() }.joinToString("") + "-" + (1..3).map { ('A'..'Z').random() }.joinToString("")
        val childPid = "LZX" + (1..1).map { ('1'..'9').random() }.joinToString("") + "-" + (1..3).map { ('A'..'Z').random() }.joinToString("")
        val parent = "Parent $tag"
        val id = runBlocking { repository.savePerson(balling.family.descendancytracker.core.model.Person(preferredName = parent, fsPid = parentPid)) }
        rule.onNodeWithTag("findPerson").performTextInput(parent)
        rule.onNodeWithTag("person-$id").performClick()
        rule.onNodeWithContentDescription("Add child").performClick()
        rule.waitUntil(5_000) { runCatching { rule.onNodeWithTag("createRelative").assertExists() }.isSuccess }
        rule.onNodeWithTag("createRelative").performClick()
        rule.waitUntil(5_000) { runCatching { rule.onNodeWithText("New child of $parent").assertExists() }.isSuccess }

        // First tap on the PID: the parent's page, where the child is one tap away.
        rule.onNodeWithTag("pid").performClick()
        rule.waitUntil(5_000) { session.state.value?.armed == CaptureField.PID }
        rule.waitUntil(10_000) { lastOpenedPage().endsWith("/tree/person/details/$parentPid") }
        comeBack()
        paste(childPid)
        rule.waitUntil(5_000) { session.state.value?.effectiveValues?.get(CaptureField.PID) == childPid }

        // First tap on the name: the page of the PID just entered.
        rule.onNodeWithTag("preferredName").performClick()
        rule.waitUntil(10_000) { lastOpenedPage().endsWith("/tree/person/details/$childPid") }
        comeBack()
        paste("Hans Larsen$tag")
        rule.waitUntil(5_000) { session.state.value?.effectiveValues?.get(CaptureField.PREFERRED_NAME) == "Hans Larsen$tag" }

        rule.waitUntil(10_000) { runCatching { rule.onNodeWithTag("row-Birth").assertExists() }.isSuccess }
        balling.family.descendancytracker.ui.components.lastFamilySearchUrl = null
        // Birth: its editor opens and FamilySearch goes straight to the child's details, the date waiting.
        rule.onNodeWithTag("row-Birth").performScrollTo().performClick()
        rule.waitUntil(5_000) { session.state.value?.armed == CaptureField.BIRTH_DATE }
        comeBack()
        rule.waitUntil(10_000) { lastOpenedPage().endsWith("/tree/person/details/$childPid") }
        paste("26 November 1936")
        rule.waitUntil(5_000) { session.state.value?.effectiveValues?.get(CaptureField.BIRTH_DATE).orEmpty().contains("1936") }
        // The date is simply in its field: no wheels. Done is under the fields, clear of the Undo bubble.
        rule.onNode(hasSetTextAction() and hasText("26 Nov 1936", substring = true)).assertExists()
        assertTrue(rule.onAllNodesWithContentDescription("Year").fetchSemanticsNodes().isEmpty())
        rule.waitUntil(3_000) { shown("Undo") }
        val done = rule.onNodeWithTag("sectionDone").getBoundsInRoot()
        assertTrue("Done is under the place", done.top >= rule.onNodeWithTag("place-BIRTH_PLACE").getBoundsInRoot().bottom)
        assertTrue("Done is clear of the bubble", done.bottom < rule.onNodeWithText("Undo").getBoundsInRoot().top)
        androidx.test.platform.app.InstrumentationRegistry.getInstrumentation().uiAutomation.takeScreenshot()?.let { b ->
            java.io.File(context.getExternalFilesDir("paste")!!, "birth.png").outputStream().use { b.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) }
        }
        rule.onNodeWithTag("sectionDone").performClick()
        // A second tap on Birth only opens the editor.
        rule.onNodeWithTag("row-Birth").performScrollTo().performClick()
        rule.waitForIdle()
        assertTrue(rule.activity.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED))
        rule.onNodeWithTag("sectionDone").performScrollTo().performClick()
    }
}
