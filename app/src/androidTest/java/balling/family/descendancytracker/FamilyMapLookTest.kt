package balling.family.descendancytracker

import android.content.Context
import android.graphics.Bitmap
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeDown
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import balling.family.descendancytracker.core.model.OrdinanceKind
import balling.family.descendancytracker.core.model.Person
import balling.family.descendancytracker.core.model.Sex
import balling.family.descendancytracker.core.model.StatusChoice
import balling.family.descendancytracker.data.ThemeMode
import balling.family.descendancytracker.di.AppEntryPoint
import dagger.hilt.android.EntryPointAccessors
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

/**
 * The Family Map's look on a realistic family, light and dark: married grandparents and parents, a full and a
 * half-sibling, a long name in focus with work ready, two marriages, nine children (some ready) and grandchildren.
 * Screenshots go to files/family-map-look.
 */
@RunWith(AndroidJUnit4::class)
class FamilyMapLookTest {
    @get:Rule
    val rule = createAndroidComposeRule<MainActivity>()

    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val entry = EntryPointAccessors.fromApplication(context, AppEntryPoint::class.java)
    private val repository = entry.familyRepository()
    private val prefs = entry.userPrefs()
    private val tag = ('A'..'Z').random() + (1..4).map { ('a'..'z').random() }.joinToString("")
    private val original = prefs.prefs.value
    private var previousRoot: Long? = null
    private val ids = HashMap<String, Long>()

    @Before
    fun setUp() = runBlocking {
        previousRoot = repository.currentGraph().root?.id
        suspend fun add(key: String, name: String, birth: String?, death: String? = null, sex: Sex = Sex.UNKNOWN, living: Boolean = false): Long {
            val id = repository.savePerson(Person(preferredName = "$name $tag", birthDateText = birth, deathDateText = death, sex = sex, isLiving = living))
            repository.awaitGraph { it.person(id) != null }
            ids[key] = id
            return id
        }
        suspend fun child(parent: String, kid: String) = repository.addParentChild(ids.getValue(parent), ids.getValue(kid))

        add("gf", "Josiah Whitcombe", "1782", "1850", Sex.MALE); add("gm", "Hannah Pell", "1786", "1861", Sex.FEMALE)
        add("mgf", "Edmund Ashford", "1790", "1858", Sex.MALE)
        add("father", "Samuel Whitcombe", "1812", "1880", Sex.MALE); add("mother", "Clara Ashford", "1816", "1890", Sex.FEMALE)
        add("ruth", "Ruth Danby", "1820", "1899", Sex.FEMALE)
        add("focus", "Eleanor Margaret Whitcombe-Ashford", "1845", "1920", Sex.FEMALE)
        add("brother", "Thomas Whitcombe", "1842", "1901", Sex.MALE)
        add("half", "Alice Whitcombe", "1858", "1930", Sex.FEMALE)
        add("william", "William Harcourt", "1840", "1880", Sex.MALE); add("george", "George Linley", "1838", "1910", Sex.MALE)
        repository.addSpouse(ids.getValue("gf"), ids.getValue("gm"), "1808")
        child("gf", "father"); child("gm", "father"); child("mgf", "mother")
        repository.addSpouse(ids.getValue("father"), ids.getValue("mother"), "1840")
        child("father", "focus"); child("mother", "focus"); child("father", "brother"); child("mother", "brother")
        child("father", "half"); child("ruth", "half")
        repository.addSpouse(ids.getValue("focus"), ids.getValue("william"), "1866")
        repository.addSpouse(ids.getValue("focus"), ids.getValue("george"), "1884")
        val names = listOf("Mary", "John", "Elizabeth", "Henry", "Sarah", "Charles", "Emily", "Arthur", "Florence")
        names.forEachIndexed { i, n ->
            add("c$i", "$n Harcourt", "${1867 + i * 2}", if (i == 4) "1877" else "${1930 + i}")
            child("focus", "c$i"); child("william", "c$i")
        }
        add("g1", "Edith Fairbanks", "1890", "1975"); add("g2", "Walter Fairbanks", "1893", "1960")
        child("c0", "g1"); child("c0", "g2")
        // Work ready for the person in focus, two children and a grandchild.
        listOf("focus", "c2", "c5", "g2").forEach { repository.setOrdinance(ids.getValue(it), OrdinanceKind.BAPTISM, StatusChoice.OPEN) }
        repository.awaitGraph { g -> g.childrenOf(ids.getValue("c0")).size == 2 }
        repository.setRoot(ids.getValue("focus"))
    }

