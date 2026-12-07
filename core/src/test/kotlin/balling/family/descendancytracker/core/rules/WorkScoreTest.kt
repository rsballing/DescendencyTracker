package balling.family.descendancytracker.core.rules

import balling.family.descendancytracker.core.model.ChildrenListed
import balling.family.descendancytracker.core.model.FamilyGraph
import balling.family.descendancytracker.core.model.SpouseLink
import java.time.LocalDate
import balling.family.descendancytracker.core.model.OrdinanceEntry
import balling.family.descendancytracker.core.model.OrdinanceStatus
import balling.family.descendancytracker.core.model.ParentChildLink
import balling.family.descendancytracker.core.model.Person
import balling.family.descendancytracker.core.model.PersonOrdinances
import balling.family.descendancytracker.core.model.ReviewedStatus
import org.junit.Assert.assertEquals
import org.junit.Test

class WorkScoreTest {
    private val done = OrdinanceEntry(OrdinanceStatus.COMPLETE)

    @Test
    fun aDeceasedPersonWithNothingEntered() {
        val g = FamilyGraph(listOf(Person(id = 1, preferredName = "A")), emptyList(), emptyList(), emptyList())
        val s = WorkScores.of(g, g.person(1)!!)
        // 5 parents, 3 children, 2 spouse, 2 birth, 2 death, 4 not started, 5 ordinances x 2, 1 PID.
        assertEquals(29, s.total)
        assertEquals("5 ordinances to do · No parents linked · Review not started", s.summary())
    }

    @Test
    fun aFinishedPersonScoresNothing() {
        val p = Person(
            id = 1, preferredName = "A", fsPid = "KWJ1-ABC", birthDateText = "1850", deathDateText = "1920",
            confirmedNoChildren = true, confirmedNoSpouse = true, reviewedStatus = ReviewedStatus.REVIEWED,
        )
        val g = FamilyGraph(
            listOf(p, Person(id = 2, preferredName = "F"), Person(id = 3, preferredName = "M")),
            listOf(ParentChildLink(1, 2, 1), ParentChildLink(2, 3, 1)), emptyList(),
            listOf(PersonOrdinances(1, done, done, done, done, done)),
        )
        assertEquals(WorkScore(0, emptyList()), WorkScores.of(g, p))
    }

    @Test
    fun aChildWhoDiedYoungNeedsNoSpouseOrChildrenAndOneOrdinance() {
        val p = Person(id = 1, preferredName = "A", birthDateText = "1850", deathDateText = "1852", fsPid = "X", reviewedStatus = ReviewedStatus.IN_PROGRESS)
        val g = FamilyGraph(listOf(p), emptyList(), emptyList(), emptyList())
        // 5 parents, 2 in progress, 1 ordinance x 2.
        assertEquals(9, WorkScores.of(g, p).total)
    }

    @Test
    fun noMoreFindableLeavesOnlyReviewAndOrdinances() {
        val p = Person(id = 1, preferredName = "A", noMoreFindable = true, isLiving = true, fsPid = "X")
        val g = FamilyGraph(listOf(p), emptyList(), emptyList(), emptyList())
        assertEquals(listOf(WorkFactor.NOT_STARTED to 1), WorkScores.of(g, p).factors)
    }

    @Test
    fun rankedMostFirstThenByName() {
        val g = FamilyGraph(
            listOf(Person(id = 1, preferredName = "B Smith"), Person(id = 2, preferredName = "A Smith"), Person(id = 3, preferredName = "C", isLiving = true)),
            emptyList(), emptyList(), emptyList(),
        )
        assertEquals(listOf(2L, 1L, 3L), WorkScores.rank(g, g.people).map { it.first.id })
    }

