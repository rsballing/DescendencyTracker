package balling.family.descendancytracker

import android.graphics.Bitmap
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollToKey
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeUp
import androidx.compose.ui.test.performClick
import balling.family.descendancytracker.ui.people.PeopleContent
import balling.family.descendancytracker.ui.theme.DescendancyTrackerTheme
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.hasAnyDescendant
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import balling.family.descendancytracker.ui.people.PeoplePreviewData
import balling.family.descendancytracker.ui.people.PeoplePreviewFrame
import balling.family.descendancytracker.ui.people.PeopleUiState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

/** The People screen at the reference screenshot's phone width (403 dp); each test also saves a PNG for review. */
@RunWith(AndroidJUnit4::class)
class PeopleScreenTest {
    @get:Rule
    val rule = createAndroidComposeRule<ComponentActivity>()

    private fun show(state: PeopleUiState, dark: Boolean = false, fontScale: Float = 1f) {
        rule.setContent {
            val density = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(density.density, fontScale)) {
                Box(Modifier.size(403.dp, 897.dp).testTag("frame")) { PeoplePreviewFrame(state, dark) }
            }
        }
    }

    @Test
    fun holdingANameForOverASecondMakesThemTheStartingPerson() {
        val rooted = mutableListOf<Long>()
        val opened = mutableListOf<Long>()
        rule.setContent {
            DescendancyTrackerTheme {
                PeopleContent(PeoplePreviewData.populated, onOpen = { opened += it }, onSettings = {}, onAdd = {}, onQuery = {}, onFilter = {},
                    onSetRoot = { rooted += it })
            }
        }
        rule.onNodeWithTag("peopleList").performScrollToKey(5L)
        val row = rule.onNodeWithTag("person-5")
        // A press of an ordinary long-press length (well under a second) is still just a tap: it opens the person.
        row.performTouchInput { down(center); advanceEventTime(700); up() }
        rule.runOnIdle { assertEquals(emptyList<Long>(), rooted); assertEquals(listOf(5L), opened) }
        // Held for more than a second: the person becomes the starting person.
        row.performTouchInput { down(center); advanceEventTime(1_300); up() }
        rule.runOnIdle { assertEquals(listOf(5L), rooted) }
    }

    private fun save(name: String) {
        val bitmap = rule.onNodeWithTag("frame").captureToImage().asAndroidBitmap()
        val dir = InstrumentationRegistry.getInstrumentation().targetContext.getExternalFilesDir("people-previews")!!
        File(dir, "$name.png").outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    @Test
    fun twoPeopleShowWhoseLineHowToFindAndNoInventedReadiness() {
        show(PeoplePreviewData.twoPeople)
        rule.onNodeWithTag("rootCard").assertIsDisplayed()
        rule.onNodeWithText("STARTING PERSON", useUnmergedTree = true).assertIsDisplayed()
        rule.onNodeWithTag("findPerson").assertIsDisplayed()
        rule.onNodeWithText("Starting person · Living · KWHG-QQ6", useUnmergedTree = true).assertIsDisplayed()
        // Nobody in this data has work ready, so nothing says Ready.
        assertEquals(0, rule.onAllNodesWithContentDescription("Work ready").fetchSemanticsNodes().size)
        save("01-two-people")
    }

    @Test
    fun populatedListMarksOnlyReadyPeople() {
        show(PeoplePreviewData.populated)
        rule.onNodeWithText("3 people ready", useUnmergedTree = true).assertIsDisplayed()
        save("02-populated")
        rule.onNodeWithTag("peopleList").performScrollToKey("hB")
        save("02b-populated-ready-rows")
        val ready = hasAnyDescendant(hasContentDescription("Work ready"))
        PeoplePreviewData.populated.people.forEach { person ->
            rule.onNodeWithTag("peopleList").performScrollToKey(person.id)
            val row = rule.onNodeWithTag("person-${person.id}")
            if (PeoplePreviewData.populated.isReady(person.id)) row.assert(ready) else row.assert(!ready)
        }
    }

    @Test
    fun lastRowClearsTheAddButton() {
        show(PeoplePreviewData.populated)
        val lastPerson = PeoplePreviewData.populated.people.last()
        rule.onNodeWithTag("peopleList").performScrollToKey(lastPerson.id)
        repeat(3) { rule.onNodeWithTag("peopleList").performTouchInput { swipeUp() } }
        rule.waitForIdle()
        val row = rule.onNodeWithTag("person-${lastPerson.id}").getBoundsInRoot()
        val fab = rule.onNodeWithTag("addPerson").getBoundsInRoot()
        assertTrue("last row (${row.bottom}) runs under Add person (${fab.top})", row.bottom <= fab.top)
        save("03-populated-scrolled-to-end")
    }

    @Test
    fun darkMode() {
        show(PeoplePreviewData.populated, dark = true)
        save("04-populated-dark")
    }

    @Test
    fun largeText() {
        show(PeoplePreviewData.twoPeople, fontScale = 1.6f)
        rule.onNodeWithTag("rootCard").assertIsDisplayed()
        // A short list that does not scroll still ends above Add person.
        rule.onNodeWithTag("peopleList").performScrollToKey(1L)
        val row = rule.onNodeWithTag("person-1").getBoundsInRoot()
        val fab = rule.onNodeWithTag("addPerson").getBoundsInRoot()
        assertTrue("last row (${row.bottom}) runs under Add person (${fab.top})", row.bottom <= fab.top)
        save("05-two-people-large-text")
    }
}