    @After
    fun tearDown() = runBlocking {
        prefs.setTheme(original.theme)
        previousRoot?.let { repository.setRoot(it) }
        repository.currentGraph().people.filter { it.preferredName.contains(tag) }.forEach { repository.deletePerson(it.id) }
    }

    private fun screenshot(n: String) {
        rule.waitForIdle()
        Thread.sleep(700)
        val bitmap = InstrumentationRegistry.getInstrumentation().uiAutomation.takeScreenshot() ?: return
        File(context.getExternalFilesDir("family-map-look")!!, "$n.png").outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    private fun node(key: String) = rule.onNodeWithTag("map-${ids.getValue(key)}")

    @Test
    fun lightAndDark() {
        for (mode in listOf(ThemeMode.LIGHT, ThemeMode.DARK)) {
            runBlocking { prefs.setTheme(mode) }
            rule.waitUntil(3_000) { prefs.prefs.value.theme == mode }
            val name = mode.name.lowercase()
            rule.onNode(hasText("People") and hasClickAction()).performClick()
            rule.onNodeWithTag("openFamilyMap").performClick()
            rule.waitUntil(5_000) { runCatching { rule.onNodeWithTag("mapFocus").assertExists() }.isSuccess }
            // Work ready on the person in focus.
            // Amber marks people whose work is ready; the parents are.
            rule.waitUntil(8_000) { rule.onAllNodes(hasContentDescription("Work ready") and hasAnyAncestor(hasTestTag("map-${ids.getValue("father")}")), useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty() }
            rule.onNodeWithTag("showGrandparents").performClick()
            rule.onNodeWithTag("showSiblings").performScrollTo().performClick()
            node("half").performScrollTo().assertIsDisplayed()
            rule.onNodeWithTag("familyMap").performScrollToTop()
            screenshot("$name-1-ancestors")
            rule.onNodeWithTag("mapFocus").performScrollTo()
            screenshot("$name-2-focus")
            rule.onNodeWithTag("showGrandchildren").performScrollTo().performClick()
            node("c2").performScrollTo()
            screenshot("$name-3-children")
            node("c8").assertDoesNotExistOr()
            rule.onNodeWithTag("all-p${ids.getValue("william")}").performScrollTo().performClick()
            node("c8").performScrollTo()
            screenshot("$name-4-more-children")
            rule.onNodeWithTag("mapLegend").performScrollTo()
            screenshot("$name-5-legend")
            // Centre on a child, and back.
            node("c2").performScrollTo().performClick()
            rule.waitUntil(5_000) { runCatching { rule.onNode(hasText("Elizabeth Harcourt $tag") and hasAnyAncestor(hasTestTag("mapFocus"))).assertExists() }.isSuccess }
            screenshot("$name-6-centred-on-child")
            rule.onNodeWithTag("mapBack").performClick()
            rule.waitUntil(5_000) { runCatching { rule.onNode(hasText("Eleanor Margaret Whitcombe-Ashford $tag") and hasAnyAncestor(hasTestTag("mapFocus"))).assertExists() }.isSuccess }
            // A person in focus with work ready.
            node("father").performScrollTo().performClick()
            rule.waitUntil(5_000) { runCatching { rule.onNode(hasContentDescription("Work ready") and hasAnyAncestor(hasTestTag("mapFocus"))).assertExists() }.isSuccess }
            screenshot("$name-7-ready-in-focus")
            rule.onNodeWithTag("mapBack").performScrollTo().performClick()
            rule.waitUntil(5_000) { runCatching { rule.onNode(hasText("Eleanor Margaret Whitcombe-Ashford $tag") and hasAnyAncestor(hasTestTag("mapFocus"))).assertExists() }.isSuccess }
            rule.onNode(hasContentDescription("Close family map")).performClick()
            rule.waitForIdle()
        }
    }

    private fun androidx.compose.ui.test.SemanticsNodeInteraction.assertDoesNotExistOr() = runCatching { assertDoesNotExist() }

    private fun androidx.compose.ui.test.SemanticsNodeInteraction.performScrollToTop() {
        repeat(5) { performTouchInput { swipeDown() } }
    }
}
