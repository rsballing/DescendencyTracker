package balling.family.descendancytracker

import android.content.Context
import android.graphics.Bitmap
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import balling.family.descendancytracker.core.model.Person
import balling.family.descendancytracker.di.AppEntryPoint
import dagger.hilt.android.EntryPointAccessors
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

/**
 * The Family Map on a phone: opened from People on the starting person, apart from Lines; a family with three
 * partners and nine children; centring and going back; research gaps and their actions; and coming back to the
 * same place after editing a birth date with Done at the bottom right while the keyboard is open.
 */
@RunWith(AndroidJUnit4::class)
class FamilyMapTest {
    @get:Rule
    val rule = createAndroidComposeRule<MainActivity>()

    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val repository = EntryPointAccessors.fromApplication(context, AppEntryPoint::class.java).familyRepository()
    private val tag = ('A'..'Z').random() + (1..4).map { ('a'..'z').random() }.joinToString("")
    private var previousRoot: Long? = null
    private val ids = HashMap<String, Long>()

    @Before
    fun setUp() = runBlocking {
        previousRoot = repository.currentGraph().root?.id
        suspend fun add(key: String, birth: String? = "1850", noChildren: Boolean = false) =
            repository.savePerson(Person(preferredName = "$key $tag", birthDateText = birth, confirmedNoChildren = noChildren)).also { id ->
                ids[key] = id
                // Room publishes the new row a moment later; links are checked against the published graph.
                repository.awaitGraph { it.person(id) != null }
            }
        // Hans has no birth date; married Anna (8 children) then Maren (1 child); one child with Karen, never married;
        // one child with no other parent linked. His parents are linked; Anna's are not.
        add("Hans", birth = null); add("Father", "1790"); add("Mother", "1795"); add("Brother", "1822")
        add("Anna", "1825"); add("Maren", "1830"); add("Karen", "1828")
        repository.addParentChild(ids["Father"]!!, ids["Hans"]!!); repository.addParentChild(ids["Mother"]!!, ids["Hans"]!!)
        repository.addParentChild(ids["Father"]!!, ids["Brother"]!!); repository.addParentChild(ids["Mother"]!!, ids["Brother"]!!)
        repository.addSpouse(ids["Hans"]!!, ids["Anna"]!!, "1845"); repository.addSpouse(ids["Hans"]!!, ids["Maren"]!!, "1860")
        for (i in 1..8) {
            val c = add("Child$i", "${1846 + i}", noChildren = i == 2)
            repository.addParentChild(ids["Hans"]!!, c); repository.addParentChild(ids["Anna"]!!, c)
        }
        val m = add("MarenKid", "1861"); repository.addParentChild(ids["Hans"]!!, m); repository.addParentChild(ids["Maren"]!!, m)
        val k = add("KarenKid", "1858"); repository.addParentChild(ids["Hans"]!!, k); repository.addParentChild(ids["Karen"]!!, k)
        val s = add("SoloKid", "1870"); repository.addParentChild(ids["Hans"]!!, s)
        val g = add("Grandkid", "1875"); repository.addParentChild(ids["Child1"]!!, g)
        repository.setRoot(ids["Hans"]!!)
    }

    @After
    fun tearDown() = runBlocking {
        previousRoot?.let { repository.setRoot(it) }
        repository.currentGraph().people.filter { it.preferredName.contains(tag) }.forEach { repository.deletePerson(it.id) }
    }

    private fun id(key: String) = ids.getValue(key)
    private fun name(key: String) = "$key $tag"

