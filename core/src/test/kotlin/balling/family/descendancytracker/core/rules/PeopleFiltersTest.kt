package balling.family.descendancytracker.core.rules

import balling.family.descendancytracker.core.model.FamilyGraph
import balling.family.descendancytracker.core.model.ParentChildLink
import balling.family.descendancytracker.core.model.OrdinanceEntry
import balling.family.descendancytracker.core.model.OrdinanceStatus
import balling.family.descendancytracker.core.model.Person
import balling.family.descendancytracker.core.model.PersonOrdinances
import balling.family.descendancytracker.core.model.ReviewedStatus
import org.junit.Assert.assertEquals
import org.junit.Test

class PeopleFiltersTest {
    @Test
    fun bloodRelativesShareAnAncestorWithTheRoot() {
        val people = listOf(
            Person(id = 1, preferredName = "Grandpa"), Person(id = 2, preferredName = "Grandma"),
            Person(id = 3, preferredName = "Dad"), Person(id = 4, preferredName = "Mom"),
            Person(id = 5, preferredName = "Me", isRoot = true), Person(id = 6, preferredName = "Wife"),
            Person(id = 7, preferredName = "Son"), Person(id = 8, preferredName = "Aunt"),
            Person(id = 9, preferredName = "Uncle by marriage"), Person(id = 10, preferredName = "Cousin"),
            Person(id = 11, preferredName = "Mom's sister"),
        )
        var link = 0L
        fun pc(parent: Long, child: Long) = ParentChildLink(++link, parent, child)
        val graph = FamilyGraph(
            people,
            listOf(pc(1, 3), pc(2, 3), pc(3, 5), pc(4, 5), pc(5, 7), pc(6, 7), pc(1, 8), pc(8, 10), pc(9, 10)),
            emptyList(), emptyList(),
        )
        assertEquals(
            setOf("Grandpa", "Grandma", "Dad", "Mom", "Me", "Son", "Aunt", "Cousin"),
            PeopleFilters.apply(graph, setOf(PeopleFilter.BLOOD), "").map { it.preferredName }.toSet(),
        )
        // With no root person nobody counts.
        val noRoot = FamilyGraph(people.map { it.copy(isRoot = false) }, graph.parentLinks, emptyList(), emptyList())
        assertEquals(emptyList<Person>(), PeopleFilters.apply(noRoot, setOf(PeopleFilter.BLOOD), ""))
    }

    @Test
    fun noParentsKeepsOnlyPeopleWithNoParentEntered() {
        val people = listOf(Person(id = 1, preferredName = "Ole"), Person(id = 2, preferredName = "Ingrid"), Person(id = 3, preferredName = "Anna"))
        val graph = FamilyGraph(people, listOf(ParentChildLink(1, 1, 3), ParentChildLink(2, 2, 3)), emptyList(), emptyList())
        assertEquals(setOf("Ole", "Ingrid"), PeopleFilters.apply(graph, PeopleFilter.NO_PARENTS, "").map { it.preferredName }.toSet())
    }

    @Test
    fun filtersCombine() {
        val people = listOf(
            Person(id = 1, preferredName = "Ole", birthDateText = "1850"), Person(id = 2, preferredName = "Ingrid", birthDateText = "1990"),
            Person(id = 3, preferredName = "Anna", birthDateText = "1880"), Person(id = 4, preferredName = "Lars", birthDateText = "1870"),
        )
        // Ole is Anna's parent; Ingrid and Lars have neither parents nor children.
        val graph = FamilyGraph(people, listOf(ParentChildLink(1, 1, 3)), emptyList(), emptyList())
        fun names(vararg f: PeopleFilter) = PeopleFilters.apply(graph, f.toSet(), "", currentYear = 2026).map { it.preferredName }.toSet()
        assertEquals(setOf("Anna", "Ingrid", "Lars"), names(PeopleFilter.NO_CHILDREN))
        assertEquals(setOf("Ingrid", "Lars"), names(PeopleFilter.NO_PARENTS, PeopleFilter.NO_CHILDREN))
        assertEquals(setOf("Lars"), names(PeopleFilter.NO_PARENTS, PeopleFilter.NO_CHILDREN, PeopleFilter.BORN_110))
        assertEquals(4, names().size)
    }

