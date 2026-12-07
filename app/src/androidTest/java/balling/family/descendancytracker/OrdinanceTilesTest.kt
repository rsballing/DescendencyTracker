package balling.family.descendancytracker

import android.content.Context
import android.graphics.Bitmap
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.hasStateDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import balling.family.descendancytracker.core.model.OrdinanceKind
import balling.family.descendancytracker.core.model.OrdinanceStatus
import balling.family.descendancytracker.core.model.Person
import balling.family.descendancytracker.core.model.StatusChoice
import balling.family.descendancytracker.di.AppEntryPoint
import dagger.hilt.android.EntryPointAccessors
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import kotlin.math.abs

/** The person screen's ordinance tiles and the status sheet, in the real app. */
@RunWith(AndroidJUnit4::class)
class OrdinanceTilesTest {
    @get:Rule
    val rule = createAndroidComposeRule<MainActivity>()

    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val repository = EntryPointAccessors.fromApplication(context, AppEntryPoint::class.java).familyRepository()
    private val tag = ('A'..'Z').random() + (1..4).map { ('a'..'z').random() }.joinToString("")

    @After
    fun tearDown() = runBlocking {
        repository.currentGraph().people.filter { it.preferredName.contains(tag) }.forEach { repository.deletePerson(it.id) }
    }

