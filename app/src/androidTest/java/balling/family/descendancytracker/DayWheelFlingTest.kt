package balling.family.descendancytracker

import android.util.Log
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipe
import androidx.test.ext.junit.runners.AndroidJUnit4
import balling.family.descendancytracker.core.rules.DateOrder
import balling.family.descendancytracker.ui.components.DateInputField
import balling.family.descendancytracker.ui.components.rememberDateFocusChain
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
/** A flick on the day wheel lands near where it was aimed: at most two rows past where the finger let go. */
class DayWheelFlingTest {
    @get:Rule
    val rule = createAndroidComposeRule<ComponentActivity>()
    private var birth by mutableStateOf("")

    private fun day() = rule.onNode(hasAnyAncestor(hasTestTag("birth")) and hasContentDescription("Day"))
    private fun state() = day().fetchSemanticsNode().config[SemanticsProperties.StateDescription]

    @Test
    fun aFlickDoesNotCoastFarPastTheFinger() {
        rule.setContent {
            MaterialTheme {
                val chain = rememberDateFocusChain(listOf(0))
                Column { DateInputField("Birth date", birth, { birth = it }, DateOrder.DAY_MONTH_YEAR, chain, 0, Modifier.testTag("birth"), suggestedYear = 1884) }
            }
        }
        rule.onNode(hasAnyAncestor(hasTestTag("birth")) and hasText("Exact") and hasClickAction()).performClick()
        rule.waitForIdle()
        val rowPx = with(rule.density) { 44f * density }
        // Start from a set day, so every swipe moves from a number.
        day().performTouchInput { swipe(Offset(center.x, bottom - 4), Offset(center.x, bottom - 4 - rowPx), 1000) }
        rule.waitForIdle()
        for (duration in listOf(1000L, 400L, 200L, 120L, 80L)) {
            for (rowsMoved in listOf(2, 5)) {
                val before = state()
                day().performTouchInput {
                    val x = center.x
                    swipe(Offset(x, bottom - 4), Offset(x, bottom - 4 - rowsMoved * rowPx), duration)
                }
                rule.waitForIdle()
                Thread.sleep(800); rule.waitForIdle()
                val moved = Math.floorMod(state().toInt() - before.toInt(), 31)
                Log.i("WHEELPROBE", "duration=$duration rows=$rowsMoved before=$before after=${state()} moved=$moved")
                assertTrue("$duration ms swipe of $rowsMoved rows moved $moved", moved in rowsMoved..rowsMoved + 2)
                if (duration >= 400) assertEquals("a slow swipe lands where the finger stops", rowsMoved, moved)
            }
        }
    }
}