    @Test
    fun nothingToDoIsLeftOutOfTheRanking() {
        val finished = Person(id = 1, preferredName = "Done", isLiving = true, noMoreFindable = true, fsPid = "X", reviewedStatus = ReviewedStatus.REVIEWED, lastReviewedOn = "2026-06-01")
        val g = FamilyGraph(listOf(finished, Person(id = 2, preferredName = "Open")), emptyList(), emptyList(), emptyList())
        assertEquals(listOf(2L), WorkScores.rank(g, g.people, today = LocalDate.of(2026, 12, 6)).map { it.first.id })
    }

    @Test
    fun closerRelativesRankFirst() {
        // Root 1; child 2; grandchild 3; grandchild's spouse 4; 5 not connected.
        val people = listOf(
            Person(id = 1, preferredName = "Root", isRoot = true), Person(id = 2, preferredName = "Child"),
            Person(id = 3, preferredName = "Grandchild"), Person(id = 4, preferredName = "In-law"), Person(id = 5, preferredName = "Stranger"),
        )
        val g = FamilyGraph(people, listOf(ParentChildLink(1, 1, 2), ParentChildLink(2, 2, 3)), listOf(SpouseLink(id = 1, personAId = 3, personBId = 4)), emptyList())
        val steps = WorkScores.stepsFromRoot(g)!!
        assertEquals(mapOf(1L to 0, 2L to 1, 3L to 2, 4L to 3), steps)
        val ranked = WorkScores.rank(g, listOf(people[4], people[3], people[2], people[1]))
        val closeness = ranked.associate { it.first.id to it.second.closeness }
        assertEquals(0.9, closeness.getValue(2), 1e-9)
        assertEquals(0.81, closeness.getValue(3), 1e-9)
        assertEquals(0.729, closeness.getValue(4), 1e-9)
        // Not connected: scaled to nothing, so last, though the raw score is the highest.
        assertEquals(5L, ranked.last().first.id)
        assertEquals(0.0, ranked.last().second.weighted, 1e-9)
        // The spouse of a 25th cousin 21 times removed: 74 steps.
        assertEquals(0.0004, WorkScores.closeness(74), 0.0001)
        // Without the weighting the stranger's higher raw score puts them ahead of the child.
        val raw = WorkScores.rank(g, people.drop(1), byCloseness = false).map { it.first.id }
        assert(raw.indexOf(5L) < raw.indexOf(2L))
    }

    @Test
    fun moreChildrenToFindCountsEvenWithChildrenLinked() {
        val parent = Person(id = 1, preferredName = "P", childrenListed = ChildrenListed.MORE)
        val g = FamilyGraph(listOf(parent, Person(id = 2, preferredName = "C")), listOf(ParentChildLink(1, 1, 2)), emptyList(), emptyList())
        assert(WorkFactor.CHILDREN in WorkScores.of(g, parent).factors.map { it.first })
        val all = Person(id = 3, preferredName = "Q", childrenListed = ChildrenListed.ALL)
        val g2 = FamilyGraph(listOf(all), emptyList(), emptyList(), emptyList())
        assert(WorkFactor.CHILDREN !in WorkScores.of(g2, all).factors.map { it.first })
    }

    @Test
    fun livingPeopleMarkedDoneAreDueAgainAfterAYear() {
        val today = LocalDate.of(2026, 12, 6)
        fun living(on: String?) = Person(id = 1, preferredName = "L", isLiving = true, reviewedStatus = ReviewedStatus.REVIEWED, lastReviewedOn = on)
        assert(!ReviewDue.isDue(living("2026-01-10"), today))
        assert(ReviewDue.isDue(living("2025-12-06"), today))
        assert(ReviewDue.isDue(living(null), today))
        assert(!ReviewDue.isDue(living("2020-01-01").copy(isLiving = false), today))
        val g = FamilyGraph(listOf(living("2024-05-01")), emptyList(), emptyList(), emptyList())
        assert(WorkFactor.REVIEW_DUE in WorkScores.of(g, g.person(1)!!, today).factors.map { it.first })
    }
}
