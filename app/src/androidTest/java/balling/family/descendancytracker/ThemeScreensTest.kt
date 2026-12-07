package balling.family.descendancytracker

import android.content.Context
import android.graphics.Bitmap
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import balling.family.descendancytracker.core.model.OrdinanceKind
import balling.family.descendancytracker.core.model.Person
import balling.family.descendancytracker.core.model.StatusChoice
import balling.family.descendancytracker.data.FamilyRepository
import balling.family.descendancytracker.data.ThemeMode
import balling.family.descendancytracker.data.ThemePalette
import balling.family.descendancytracker.data.UserPrefs
import balling.family.descendancytracker.di.AppEntryPoint
import balling.family.descendancytracker.ui.editor.DraftStore
import dagger.hilt.android.EntryPointAccessors
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

/**
 * People, New person and Work Queue in all four presets (light and dark for the first three, Midnight always dark),
 * saved as screenshots under files/theme-screens, plus Settings → Appearance. The user's own theme is put back after.
 */
@RunWith(AndroidJUnit4::class)
class ThemeScreensTest {
    @get:Rule
    val rule = createAndroidComposeRule<MainActivity>()

    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val entry = EntryPointAccessors.fromApplication(context, AppEntryPoint::class.java)
    private val repository: FamilyRepository = entry.familyRepository()
    private val prefs: UserPrefs = entry.userPrefs()
    private val drafts: DraftStore = entry.draftStore()
    private val tag = ('A'..'Z').random() + (1..4).map { ('a'..'z').random() }.joinToString("")
    private val original = prefs.prefs.value
    private lateinit var draftsBefore: Set<String>

    @Before
    fun setUp() = runBlocking {
        draftsBefore = drafts.awaitLoaded().drafts.keys
        // A person whose work is ready, so the Ready badge shows on People and Work Queue.
        val id = repository.savePerson(Person(preferredName = "Anna Ready $tag", birthDateText = "1850", deathDateText = "1910"))
        repository.setOrdinance(id, OrdinanceKind.BAPTISM, StatusChoice.OPEN)
        Unit
    }

    @After
    fun tearDown() = runBlocking {
        prefs.setTheme(original.theme)
        prefs.setPalette(original.palette)
        (drafts.state.value.drafts.keys - draftsBefore).forEach { drafts.remove(it) }
        repository.currentGraph().people.filter { it.preferredName.contains(tag) }.forEach { repository.deletePerson(it.id) }
    }

    private fun apply(palette: ThemePalette, mode: ThemeMode) = runBlocking {
        prefs.setPalette(palette)
        prefs.setTheme(mode)
        rule.waitUntil(3_000) { prefs.prefs.value.palette == palette && prefs.prefs.value.theme == mode }
        rule.waitForIdle()
    }

    private fun screenshot(name: String) {
        rule.waitForIdle()
        Thread.sleep(300)
        val bitmap = InstrumentationRegistry.getInstrumentation().uiAutomation.takeScreenshot() ?: return
        val dir = context.getExternalFilesDir("theme-screens")!!
        File(dir, "$name.png").outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    private fun tab(label: String) = rule.onNode(hasText(label) and hasClickAction()).performClick()

    @Test
    fun peopleNewPersonAndWorkQueueInEveryPreset() {
        val variants = ThemePalette.entries.flatMap { p ->
            if (p.alwaysDark) listOf(p to ThemeMode.DARK) else listOf(p to ThemeMode.LIGHT, p to ThemeMode.DARK)
        }
        for ((palette, mode) in variants) {
            val name = "${palette.name.lowercase()}-${mode.name.lowercase()}"
            apply(palette, mode)
            tab("People")
            rule.onNodeWithTag("findPerson").assertIsDisplayed()
            screenshot("$name-1-people")

            rule.onNodeWithTag("addPerson").performClick()
            rule.onNodeWithTag("preferredName").performTextInput("Theme Check $tag")
            rule.onNodeWithTag("addRelationship").performScrollTo()
            screenshot("$name-2-new-person")
            rule.onNodeWithContentDescription("Back").performClick()

            tab("Work Queue")
            rule.waitUntil(3_000) { rule.onAllNodesWithContentDescription("Work ready").fetchSemanticsNodes().isNotEmpty() }
            screenshot("$name-3-work-queue")
            tab("People")
        }
    }

    @Test
    fun choosingAPresetAppliesAtOnceWithoutLosingEdits() {
        apply(ThemePalette.ULTRAMARINE, ThemeMode.LIGHT)
        rule.onNodeWithTag("addPerson").performClick()
        rule.onNodeWithTag("preferredName").performTextInput("Mid Edit $tag")
        rule.onNodeWithTag("pid").performTextInput("ZZZZ-999")
        apply(ThemePalette.CANYON, ThemeMode.LIGHT)
        apply(ThemePalette.MIDNIGHT, ThemeMode.LIGHT)
        // Same screen, same values: the theme recomposes in place.
        rule.onNodeWithTag("preferredName").assertTextContains("Mid Edit $tag")
        rule.onNodeWithTag("pid").assertTextContains("ZZZZ-999")
        screenshot("midnight-forced-dark-mid-edit")
        rule.onNodeWithContentDescription("Back").performClick()

        rule.onNodeWithContentDescription("Settings").performClick()
        rule.onNodeWithTag("openAppearance").performClick()
        rule.onNodeWithTag("palette-BLACKBERRY").performScrollTo()
        screenshot("settings-appearance-midnight")
        rule.onNodeWithTag("palette-BLACKBERRY").performClick()
        rule.waitUntil(3_000) { prefs.prefs.value.palette == ThemePalette.BLACKBERRY }
        rule.onNodeWithTag("palette-BLACKBERRY").assertIsDisplayed()
        screenshot("settings-appearance-blackberry")
        assertTrue(prefs.prefs.value.palette == ThemePalette.BLACKBERRY)
    }
}
