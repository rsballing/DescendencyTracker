package balling.family.descendancytracker.core.rules

import balling.family.descendancytracker.core.model.FamilyGraph
import balling.family.descendancytracker.core.model.OrdinanceKind
import balling.family.descendancytracker.core.model.OrdinanceStatus
import balling.family.descendancytracker.core.model.ReviewedStatus
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.time.temporal.ChronoUnit
import java.time.temporal.TemporalAdjusters

/** How many fall today, this week (from Monday), this month, this year and in all. */
data class PeriodCounts(val today: Int, val week: Int, val month: Int, val year: Int, val all: Int)

data class MonthCount(val month: YearMonth, val count: Int)

/** What has been entered and finished, counted from the people in the tree now (deleted people are left out). */
data class FamilyStats(
    val entered: PeriodCounts,
    val lastMonth: Int,
    /** The last twelve months, oldest first, this month last. */
    val months: List<MonthCount>,
    val bestMonth: MonthCount?,
    val streak: Streak,
    /** Days, and the longest run of months, with someone entered. */
    val activeDays: Int,
    val longestMonths: Int,
    /** Calendar years with [BIG_YEAR] or more entered, and with someone entered in all twelve months. */
    val bigYears: Int,
    val everyMonthYears: Int,
    /** Whole years since the first person was entered. */
    val yearsSinceFirst: Int,
    /** People whose review is marked Done, by the day it was marked. */
    val done: PeriodCounts,
    val inProgress: Int,
    val ordinancesComplete: Int,
    /** Deceased people with nothing left to do, and those with something still to do. */
    val peopleOrdinancesComplete: Int,
    val peopleOrdinancesToDo: Int,
    val generations: Int,
    val ancestors: Int,
    val marriages: Int,
    val withPid: Int,
    val withBothParents: Int,
    val earliestBirthYear: Int?,
) {
    val achievements: List<Achievement>
        get() = listOf(
            Achievement(AchievementKind.ENTERED, entered.all),
            Achievement(AchievementKind.BEST_MONTH, bestMonth?.count ?: 0),
            Achievement(AchievementKind.STREAK, streak.longest),
            Achievement(AchievementKind.DONE, done.all),
            Achievement(AchievementKind.ORDINANCES, ordinancesComplete),
            Achievement(AchievementKind.GENERATIONS, generations),
            Achievement(AchievementKind.PIDS, withPid),
            Achievement(AchievementKind.PEOPLE_COMPLETE, peopleOrdinancesComplete),
            Achievement(AchievementKind.ACTIVE_DAYS, activeDays),
            Achievement(AchievementKind.MONTHS, longestMonths),
            Achievement(AchievementKind.BIG_YEARS, bigYears),
            Achievement(AchievementKind.EVERY_MONTH, everyMonthYears),
            Achievement(AchievementKind.ANNIVERSARIES, yearsSinceFirst),
        )

    companion object {
        const val BIG_YEAR = 100

        fun of(graph: FamilyGraph, today: LocalDate = LocalDate.now(), zone: ZoneId = ZoneId.systemDefault()): FamilyStats {
            val people = graph.people
            val createdOn = people.mapNotNull { dateOf(it.createdAt, zone) }
            val byMonth = createdOn.groupingBy { YearMonth.from(it) }.eachCount()
            val thisMonth = YearMonth.from(today)
            val done = people.filter { it.reviewedStatus == ReviewedStatus.REVIEWED }
            val byDay = createdOn.groupingBy { it }.eachCount()
            val deceased = people.filterNot { it.isLiving }
            val toDo = deceased.count { PeopleFilters.hasIncompleteOrdinance(graph, it) }
            val ancestors = graph.root?.let { graph.ancestorsWithGeneration(it.id) }.orEmpty()
            return FamilyStats(
                entered = periods(createdOn, people.size, today),
                lastMonth = byMonth[thisMonth.minusMonths(1)] ?: 0,
                months = (11L downTo 0L).map { back -> thisMonth.minusMonths(back).let { MonthCount(it, byMonth[it] ?: 0) } },
                bestMonth = byMonth.entries.maxWithOrNull(compareBy<Map.Entry<YearMonth, Int>> { it.value }.thenBy { it.key })
                    ?.let { MonthCount(it.key, it.value) },
                streak = Streaks.of(byDay, today),
                activeDays = byDay.size,
                longestMonths = longestMonths(byMonth.keys),
                bigYears = createdOn.groupingBy { it.year }.eachCount().count { it.value >= BIG_YEAR },
                everyMonthYears = byMonth.keys.groupingBy { it.year }.eachCount().count { it.value == 12 },
                yearsSinceFirst = createdOn.minOrNull()?.let { ChronoUnit.YEARS.between(it, today).toInt().coerceAtLeast(0) } ?: 0,
                done = periods(done.mapNotNull { dateOf(it.lastReviewedOn, zone) }, done.size, today),
                inProgress = people.count { it.reviewedStatus == ReviewedStatus.IN_PROGRESS },
                ordinancesComplete = people.sumOf { p ->
                    val o = graph.ordinances(p.id)
                    OrdinanceKind.personal.count { o[it].status == OrdinanceStatus.COMPLETE }
                } + graph.spouseLinks.count {
                    it.sealing.status == OrdinanceStatus.COMPLETE && graph.person(it.personAId) != null && graph.person(it.personBId) != null
                },
                peopleOrdinancesComplete = deceased.size - toDo,
                peopleOrdinancesToDo = toDo,
                generations = ancestors.values.maxOrNull() ?: 0,
                ancestors = ancestors.size,
                marriages = graph.spouseLinks.count { graph.person(it.personAId) != null && graph.person(it.personBId) != null },
                withPid = people.count { !it.fsPid.isNullOrBlank() },
                withBothParents = people.count { graph.parentLinksOf(it.id).size >= 2 },
                earliestBirthYear = people.mapNotNull { DateText.extractYear(it.birthDateText) }.minOrNull(),
            )
        }

        private fun periods(dates: List<LocalDate>, all: Int, today: LocalDate): PeriodCounts {
            val monday = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
            return PeriodCounts(
                today = dates.count { it == today },
                week = dates.count { it in monday..today },
                month = dates.count { YearMonth.from(it) == YearMonth.from(today) },
                year = dates.count { it.year == today.year },
                all = all,
            )
        }

        private fun longestMonths(months: Set<YearMonth>): Int {
            var longest = 0
            for (start in months) {
                if (start.minusMonths(1) in months) continue
                var length = 1
                while (start.plusMonths(length.toLong()) in months) length++
                longest = maxOf(longest, length)
            }
            return longest
        }

        /** The local day of a stored time: an instant, or a date with or without a time (as the desktop app writes). */
        fun dateOf(text: String?, zone: ZoneId): LocalDate? {
            val t = text?.trim()?.ifEmpty { null } ?: return null
            return runCatching { Instant.parse(t).atZone(zone).toLocalDate() }.getOrNull()
                ?: runCatching { LocalDate.parse(t.take(10)) }.getOrNull()
        }
    }
}