    private fun screenshot(name: String) {
        rule.waitForIdle()
        val bitmap = InstrumentationRegistry.getInstrumentation().uiAutomation.takeScreenshot() ?: return
        File(context.getExternalFilesDir("ordinance-tiles")!!, "$name.png").outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    @Test
    fun fiveEqualTilesInOneRowAndTheSheetSetsAStatus() {
        val name = "Tile Person $tag"
        val id = runBlocking {
            repository.savePerson(Person(preferredName = name, birthDateText = "1850", deathDateText = "1910")).also {
                repository.setOrdinance(it, OrdinanceKind.BAPTISM, StatusChoice.COMPLETE)
                repository.setOrdinance(it, OrdinanceKind.CONFIRMATION, StatusChoice.OPEN)
                repository.setOrdinance(it, OrdinanceKind.INITIATORY, StatusChoice.RESERVED)
            }
        }
        rule.onNodeWithTag("findPerson").performTextInput(name)
        rule.onNodeWithTag("person-$id").performClick()

        // No spouse: the sixth tile is there, greyed out, and says so.
        rule.onNodeWithTag("ordinance-SEALED_TO_SPOUSE").assert(hasStateDescription("Not applicable, no spouse recorded"))
        val tiles = OrdinanceKind.entries.map { rule.onNodeWithTag("ordinance-${it.name}").performScrollTo().getBoundsInRoot() }
        tiles.forEach { b ->
            assertTrue("tiles share a row", abs((b.top - tiles[0].top).value) < 1f)
            assertTrue("tiles are the same size", abs((b.right - b.left - (tiles[0].right - tiles[0].left)).value) < 1f)
        }
        screenshot("01-person-tiles")

        rule.onNodeWithTag("ordinance-ENDOWMENT").performClick()
        rule.onNode(hasContentDescription("Unknown")).assertIsSelected()
        screenshot("02-status-sheet")
        rule.onNode(hasContentDescription("Open")).performClick()
        rule.waitUntil(5_000) { runBlocking { repository.currentGraph() }.ordinances(id)[OrdinanceKind.ENDOWMENT].status == OrdinanceStatus.OPEN }

        rule.onNodeWithTag("ordinance-SEALED_TO_PARENTS").performClick()
        rule.onNode(hasContentDescription("Within 5 years").or(hasContentDescription("Soon 5Y"))).performClick()
        rule.waitUntil(5_000) { runBlocking { repository.currentGraph() }.ordinances(id)[OrdinanceKind.SEALED_TO_PARENTS].status == OrdinanceStatus.SOON_5Y }
        rule.onNodeWithTag("ordinance-SEALED_TO_PARENTS").assertIsDisplayed()
        screenshot("03-person-tiles-after")
        assertEquals(OrdinanceStatus.COMPLETE, runBlocking { repository.currentGraph() }.ordinances(id)[OrdinanceKind.BAPTISM].status)
    }

    @Test
    fun eachMarriageKeepsItsOwnSealing() {
        val name = "Twice Married $tag"
        val (id, first, second) = runBlocking {
            val id = repository.savePerson(Person(preferredName = name, birthDateText = "1820", deathDateText = "1890"))
            val a = repository.savePerson(Person(preferredName = "First Wife $tag", birthDateText = "1822", deathDateText = "1850"))
            val b = repository.savePerson(Person(preferredName = "Second Wife $tag", birthDateText = "1830", deathDateText = "1900"))
            // Links are checked against the published graph, which Room updates a moment after each save.
            repository.awaitGraph { g -> listOf(id, a, b).all { g.person(it) != null } }
            val l1 = repository.addSpouse(id, a, "1845")
            val l2 = repository.addSpouse(id, b, "1852")
            repository.setSpouseSealing(l1, StatusChoice.COMPLETE)
            Triple(id, l1, l2)
        }
        rule.onNodeWithTag("findPerson").performTextInput(name)
        rule.onNodeWithTag("person-$id").performClick()
        val tile = rule.onNodeWithTag("ordinance-SEALED_TO_SPOUSE").performScrollTo()
        tile.assert(hasStateDescription("First Wife $tag: Complete; Second Wife $tag: Unknown"))
        screenshot("04-two-marriages-tile")
        tile.performClick()
        rule.onNodeWithTag("sealing-$first").assertIsDisplayed()
        screenshot("05-sealing-per-marriage")
        rule.onNodeWithTag("sealing-$second").performClick()
        rule.onNode(hasContentDescription("Open")).performClick()
        rule.waitUntil(5_000) { runBlocking { repository.currentGraph() }.spouseLinks.first { it.id == second }.sealing.choice == StatusChoice.OPEN }
        // The other marriage's sealing is untouched.
        assertEquals(StatusChoice.COMPLETE, runBlocking { repository.currentGraph() }.spouseLinks.first { it.id == first }.sealing.choice)
        rule.onNodeWithTag("ordinance-SEALED_TO_SPOUSE").assert(hasStateDescription("First Wife $tag: Complete; Second Wife $tag: Open"))
        screenshot("06-two-marriages-one-open")
    }

    @Test
    fun addChildScreenCreatesANamedLinkedChild() {
        val name = "Parent Screen $tag"
        val child = "Kid Screen $tag"
        val id = runBlocking { repository.savePerson(Person(preferredName = name, birthDateText = "1850")) }
        rule.onNodeWithTag("findPerson").performTextInput(name)
        rule.onNodeWithTag("person-$id").performClick()
        rule.onNodeWithContentDescription("Add child").performClick()
        rule.waitUntil(5_000) { runCatching { rule.onNodeWithTag("addRelativeScreen").assertIsDisplayed() }.isSuccess }
        rule.onNodeWithTag("relation-CHILD").assertIsSelected()
        rule.onNodeWithTag("relationshipSearch").performTextInput(child)
        screenshot("07-add-child-screen")
        rule.onNodeWithTag("createRelative").performClick()
        // The New person screen, already named and titled for the parent.
        rule.waitUntil(5_000) { runCatching { rule.onNodeWithText("New child of $name").assertIsDisplayed() }.isSuccess }
        rule.onNodeWithTag("preferredName").assertTextContains(child)
        // For a new relative the PID comes first, above the name.
        assertTrue(rule.onNodeWithTag("pid").getBoundsInRoot().top < rule.onNodeWithTag("preferredName").getBoundsInRoot().top)
        screenshot("08-new-child-editor")
        rule.waitUntil(8_000) {
            val g = runBlocking { repository.currentGraph() }
            g.childrenOf(id).any { it.preferredName == child }
        }
        rule.onNodeWithContentDescription("Back").performClick()
        rule.onNodeWithText(child).performScrollTo().assertIsDisplayed()
    }
}
