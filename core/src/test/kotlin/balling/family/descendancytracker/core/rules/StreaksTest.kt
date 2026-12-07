package balling.family.descendancytracker.core.rules

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate

class StreaksTest {
    private fun day(n: Int): LocalDate = LocalDate.of(2026, 3, 1).plusDays(n - 1L)
    private fun streak(today: Int, vararg counts: Pair<Int, Int>) = Streaks.of(counts.associate { day(it.first) to it.second }, day(today))

    @Test
    fun unbrokenDays() {
        assertEquals(Streak(3, 3, null), streak(3, 1 to 1, 2 to 1, 3 to 1))
        // Today can still continue it.
        assertEquals(Streak(3, 3, null), streak(4, 1 to 1, 2 to 1, 3 to 1))
        assertEquals(Streak(0, 0, null), streak(4))
    }

    @Test
    fun aMissedDayIsMadeGoodByTenPeopleInThreeDays() {
        // Day 3 missed; 4 + 3 + 3 over days 4 to 6.
        assertEquals(Streak(5, 5, null), streak(6, 1 to 1, 2 to 1, 4 to 4, 5 to 3, 6 to 3))
        // All at once on the first day back.
        assertEquals(Streak(3, 3, null), streak(4, 1 to 1, 2 to 1, 4 to 10))
    }

    @Test
    fun eachMissedDayCallsForTenMore() {
        assertEquals(Streak(2, 2, null), streak(4, 1 to 1, 4 to 20))
        val short = streak(4, 1 to 1, 4 to 19)
        assertEquals(StreakHold(missed = 2, needed = 20, entered = 19, deadline = day(6)), short.hold)
        assertEquals(2, short.current)
        assertEquals(1, short.longest)
    }

    @Test
    fun onHoldUntilTheDaysRunOut() {
        // Not back yet: nothing lost.
        assertEquals(Streak(2, 2, StreakHold(1, 10, 0, null)), streak(4, 1 to 1, 2 to 1))
        // Back with too few, and time still left.
        assertEquals(StreakHold(1, 10, 4, day(6)), streak(6, 1 to 1, 2 to 1, 4 to 2, 5 to 2).hold)
        // Time is up: it starts again from the day back.
        val over = streak(7, 1 to 1, 2 to 1, 3 to 1, 5 to 2, 6 to 2, 7 to 2)
        assertEquals(6, over.current)
        val later = streak(8, 1 to 1, 2 to 1, 3 to 1, 5 to 2, 6 to 2, 7 to 2, 8 to 50)
        assertEquals(Streak(4, 4, null), later)
    }

    @Test
    fun onePersonMakesGoodOnlyOneGap() {
        // Days 2 and 4 missed. Twelve on day 5 cannot count for both.
        val s = streak(8, 1 to 1, 3 to 1, 5 to 12, 6 to 1, 7 to 1, 8 to 1)
        assertEquals(Streak(4, 4, null), s)
        assertNull(streak(8, 1 to 1, 3 to 1, 5 to 19, 6 to 1, 7 to 1, 8 to 1).hold)
        assertEquals(6, streak(8, 1 to 1, 3 to 1, 5 to 19, 6 to 1, 7 to 1, 8 to 1).current)
    }
}
