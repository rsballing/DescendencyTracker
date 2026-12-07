package balling.family.descendancytracker.core.rules

import balling.family.descendancytracker.core.model.FamilyGraph
import balling.family.descendancytracker.core.model.OrdinanceEntry
import balling.family.descendancytracker.core.model.OrdinanceStatus
import balling.family.descendancytracker.core.model.ParentChildLink
import balling.family.descendancytracker.core.model.Person
import balling.family.descendancytracker.core.model.PersonOrdinances
import balling.family.descendancytracker.core.model.ReviewedStatus
import balling.family.descendancytracker.core.model.SpouseLink
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId

class FamilyStatsTest {
    private val zone = ZoneId.of("America/Denver")
    private val today = LocalDate.of(2026, 12, 2) // a Wednesday

    private fun p(id: Long, created: String?, done: String? = null, root: Boolean = false) = Person(
        id = id, preferredName = "P$id", createdAt = created, isRoot = root, lastReviewedOn = done,
        reviewedStatus = if (done != null) ReviewedStatus.REVIEWED else ReviewedStatus.NOT_REVIEWED,
    )

    private fun stats(vararg people: Person) = FamilyStats.of(FamilyGraph(people.toList(), emptyList(), emptyList(), emptyList()), today, zone)

    @Test
    fun countsByPeriodInLocalTime() {
        val s = stats(
            p(1, "2026-12-02T15:00:00Z"),
            p(2, "2026-12-01T05:00:00Z"), // still 30 November in Denver, the Monday of this week
            p(3, "2026-01-05 10:00:00"),  // as the desktop writes it
            p(4, "2025-12-31"),
            p(5, null),
        )
        assertEquals(PeriodCounts(today = 1, week = 2, month = 1, year = 3, all = 5), s.entered)
        assertEquals(1, s.lastMonth)
        assertEquals(12, s.months.size)
        assertEquals(MonthCount(YearMonth.of(2026, 1), 1), s.months.first())
        assertEquals(MonthCount(YearMonth.of(2026, 12), 1), s.months.last())
    }

    @Test
    fun doneCountsOnlyPeopleMarkedDone() {
        val s = stats(p(1, null, done = "2026-12-01"), p(2, null, done = "2026-03-01"), p(3, null))
        assertEquals(1, s.done.month)
        assertEquals(2, s.done.year)
        assertEquals(2, s.done.all)
    }

    @Test
    fun yearsOfWork() {
        assertEquals(0, stats().streak.longest)
        assertNull(stats().bestMonth)
        // Every month of 2024, then a hundred on one day of 2025.
        val people = (1..12).map { p(it.toLong(), "2024-%02d-15".format(it)) } + (1..100).map { p(100L + it, "2025-06-01") }
        val s = stats(*people.toTypedArray())
        assertEquals(13, s.activeDays)
        assertEquals(12, s.longestMonths)
        assertEquals(1, s.bigYears)
        assertEquals(1, s.everyMonthYears)
        assertEquals(2, s.yearsSinceFirst)
    }

    @Test
    fun everyKindHasRisingLevelsAndIsCounted() {
        AchievementKind.entries.forEach { assertEquals(it.name, it.tiers.sorted().distinct(), it.tiers) }
        assertEquals(AchievementKind.entries.toSet(), stats().achievements.map { it.kind }.toSet())
    }

    @Test
    fun treeAndOrdinances() {
        val complete = OrdinanceEntry(OrdinanceStatus.COMPLETE)
        val g = FamilyGraph(
            listOf(p(1, null, root = true), p(2, null), p(3, null)),
            listOf(ParentChildLink(1, 2, 1), ParentChildLink(2, 3, 2)),
            listOf(SpouseLink(1, 2, 3, sealing = complete), SpouseLink(2, 2, 99, sealing = complete)),
            listOf(PersonOrdinances(3, complete, complete, complete, complete, complete)),
        )
        val s = FamilyStats.of(g, today, zone)
        assertEquals(2, s.generations)
        assertEquals(2, s.ancestors)
        assertEquals(1, s.marriages)
        assertEquals(6, s.ordinancesComplete)
        assertEquals(1, s.peopleOrdinancesComplete)
        assertEquals(2, s.peopleOrdinancesToDo)
    }

    @Test
    fun achievementLevels() {
        val a = Achievement(AchievementKind.ENTERED, 30)
        assertEquals(3, a.earned)
        assertEquals(50, a.next)
        assertNull(Achievement(AchievementKind.ENTERED, 99_999).next)
        assertEquals(0, Achievement(AchievementKind.DONE, 0).earned)
    }
}