    private fun screenshot(n: String) {
        rule.waitForIdle()
        val bitmap = InstrumentationRegistry.getInstrumentation().uiAutomation.takeScreenshot() ?: return
        File(context.getExternalFilesDir("family-map")!!, "$n.png").outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    private fun focusIs(key: String) =
        rule.waitUntil(5_000) { runCatching { rule.onNode(hasText(name(key)) and hasAnyAncestor(hasTestTag("mapFocus"))).assertExists() }.isSuccess }

    private fun keyboardTop(): Float {
        var top = 0
        rule.runOnUiThread {
            val view = rule.activity.window.decorView
            top = view.height - (ViewCompat.getRootWindowInsets(view)?.getInsets(WindowInsetsCompat.Type.ime())?.bottom ?: 0)
        }
        return top / rule.activity.resources.displayMetrics.density
    }

    @Test
    fun aLargeFamilyWithSeveralPartnersAndComingBackAfterEditing() {
        // Lines first, to show the map is a separate destination that leaves Lines as it was.
        rule.onNode(hasText("Lines") and hasClickAction()).performClick()
        rule.onNode(hasText("People") and hasClickAction()).performClick()
        rule.onNodeWithTag("openFamilyMap").performClick()
        focusIs("Hans")
        screenshot("01-opened-on-starting-person")

        // Parents above; children grouped by partner: Anna open (6 of 8 shown), the others closed.
        rule.onNodeWithTag("map-${id("Father")}").assertIsDisplayed()
        rule.onNodeWithTag("all-p${id("Anna")}").performScrollTo().assertTextContains("Show all 8 children")
        rule.onNodeWithTag("map-${id("Child7")}").assertDoesNotExist()
        rule.onNodeWithTag("toggle-p${id("Maren")}").performScrollTo().performClick()
        rule.onNodeWithTag("map-${id("MarenKid")}").performScrollTo().assertIsDisplayed()
        rule.onNodeWithTag("family-p${id("Karen")}").performScrollTo()
        rule.onNode(hasText("not recorded as a spouse", substring = true) and hasAnyAncestor(hasTestTag("family-p${id("Karen")}"))).assertExists()
        rule.onNodeWithTag("family-none").performScrollTo().assertIsDisplayed()
        screenshot("02-families-by-partner")
        rule.onNodeWithTag("all-p${id("Anna")}").performScrollTo().performClick()
        rule.onNodeWithTag("map-${id("Child8")}").performScrollTo().assertIsDisplayed()

        // Siblings from the parents' group; grandchildren on request.
        rule.onNodeWithTag("showSiblings").performScrollTo().performClick()
        rule.onNodeWithTag("map-${id("Brother")}").assertIsDisplayed()
        rule.onNodeWithTag("showGrandchildren").performScrollTo().performClick()
        rule.onNodeWithTag("map-${id("Grandkid")}").performScrollTo().assertIsDisplayed()

        // Research gaps: Hans has no birth date.
        rule.onNodeWithTag("gapsToggle").performScrollTo().performClick()
        rule.onNodeWithTag("gap-BIRTH_MISSING").performScrollTo().assertIsDisplayed()
        rule.onNodeWithTag("gap-NOT_DONE").assertIsDisplayed()
        screenshot("03-research-gaps")

        // Birth date missing → the birth date editor. Enter a year with the keyboard open and tap Done, under the field.
        rule.onNodeWithTag("gap-BIRTH_MISSING").performClick()
        rule.onNodeWithTag("sectionEditor").assertIsDisplayed()
        rule.onNodeWithText("Other").performClick()
        val date = rule.onNode(hasSetTextAction() and hasAnyAncestor(hasTestTag("sectionEditor")) and hasText("Date", substring = true))
        date.performClick()
        date.performTextInput("1818")
        rule.waitUntil(3_000) { keyboardTop() < rule.onNodeWithTag("sectionEditor").getBoundsInRoot().bottom.value + 200 }
        val done = rule.onNodeWithTag("sectionDone").getBoundsInRoot()
        assertTrue("Done is under the date", done.top >= date.getBoundsInRoot().bottom)
        screenshot("04-birth-date-done-under-fields")
        rule.onNodeWithTag("sectionDone").performScrollTo().performClick()

        // Back on the map: same person, branches still open, gap gone once saved.
        focusIs("Hans")
        rule.waitUntil(6_000) { runBlocking { repository.currentGraph() }.person(id("Hans"))?.birthDateText == "1818" }
        rule.onNodeWithTag("map-${id("MarenKid")}").performScrollTo().assertIsDisplayed()
        rule.onNodeWithTag("map-${id("Child8")}").performScrollTo().assertIsDisplayed()
        rule.waitUntil(5_000) { runCatching { rule.onNodeWithTag("gap-BIRTH_MISSING").assertDoesNotExist() }.isSuccess }
        screenshot("05-back-after-editing")

        // Tap a partner to centre on her; she has no parents linked: Add missing parent opens the editor already set.
        rule.onNodeWithTag("map-${id("Anna")}").performScrollTo().performClick()
        focusIs("Anna")
        rule.onNodeWithTag("mapBack").assertTextContains("Back to ${name("Hans")}")
        rule.onNodeWithTag("noParent").performScrollTo().assertIsDisplayed()
        screenshot("06-centred-on-anna-gap")
        rule.onNodeWithTag("action-Add missing parent").performClick()
        rule.waitUntil(5_000) { runCatching { rule.onNodeWithText("New parent of ${name("Anna")}").assertIsDisplayed() }.isSuccess }
        rule.onNodeWithContentDescription("Back").performClick()
        focusIs("Anna")

        // Back to the person viewed before; Open profile goes to the record.
        rule.onNodeWithTag("mapBack").performScrollTo().performClick()
        focusIs("Hans")
        rule.onNodeWithTag("openProfile").performScrollTo().performClick()
        rule.onNodeWithText("Ordinances").assertIsDisplayed()
        rule.onNodeWithTag("viewFamilyMap").performClick()
        focusIs("Hans")
        assertEquals(1, runBlocking { repository.currentGraph() }.people.count { it.preferredName == name("Hans") })
    }
}