    @Test
    fun inProgressMeansTheReviewIsUnderway() {
        val people = listOf(
            Person(id = 1, preferredName = "Ole", reviewedStatus = ReviewedStatus.IN_PROGRESS),
            Person(id = 2, preferredName = "Ingrid", reviewedStatus = ReviewedStatus.REVIEWED),
        )
        val graph = FamilyGraph(people, emptyList(), emptyList(), emptyList())
        assertEquals(listOf("Ole"), PeopleFilters.apply(graph, setOf(PeopleFilter.IN_PROGRESS), "").map { it.preferredName })
    }

    @Test
    fun aChildWhoDiedBeforeEightNeedsOnlyTheSealingToParents() {
        val complete = OrdinanceEntry(OrdinanceStatus.COMPLETE)
        val open = OrdinanceEntry(OrdinanceStatus.UNKNOWN)
        val people = listOf(
            // Died at 3, sealed to parents: nothing left, though baptism and the rest are not marked.
            Person(id = 1, preferredName = "Small", birthDateText = "4 Mar 1880", deathDateText = "1 Feb 1883"),
            // Died at 3, not yet sealed to parents.
            Person(id = 2, preferredName = "Unsealed", birthDateText = "1880", deathDateText = "1883"),
            // Died the day before turning eight, by full dates.
            Person(id = 3, preferredName = "Seven", birthDateText = "4 Mar 1880", deathDateText = "3 Mar 1888"),
            // Years eight apart with no days: counted as eight, so every ordinance is needed.
            Person(id = 4, preferredName = "Unclear", birthDateText = "1880", deathDateText = "1888"),
            // An adult with everything but the endowment.
            Person(id = 5, preferredName = "Adult", birthDateText = "1850", deathDateText = "1910"),
            Person(id = 6, preferredName = "Done", birthDateText = "1850", deathDateText = "1910"),
            Person(id = 7, preferredName = "Living", isLiving = true),
        )
        val ordinances = listOf(
            PersonOrdinances(1, sealedToParents = complete),
            PersonOrdinances(2, complete, complete, complete, complete, open),
            PersonOrdinances(3, sealedToParents = complete),
            PersonOrdinances(4, sealedToParents = complete),
            PersonOrdinances(5, complete, complete, complete, open, complete),
            PersonOrdinances(6, complete, complete, complete, complete, complete),
        )
        val graph = FamilyGraph(people, emptyList(), emptyList(), ordinances)
        assertEquals(
            setOf("Unsealed", "Unclear", "Adult"),
            PeopleFilters.apply(graph, setOf(PeopleFilter.ORDINANCES_TO_DO), "").map { it.preferredName }.toSet(),
        )
        assertEquals(true, PeopleFilters.diedBeforeEight(people[2]))
        assertEquals(false, PeopleFilters.diedBeforeEight(people[3]))
    }
}

class ChildOrdinancesTest {
    private val open = balling.family.descendancytracker.core.model.OrdinanceEntry(OrdinanceStatus.OPEN)

    @org.junit.Test
    fun onlyTheSealingToParentsIsLeftForAChildWhoDiedBeforeEight() {
        val child = Person(id = 1, preferredName = "C", birthDateText = "3 Mar 1900", deathDateText = "2 Mar 1908")
        val before = PersonOrdinances(1, open, open, open, open, open)
        val after = ChildOrdinances.enforce(child, before)
        ChildOrdinances.notApplicable.forEach { org.junit.Assert.assertEquals(OrdinanceStatus.NOT_APPLICABLE, after[it].status) }
        org.junit.Assert.assertEquals(open, after.sealedToParents)
        // Eight on the day of death, living, or no dates: left alone.
        listOf(
            child.copy(deathDateText = "3 Mar 1908"), child.copy(isLiving = true, deathDateText = null), child.copy(birthDateText = null),
        ).forEach { org.junit.Assert.assertEquals(before, ChildOrdinances.enforce(it, before)) }
    }
}
