package balling.family.descendancytracker

import android.content.Context
import android.graphics.Bitmap
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import balling.family.descendancytracker.core.model.Person
import balling.family.descendancytracker.di.AppEntryPoint
import dagger.hilt.android.EntryPointAccessors
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

/** Home goes straight back to People from deep in the tree; "no parents" keeps only people with none entered. */
@RunWith(AndroidJUnit4::class)
class HomeAndFiltersTest {
    @get:Rule
    val rule = createAndroidComposeRule<MainActivity>()

    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val repository = EntryPointAccessors.fromApplication(context, AppEntryPoint::class.java).familyRepository()
    private val tag = (1..5).map { ('a'..'z').random() }.joinToString("")

    @After
    fun tearDown() = runBlocking {
        repository.currentGraph().people.filter { it.preferredName.contains(tag) }.forEach { repository.deletePerson(it.id) }
    }

    private fun shown(t: String) = runCatching { rule.onNodeWithTag(t).assertExists() }.isSuccess

    @Test
    fun homeAndNoParentsFilter() {
        val (top, mid, low) = runBlocking {
            suspend fun add(name: String) = repository.savePerson(Person(preferredName = "$name $tag")).also { id -> repository.awaitGraph { it.person(id) != null } }
            val a = add("Grandpa"); val b = add("Dad"); val c = add("Kid")
            repository.addParentChild(a, b); repository.addParentChild(b, c)
            repository.awaitGraph { g -> g.parentsOf(c).isNotEmpty() }
            Triple(a, b, c)
        }
        rule.onNodeWithTag("findPerson").performTextInput(tag)
        // Held for half a second or more: what the filter means, and the filter stays off.
        // (The test clock is stepped by hand, so the tooltip's own short life does not run out before it is seen.)
        rule.mainClock.autoAdvance = false
        rule.onNodeWithTag("filter-NO_PARENTS").performTouchInput { down(center) }
        rule.mainClock.advanceTimeBy(800)
        rule.onNodeWithText("No parents entered").assertIsDisplayed()
        rule.onNodeWithTag("filter-NO_PARENTS").performTouchInput { up() }
        rule.mainClock.advanceTimeBy(100)
        rule.onNodeWithTag("filter-NO_PARENTS").assertIsOff()
        rule.mainClock.advanceTimeBy(5_000)
        rule.mainClock.autoAdvance = true
        rule.waitUntil(3_000) { runCatching { rule.onNodeWithText("No parents entered").assertDoesNotExist() }.isSuccess }
        rule.onNodeWithTag("filter-NO_PARENTS").performScrollTo().performClick()
        rule.waitUntil(5_000) { shown("person-$top") && !shown("person-$mid") && !shown("person-$low") }
        // Combined with No children: nobody here has neither.
        rule.onNodeWithTag("filter-NO_CHILDREN").performScrollTo().performClick()
        rule.waitUntil(5_000) { !shown("person-$top") && !shown("person-$mid") && !shown("person-$low") }
        rule.onNodeWithTag("filter-NO_PARENTS").performScrollTo().performClick()
        rule.waitUntil(5_000) { shown("person-$low") && !shown("person-$top") && !shown("person-$mid") }
        rule.onNodeWithTag("filter-NO_CHILDREN").assertIsOn()
        rule.onNodeWithTag("filterSummary").assertTextEquals("No children entered")
        screenshot("no-children")
        rule.onNodeWithTag("clearFilters").performClick()
        rule.waitUntil(5_000) { shown("person-$low") }

        // Three people deep, then Home.
        rule.onNodeWithTag("person-$low").performClick()
        rule.waitUntil(5_000) { shown("homeToPeople") }
        rule.onNode(hasText("Dad $tag") and hasClickAction()).performScrollTo().performClick()
        rule.waitUntil(5_000) { runCatching { rule.onNode(hasText("Grandpa $tag") and hasClickAction()).assertExists() }.isSuccess }
        rule.onNode(hasText("Grandpa $tag") and hasClickAction()).performScrollTo().performClick()
        rule.waitUntil(5_000) { runCatching { rule.onNode(hasText("Dad $tag") and hasClickAction()).assertExists() }.isSuccess }
        rule.onNodeWithTag("homeToPeople").performClick()
        rule.waitUntil(5_000) { shown("findPerson") }
        rule.onNodeWithTag("findPerson").assertIsDisplayed()
    }

    private fun screenshot(n: String) {
        rule.waitForIdle()
        val bitmap = InstrumentationRegistry.getInstrumentation().uiAutomation.takeScreenshot() ?: return
        File(context.getExternalFilesDir("home-filters")!!, "$n.png").outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }
}
