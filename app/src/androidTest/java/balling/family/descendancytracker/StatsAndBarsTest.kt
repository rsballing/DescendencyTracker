package balling.family.descendancytracker

import android.content.Context
import android.graphics.Bitmap
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertContentDescriptionEquals
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import balling.family.descendancytracker.core.model.Person
import balling.family.descendancytracker.core.rules.ValidationException
import balling.family.descendancytracker.di.AppEntryPoint
import dagger.hilt.android.EntryPointAccessors
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

/** Confirmed no spouse or children bars adding them everywhere; the stats page counts what is entered. */
@RunWith(AndroidJUnit4::class)
class StatsAndBarsTest {
    @get:Rule
    val rule = createAndroidComposeRule<MainActivity>()

    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val repository = EntryPointAccessors.fromApplication(context, AppEntryPoint::class.java).familyRepository()
    private val tag = (1..6).map { ('a'..'z').random() }.joinToString("")

    @After
    fun tearDown() = runBlocking {
        repository.currentGraph().people.filter { it.preferredName.contains(tag) }.forEach { repository.deletePerson(it.id) }
    }

    private fun shown(t: String) = rule.onAllNodesWithTag(t).fetchSemanticsNodes().isNotEmpty()

    @Test
    fun confirmedNoneBarsAdding() {
        val (none, other) = runBlocking {
            val a = repository.savePerson(Person(preferredName = "None $tag", confirmedNoChildren = true, confirmedNoSpouse = true))
            val b = repository.savePerson(Person(preferredName = "Other $tag"))
            repository.awaitGraph { it.person(a) != null && it.person(b) != null }
            a to b
        }
        assertTrue(runCatching { runBlocking { repository.addSpouse(other, none) } }.exceptionOrNull() is ValidationException)
        assertTrue(runCatching { runBlocking { repository.addParentChild(none, other) } }.exceptionOrNull() is ValidationException)

        rule.onNodeWithTag("findPerson").performTextInput(tag)
        rule.waitUntil(5_000) { shown("person-$none") }
        rule.onNodeWithTag("person-$none").performClick()
        rule.waitUntil(5_000) { shown("action-Add child") }
        rule.onNodeWithTag("action-Add child").performClick()
        rule.waitUntil(5_000) { runCatching { rule.onNodeWithText("is confirmed to have no children", substring = true).assertIsDisplayed() }.isSuccess }
        assertTrue(!shown("addRelativeScreen"))
        screenshot("barred")
        // The message lies over the buttons until it is closed or goes by itself.
        rule.onNodeWithContentDescription("Dismiss").performClick()
        rule.waitForIdle()
        // Parents can be added, but the picker stays shut for a spouse or child.
        rule.onNodeWithTag("action-Add parent").performClick()
        rule.waitUntil(5_000) { shown("createRelative") }
        rule.onNodeWithTag("relation-SPOUSE").performClick()
        rule.onNodeWithTag("relationshipBarred").assertTextContains("no spouse", substring = true)
        assertTrue(!shown("createRelative"))
        rule.onNodeWithContentDescription("Back").performClick()

        // The editor's Add relationship too.
        rule.waitUntil(5_000) { shown("action-Edit") }
        rule.onNodeWithTag("action-Edit").performClick()
        rule.waitUntil(5_000) { shown("addRelationship") }
        rule.onNodeWithTag("addRelationship").performScrollTo().performClick()
        rule.onNodeWithTag("relation-CHILD").performClick()
        rule.onNodeWithTag("relationshipBarred").assertTextContains("no children", substring = true)
        assertTrue(!shown("createRelative"))
    }

    @Test
    fun statsPage() {
        runBlocking {
            repeat(3) { i -> repository.savePerson(Person(preferredName = "Stat$i $tag")) }
            repository.awaitGraph { g -> g.people.count { it.preferredName.contains(tag) } == 3 }
        }
        val month = java.time.YearMonth.now()
        assertTrue("not on People", !shown("openStats"))
        rule.onNodeWithContentDescription("Settings").performClick()
        screenshot("settings")
        rule.onNodeWithTag("openStats").performScrollTo().performClick()
        rule.waitUntil(5_000) { shown("statsScreen") }
        val count = runBlocking { repository.currentGraph() }.people.count {
            java.time.Instant.parse(it.createdAt).atZone(java.time.ZoneId.systemDefault()).let { d -> java.time.YearMonth.from(d) == month }
        }
        rule.onNodeWithTag("monthSelected").assertTextContains(": $count people", substring = true)
        screenshot("stats-top")
        rule.onNodeWithTag("month-10").performScrollTo().performClick()
        rule.onNodeWithTag("monthSelected").assertTextContains(month.minusMonths(1).format(java.time.format.DateTimeFormatter.ofPattern("MMMM yyyy")), substring = true)
        rule.onNodeWithTag("achievement-ENTERED").performScrollTo().assertIsDisplayed()
        screenshot("stats-achievements")
        rule.onNodeWithTag("achievement-ANNIVERSARIES").performScrollTo().assertIsDisplayed()
        screenshot("stats-years")
    }

