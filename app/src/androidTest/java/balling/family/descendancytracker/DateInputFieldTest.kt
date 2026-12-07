package balling.family.descendancytracker

import androidx.activity.ComponentActivity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.test.swipe
import androidx.compose.ui.test.performTouchInput
import androidx.compose.foundation.layout.Column
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsNotFocused
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.isPopup
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performImeAction
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.test.ext.junit.runners.AndroidJUnit4
import balling.family.descendancytracker.core.rules.DateOrder
import balling.family.descendancytracker.ui.components.DateInputField
import balling.family.descendancytracker.ui.components.rememberDateFocusChain
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Date entry: Exact wheels, About year, Other free text with live "Reads as", Next to the following field, no sheet. */
@RunWith(AndroidJUnit4::class)
class DateInputFieldTest {
    @get:Rule
    val rule = createAndroidComposeRule<ComponentActivity>()

    private enum class Field { BIRTH, DEATH }

    private var birth by mutableStateOf("")
    private var death by mutableStateOf("")

    /** Birth and death date fields wired through the same focus chain the editor uses. */
    private fun setUp(fontScale: Float = 1f, initialBirth: String = "", initialDeath: String = "") {
        birth = initialBirth
        death = initialDeath
        rule.setContent {
            val density = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(density.density, fontScale)) {
                MaterialTheme {
                    val chain = rememberDateFocusChain(Field.entries)
                    Column {
                        DateInputField("Birth date", birth, { birth = it }, DateOrder.DAY_MONTH_YEAR, chain, Field.BIRTH, Modifier.testTag("birth"), suggestedYear = 1884)
                        DateInputField("Death date", death, { death = it }, DateOrder.DAY_MONTH_YEAR, chain, Field.DEATH, Modifier.testTag("death"))
                    }
                }
            }
        }
    }

    /** The text box inside the date field tagged [tag] (About or Other mode). */
    private fun field(tag: String) = rule.onNode(hasAnyAncestor(hasTestTag(tag)) and hasSetTextAction())
    private fun mode(tag: String, label: String) = rule.onNode(hasAnyAncestor(hasTestTag(tag)) and hasText(label) and hasClickAction())
    private fun wheel(tag: String, name: String) = rule.onNode(hasAnyAncestor(hasTestTag(tag)) and hasContentDescription(name))

    private fun hasEditableText(text: String) = SemanticsMatcher.expectValue(SemanticsProperties.EditableText, AnnotatedString(text))
    private fun hasState(text: String) = SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, text)

    private fun imeVisible(): Boolean {
        var visible = false
        rule.runOnUiThread {
            visible = ViewCompat.getRootWindowInsets(rule.activity.window.decorView)?.isVisible(WindowInsetsCompat.Type.ime()) == true
        }
        return visible
    }

    @Test
    fun aBlankDateOffersTheThreeModesAndNothingElse() {
        setUp()
        listOf("Exact", "About", "Other").forEach { mode("birth", it).assertIsDisplayed().assertIsNotSelected() }
        assertTrue(rule.onAllNodes(hasAnyAncestor(hasTestTag("birth")) and hasSetTextAction()).fetchSemanticsNodes().isEmpty())
    }

    @Test
    fun theModeFollowsTheValue() {
        setUp(initialBirth = "abt 1850", initialDeath = "14 Jun 1904")
        mode("birth", "About").assertIsSelected()
        field("birth").assert(hasEditableText("1850"))
        mode("death", "Exact").assertIsSelected()
        wheel("death", "Day").assert(hasState("14"))
        wheel("death", "Month").assert(hasState("Jun"))
        wheel("death", "Year").assert(hasState("1904"))
        // A value from outside (Capture) moves the field to the mode that shows it.
        rule.runOnIdle { birth = "bef 1900" }
        mode("birth", "Other").assertIsSelected()
        field("birth").assert(hasEditableText("bef 1900"))
    }

    @Test
    fun aboutTakesJustTheYear() {
        setUp()
        mode("birth", "About").performClick()
        field("birth").performTextInput("1904")
        rule.runOnIdle { assertEquals("abt 1904", birth) }
        rule.onNodeWithText("Reads as: abt 1904 · Unknown").assertIsDisplayed()
    }

    @Test
    fun exactWheelsStartAtTheSuggestedYearAndSetTheDate() {
        setUp()
        mode("birth", "Exact").performClick()
        wheel("birth", "Year").assert(hasState("1884"))
        rule.runOnIdle { assertEquals("", birth) }
        wheel("birth", "Month").performSemanticsAction(SemanticsActions.SetProgress) { it(6f) }
        wheel("birth", "Day").performSemanticsAction(SemanticsActions.SetProgress) { it(14f) }
        rule.runOnIdle { assertEquals("14 Jun 1884", birth) }
        rule.onNodeWithText("Reads as: 14 Jun 1884 · Exact").assertIsDisplayed()
    }

    @Test
    fun aDayTurnedBeforeTheMonthIsKept() {
        setUp()
        mode("birth", "Exact").performClick()
        wheel("birth", "Day").performSemanticsAction(SemanticsActions.SetProgress) { it(31f) }
        wheel("birth", "Day").assert(hasState("31"))
        // February has no 31st: the day comes back into range.
        wheel("birth", "Month").performSemanticsAction(SemanticsActions.SetProgress) { it(2f) }
        rule.runOnIdle { assertEquals("29 Feb 1884", birth) }
    }

    /** Drags a wheel by [rows] rows: positive moves the values down, showing the previous one. */
    private fun drag(tag: String, name: String, rows: Int) {
        wheel(tag, name).performTouchInput {
            val step = 44.dp.toPx() * rows
            swipe(center, center.copy(y = center.y + step), durationMillis = 900)
        }
        rule.waitForIdle()
    }

    @Test
    fun dayAndMonthWheelsWrapAround() {
        setUp()
        mode("birth", "Exact").performClick()
        // Nothing is picked until a wheel is turned.
        wheel("birth", "Day").assert(hasState("—"))
        rule.runOnIdle { assertEquals("", birth) }

        wheel("birth", "Month").performSemanticsAction(SemanticsActions.SetProgress) { it(1f) }
        drag("birth", "Month", 1)
        wheel("birth", "Month").assert(hasState("Dec"))
        drag("birth", "Month", -1)
        wheel("birth", "Month").assert(hasState("Jan"))
        drag("birth", "Month", -1)
        wheel("birth", "Month").assert(hasState("Feb"))
        drag("birth", "Month", 1)
        wheel("birth", "Month").assert(hasState("Jan"))

        wheel("birth", "Day").performSemanticsAction(SemanticsActions.SetProgress) { it(1f) }
        drag("birth", "Day", 1)
        wheel("birth", "Day").assert(hasState("31"))
        rule.runOnIdle { assertEquals("31 Jan 1884", birth) }
        drag("birth", "Day", -1)
        wheel("birth", "Day").assert(hasState("1"))
        drag("birth", "Day", -1)
        wheel("birth", "Day").assert(hasState("2"))
        rule.runOnIdle { assertEquals("2 Jan 1884", birth) }
    }

    @Test
    fun switchingModesCarriesTheYear() {
        setUp(initialBirth = "14 Jun 1904")
        mode("birth", "About").performClick()
        rule.runOnIdle { assertEquals("abt 1904", birth) }
        mode("birth", "Exact").performClick()
        rule.runOnIdle { assertEquals("1904", birth) }
        wheel("birth", "Year").assert(hasState("1904"))
    }

    @Test
    fun clearEmptiesTheDate() {
        setUp(initialBirth = "14 Jun 1904")
        rule.onNodeWithContentDescription("Clear birth date").performClick()
        rule.runOnIdle { assertEquals("", birth) }
        wheel("birth", "Year").assert(hasState("1884"))
    }

    @Test
    fun unreadableTextShowsAnError() {
        setUp()
        mode("birth", "Other").performClick()
        field("birth").performTextInput("31 2 1904")
        rule.onNodeWithText("Can't read this date").assertIsDisplayed()
    }

    @Test
    fun imeNextOnBirthMovesToDeathAndCommits() {
        setUp(initialDeath = "bef 1990")
        mode("birth", "Other").performClick()
        field("birth").performClick()
        field("birth").performTextInput("14 6 1904")
        field("birth").performImeAction()
        field("death").assertIsFocused()
        field("birth").assertIsNotFocused()
        rule.runOnIdle { assertEquals("14 Jun 1904", birth) }
        field("death").performImeAction()
        field("death").assertIsNotFocused()
    }

    @Test
    fun chipsReplaceTheQualifierAndKeepTheKeyboard() {
        setUp()
        mode("birth", "Other").performClick()
        field("birth").performClick()
        field("birth").performTextInput("1850")
        rule.waitForIdle()
        val keyboardWasUp = runCatching { rule.waitUntil(3_000) { imeVisible() }; true }.getOrDefault(false)

        rule.onNodeWithContentDescription("About").performClick()
        field("birth").assert(hasEditableText("abt 1850"))
        rule.onNodeWithContentDescription("Before").performClick()
        field("birth").assert(hasEditableText("bef 1850"))
        rule.onNodeWithText("Reads as: bef 1850 · Unknown").assertIsDisplayed()

        field("birth").assertIsFocused()
        if (keyboardWasUp) assertTrue("keyboard closed after tapping chips", imeVisible())
    }

    @Test
    fun noBottomSheetWhenADateFieldIsUsed() {
        setUp()
        mode("birth", "Other").performClick()
        field("birth").performClick()
        rule.waitForIdle()
        field("birth").assertIsFocused()
        mode("birth", "Exact").performClick()
        rule.waitForIdle()
        rule.onAllNodes(isDialog()).fetchSemanticsNodes().let { assertTrue("a dialog or sheet opened", it.isEmpty()) }
        rule.onAllNodes(isPopup()).fetchSemanticsNodes().let { assertTrue("a popup opened", it.isEmpty()) }
    }

    @Test
    fun chipLabelsAreWholeAtDoubleFontScale() {
        setUp(fontScale = 2f)
        mode("birth", "Other").performClick()
        field("birth").performClick()
        listOf("abt", "bef", "aft").forEach { label ->
            val node = rule.onNodeWithText(label, useUnmergedTree = true)
            node.assertIsDisplayed()
            val layouts = mutableListOf<TextLayoutResult>()
            node.fetchSemanticsNode().config[SemanticsActions.GetTextLayoutResult].action?.invoke(layouts)
            val layout = layouts.single()
            // The semantics layout is redone at the parent's full width (softWrap ignored), so compare the glyphs, not the box.
            assertTrue("$label is clipped", layout.getLineRight(0) <= layout.size.width && layout.multiParagraph.height <= layout.size.height)
            assertEquals("$label wrapped", 1, layout.lineCount)
            assertEquals("$label truncated", label.length, layout.layoutInput.text.length)
            assertFalse("$label ellipsized", layout.isLineEllipsized(0))
        }
    }
}