/** [years] marks those that take years to finish. */
enum class AchievementKind(val label: String, val one: String, val many: String, val years: Boolean, val tiers: List<Int>) {
    ENTERED("People entered", "person entered", "people entered", false,
        listOf(1, 10, 25, 50, 100, 250, 500, 1000, 2500, 5000, 10_000, 25_000, 50_000)),
    BEST_MONTH("Busiest month", "person in one month", "people in one month", false, listOf(5, 10, 25, 50, 100, 250, 500, 1000)),
    DONE("People done", "person done", "people done", false, listOf(1, 10, 25, 50, 100, 250, 500, 1000, 2500, 5000, 10_000, 25_000)),
    ORDINANCES("Ordinances complete", "ordinance complete", "ordinances complete", false,
        listOf(1, 10, 50, 100, 250, 500, 1000, 5000, 10_000, 25_000, 50_000, 100_000)),
    PEOPLE_COMPLETE("All ordinances complete", "person complete", "people complete", false,
        listOf(1, 10, 25, 50, 100, 250, 500, 1000, 2500, 5000, 10_000)),
    GENERATIONS("Generations back", "generation back", "generations back", false, listOf(2, 3, 4, 5, 6, 8, 10, 12, 15, 20, 25)),
    PIDS("FamilySearch PIDs", "person with a PID", "people with a PID", false, listOf(1, 10, 25, 50, 100, 250, 500, 1000, 2500, 5000, 10_000, 25_000)),
    STREAK("Days in a row", "day in a row", "days in a row", true, listOf(2, 3, 7, 14, 30, 60, 100, 200, 365, 500, 730, 1000, 1825, 3650)),
    MONTHS("Months in a row", "month in a row", "months in a row", true, listOf(2, 3, 6, 12, 18, 24, 36, 60, 84, 120)),
    ACTIVE_DAYS("Days of work", "day with someone entered", "days with someone entered", true,
        listOf(7, 30, 60, 100, 250, 500, 750, 1000, 1500, 2000, 3000, 3650)),
    BIG_YEARS("Years of 100 people", "year with 100 or more entered", "years with 100 or more entered", true, listOf(1, 2, 3, 5, 7, 10, 15, 20)),
    EVERY_MONTH("Every month of the year", "year with every month", "years with every month", true, listOf(1, 2, 3, 5, 7, 10, 15, 20)),
    ANNIVERSARIES("Anniversaries", "year since your first person", "years since your first person", true, listOf(1, 2, 3, 5, 7, 10, 15, 20, 25)),
}

/** How far [kind] has got: the levels reached, and the next one. */
data class Achievement(val kind: AchievementKind, val value: Int) {
    val earned: Int get() = kind.tiers.count { value >= it }
    val next: Int? get() = kind.tiers.firstOrNull { value < it }
    val progress: Float get() = next?.let { value.toFloat() / it } ?: 1f
}