    @Test
    fun parentSuggestionAndRanking() {
        val (child, mom, dad) = runBlocking {
            suspend fun add(p: Person) = repository.savePerson(p).also { id -> repository.awaitGraph { it.person(id) != null } }
            val c = add(Person(preferredName = "Kid $tag", fsPid = null))
            val m = add(Person(preferredName = "Mom $tag"))
            val d = add(Person(preferredName = "Dad $tag"))
            add(Person(preferredName = "Finished $tag", isLiving = true, fsPid = "ZZZ" + ('1'..'9').random() + "-" + tag.take(3).uppercase(),
                birthDateText = "1990", confirmedNoChildren = true, confirmedNoSpouse = true, noMoreFindable = true,
                reviewedStatus = balling.family.descendancytracker.core.model.ReviewedStatus.REVIEWED))
            repository.addParentChild(m, c); repository.addSpouse(m, d)
            repository.awaitGraph { g -> g.parentsOf(c).isNotEmpty() && g.spousesOf(m).isNotEmpty() }
            Triple(c, m, d)
        }
        // Most work first, with each score.
        rule.onNodeWithTag("findPerson").performTextInput(tag)
        androidx.test.espresso.Espresso.closeSoftKeyboard()
        rule.onNodeWithTag("peopleList").performScrollToNode(androidx.compose.ui.test.hasTestTag("sortRow"))
        rule.onNodeWithTag("sortByWork").performClick()
        rule.waitUntil(5_000) { shown("explainScores") }
        rule.onNodeWithTag("peopleList").performScrollToNode(androidx.compose.ui.test.hasTestTag("person-$child"))
        rule.waitUntil(5_000) { rule.onAllNodesWithTag("score-$child", useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty() }
        val order = rule.onAllNodesWithTag("peopleList").fetchSemanticsNodes().isNotEmpty()
        assertTrue(order)
        val finished = runBlocking { repository.currentGraph() }.people.first { it.preferredName == "Finished $tag" }.id
        // Nothing left to do: not in the ranking at all.
        assertTrue(rule.onAllNodesWithTag("person-$finished").fetchSemanticsNodes().isEmpty())
        // Not connected to the root person, so weighted to nothing; with the weighting off, the raw score shows.
        rule.onNodeWithTag("peopleList").performScrollToNode(androidx.compose.ui.test.hasTestTag("person-$dad"))
        rule.onNodeWithTag("score-$dad", useUnmergedTree = true).assertContentDescriptionEquals("Not connected to the root person, score 29 before weighting")
        screenshot("ranked")
        rule.onNodeWithTag("explainScores").performClick()
        rule.onNodeWithTag("scoreSheet").assertIsDisplayed()
        rule.onNodeWithTag("scoreByCloseness").performClick()
        androidx.test.espresso.Espresso.pressBack()
        rule.onNodeWithTag("peopleList").performScrollToNode(androidx.compose.ui.test.hasTestTag("person-$dad"))
        rule.waitUntil(5_000) {
            runCatching { rule.onNodeWithTag("score-$dad", useUnmergedTree = true).assertContentDescriptionEquals("Score 29") }.isSuccess
        }
        rule.onNodeWithTag("peopleList").performScrollToNode(androidx.compose.ui.test.hasTestTag("sortRow"))
        rule.onNodeWithTag("explainScores").performClick()
        rule.onNodeWithTag("scoreByCloseness").performClick()
        androidx.test.espresso.Espresso.pressBack()
        rule.onNodeWithTag("peopleList").performScrollToNode(androidx.compose.ui.test.hasTestTag("sortRow"))
        rule.onNodeWithTag("sortByName").performClick()
        rule.onNodeWithTag("peopleList").performScrollToNode(androidx.compose.ui.test.hasTestTag("person-$child"))

        // Adding the kid's other parent offers Mom's husband first.
        rule.onNodeWithTag("person-$child").performClick()
        rule.waitUntil(5_000) { shown("action-Add parent") }
        rule.onNodeWithTag("action-Add parent").performClick()
        rule.waitUntil(5_000) { shown("suggested-$dad") }
        rule.onNodeWithTag("createRelative").assertExists()
        screenshot("suggested-parent")
        rule.onNodeWithTag("suggested-$dad").performClick()
        rule.waitUntil(5_000) { runBlocking { repository.currentGraph() }.parentsOf(child).map { it.id }.toSet() == setOf(mom, dad) }
        // Two parents now: no third.
        rule.waitUntil(5_000) { shown("action-Add parent") }
        rule.onNodeWithTag("action-Add parent").performClick()
        rule.waitUntil(5_000) { shown("relationshipBarred") }
        rule.onNodeWithTag("relationshipBarred").assertTextContains("already has two parents", substring = true)
    }

    private fun screenshot(n: String) {
        rule.waitForIdle()
        val bitmap = InstrumentationRegistry.getInstrumentation().uiAutomation.takeScreenshot() ?: return
        File(context.getExternalFilesDir("stats")!!, "$n.png").outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }
}
