package balling.family.descendancytracker

import android.content.Context
import android.graphics.Bitmap
import androidx.compose.ui.test.assertContentDescriptionEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import balling.family.descendancytracker.core.model.Person
import balling.family.descendancytracker.core.model.ReviewedStatus
import balling.family.descendancytracker.core.model.Sex
import balling.family.descendancytracker.di.AppEntryPoint
import dagger.hilt.android.EntryPointAccessors
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

/** The person header: name; years, sex and PID on one line; relative counts that jump; one research line. */
@RunWith(AndroidJUnit4::class)
class PersonHeaderTest {
    @get:Rule
    val rule = createAndroidComposeRule<MainActivity>()

    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val repository = EntryPointAccessors.fromApplication(context, AppEntryPoint::class.java).familyRepository()
    private val tag = ('A'..'Z').random() + (1..4).map { ('a'..'z').random() }.joinToString("")
    private var previousRoot: Long? = null

    @Before
    fun setUp() = runBlocking {
        previousRoot = repository.currentGraph().root?.id
        suspend fun add(person: Person) = repository.savePerson(person).also { id -> repository.awaitGraph { it.person(id) != null } }
        val ingrid = add(
            Person(
                preferredName = "Ingrid $tag", birthDateText = "1850", deathDateText = "1920", sex = Sex.FEMALE, fsPid = "KWJ1-ABC",
                confirmedNoChildren = true, noMoreFindable = true, reviewedStatus = ReviewedStatus.REVIEWED, lastReviewedOn = "2026-11-27",
            )
        )
        repository.addParentChild(add(Person(preferredName = "Father $tag")), ingrid)
        repository.addParentChild(add(Person(preferredName = "Mother $tag")), ingrid)
        repository.addSpouse(ingrid, add(Person(preferredName = "Ole $tag")), "1872")
        repository.setRoot(ingrid)
    }

    @After
    fun tearDown() = runBlocking {
        previousRoot?.let { repository.setRoot(it) }
        repository.currentGraph().people.filter { it.preferredName.contains(tag) }.forEach { repository.deletePerson(it.id) }
    }

    @Test
    fun headerIsCompact() {
        rule.onNode(hasText("People") and androidx.compose.ui.test.hasClickAction()).performClick()
        rule.onNodeWithTag("openFamilyMap").performClick()
        rule.onNodeWithTag("openProfile").performScrollTo().performClick()
        rule.waitUntil(5_000) { runCatching { rule.onNodeWithTag("headerFacts").assertExists() }.isSuccess }

        rule.onNode(hasText("1850–1920 · Female") and hasAnyAncestor(hasTestTag("headerFacts"))).assertIsDisplayed()
        rule.onNode(hasText("KWJ1-ABC") and hasAnyAncestor(hasTestTag("headerFacts"))).assertIsDisplayed()
        rule.onNodeWithTag("countParents").assertContentDescriptionEquals("2 parents")
        rule.onNodeWithTag("countSpouses").assertContentDescriptionEquals("1 spouse")
        rule.onNodeWithTag("countChildren").assertContentDescriptionEquals("No children, confirmed")
        rule.onNodeWithTag("headerResearch").assertTextContains("Reviewed 27 Nov 2026 · Complete, no more findable")
        screenshot("person-header")

        rule.onNodeWithTag("countChildren").performClick()
        rule.waitUntil(3_000) { runCatching { rule.onNodeWithText("Confirmed no children").assertIsDisplayed() }.isSuccess }
    }

    @Test
    fun yearlyReviewAndMoreChildren() {
        val living = runBlocking {
            val id = repository.savePerson(
                Person(
                    preferredName = "Lena $tag", isLiving = true, birthDateText = "1980", reviewedStatus = ReviewedStatus.REVIEWED,
                    lastReviewedOn = "2024-03-01", childrenListed = balling.family.descendancytracker.core.model.ChildrenListed.MORE,
                )
            )
            val son = repository.savePerson(Person(preferredName = "Lena's son $tag", isLiving = true))
            repository.awaitGraph { it.person(id) != null && it.person(son) != null }
            repository.addParentChild(id, son)
            repository.setRoot(id)
            repository.awaitGraph { it.root?.id == id && it.childrenOf(id).isNotEmpty() }
            id
        }
        rule.onNode(hasText("People") and androidx.compose.ui.test.hasClickAction()).performClick()
        rule.onNodeWithTag("openFamilyMap").performClick()
        rule.onNodeWithTag("openProfile").performScrollTo().performClick()
        rule.waitUntil(5_000) { runCatching { rule.onNodeWithTag("headerReviewDue").assertExists() }.isSuccess }
        rule.onNodeWithText("More children to find").performScrollTo().assertIsDisplayed()
        screenshot("review-due")
        rule.onNodeWithTag("headerReviewedAgain").performScrollTo().performClick()
        rule.waitUntil(5_000) { runCatching { rule.onNodeWithTag("headerReviewDue").assertDoesNotExist() }.isSuccess }
        org.junit.Assert.assertEquals(
            java.time.LocalDate.now().toString(),
            runBlocking { repository.currentGraph() }.person(living)!!.lastReviewedOn?.take(10),
        )
    }

    private fun screenshot(n: String) {
        rule.waitForIdle()
        val bitmap = InstrumentationRegistry.getInstrumentation().uiAutomation.takeScreenshot() ?: return
        File(context.getExternalFilesDir("person-header")!!, "$n.png").outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }
}
