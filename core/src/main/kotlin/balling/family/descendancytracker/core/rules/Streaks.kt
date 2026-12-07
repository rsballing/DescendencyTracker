package balling.family.descendancytracker.core.rules

import java.time.LocalDate
import java.time.temporal.ChronoUnit

/**
 * A streak waiting to be made good: [missed] days call for [needed] people, of which [entered] are in, by the end of
 * [deadline]; null before the first person is entered, as the days to do it in start then.
 */
data class StreakHold(val missed: Int, val needed: Int, val entered: Int, val deadline: LocalDate?)

/** [current] includes a streak on [hold], which is not lost yet; [longest] counts only what is safe. */
data class Streak(val current: Int, val longest: Int, val hold: StreakHold?)

/**
 * Days in a row with someone entered. Missed days do not end a streak when enough is done on coming back:
 * [PER_MISSED_DAY] people for each day missed, within [DAYS_TO_CATCH_UP] days counting the day back. Missed days are
 * bridged, not added to the length, and a person makes good only one gap.
 */
object Streaks {
    const val PER_MISSED_DAY = 10
    const val DAYS_TO_CATCH_UP = 3

    /** [counts] is how many people were entered on each day. */
    fun of(counts: Map<LocalDate, Int>, today: LocalDate): Streak {
        val left = counts.filter { it.value > 0 && !it.key.isAfter(today) }.toMutableMap()
        val days = left.keys.sorted()
        if (days.isEmpty()) return Streak(0, 0, null)
        var run = 0
        var longest = 0
        var hold: StreakHold? = null
        var previous: LocalDate? = null
        // The length of the run since the gap still open, which is all that is safe while it is open.
        var safe = 0
        for (day in days) {
            val missed = previous?.let { missedBetween(it, day) } ?: 0
            if (missed > 0) {
                val needed = missed * PER_MISSED_DAY
                val lastDay = day.plusDays(DAYS_TO_CATCH_UP - 1L)
                val window = (0L until DAYS_TO_CATCH_UP).map(day::plusDays)
                val available = window.sumOf { left[it] ?: 0 }
                when {
                    available >= needed -> spend(left, window, needed)
                    !today.isAfter(lastDay) -> {
                        spend(left, window, available)
                        if (hold == null) hold = StreakHold(missed, needed, available, lastDay)
                        safe = 0
                    }
                    else -> { run = 0; safe = 0; hold = null }
                }
            }
            run++
            safe++
            longest = maxOf(longest, if (hold == null) run else safe)
            previous = day
        }
        val missedNow = missedBetween(previous!!, today)
        if (missedNow > 0 && hold == null) hold = StreakHold(missedNow, missedNow * PER_MISSED_DAY, 0, null)
        return Streak(run, longest, hold)
    }

    private fun missedBetween(earlier: LocalDate, later: LocalDate): Int = (ChronoUnit.DAYS.between(earlier, later) - 1).toInt().coerceAtLeast(0)

    private fun spend(left: MutableMap<LocalDate, Int>, window: List<LocalDate>, amount: Int) {
        var due = amount
        for (d in window) {
            val take = minOf(due, left[d] ?: 0)
            if (take > 0) left[d] = left.getValue(d) - take
            due -= take
        }
    }
}
