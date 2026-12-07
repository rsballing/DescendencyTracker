package balling.family.descendancytracker.core.rules

import balling.family.descendancytracker.core.model.FamilyGraph
import balling.family.descendancytracker.core.model.ParentChildLink
import balling.family.descendancytracker.core.model.Person
import balling.family.descendancytracker.core.model.ReviewedStatus
import balling.family.descendancytracker.core.model.SpouseLink
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class FamilyMapTest {
    private fun p(id: Long, name: String, birth: String? = "1850", noChildren: Boolean = false, reviewed: ReviewedStatus = ReviewedStatus.NOT_REVIEWED) =
        Person(id = id, preferredName = name, birthDateText = birth, confirmedNoChildren = noChildren, reviewedStatus = reviewed)

    // Hans married Anna (1845) then Maren (1852); a child with Karen, never married; one child with no other parent.
    private val people = listOf(
        p(1, "Hans"), p(2, "Anna"), p(3, "Maren"), p(4, "Karen"),
        p(10, "A1"), p(11, "A2"), p(12, "M1"), p(13, "K1"), p(14, "Solo", birth = null),
        p(20, "Father"), p(21, "Mother"), p(22, "Brother"), p(23, "Half sister"),
    )
    private val links = listOf(
        ParentChildLink(1, 1, 10), ParentChildLink(2, 2, 10), ParentChildLink(3, 1, 11), ParentChildLink(4, 2, 11),
        ParentChildLink(5, 1, 12), ParentChildLink(6, 3, 12), ParentChildLink(7, 1, 13), ParentChildLink(8, 4, 13),
        ParentChildLink(9, 1, 14),
        ParentChildLink(20, 20, 1), ParentChildLink(21, 21, 1), ParentChildLink(22, 20, 22), ParentChildLink(23, 21, 22),
        ParentChildLink(24, 21, 23),
    )
    private val spouses = listOf(SpouseLink(1, 1, 3, marriageDateText = "1852"), SpouseLink(2, 2, 1, marriageDateText = "1845"), SpouseLink(3, 20, 21))
    private val graph = FamilyGraph(people, links, spouses, emptyList())

    @Test
    fun childrenAreGroupedByTheirOtherParent() {
        val families = FamilyMap.families(graph, 1)
        assertEquals(listOf("Anna", "Maren", "Karen", null), families.map { it.partner?.preferredName })
        assertEquals(listOf(listOf("A1", "A2"), listOf("M1"), listOf("K1"), listOf("Solo")), families.map { f -> f.children.map { it.preferredName } })
        assertEquals(listOf(true, true, false, false), families.map { it.spouseLink != null })
    }

    @Test
    fun aSpouseWithNoChildrenIsStillAFamily() {
        val g = FamilyGraph(listOf(p(1, "Ole"), p(2, "Ingrid")), emptyList(), listOf(SpouseLink(1, 1, 2)), emptyList())
        assertEquals(listOf("Ingrid" to 0), FamilyMap.families(g, 1).map { it.partner?.preferredName to it.children.size })
    }

    @Test
    fun fullSiblingsComeBeforeHalfSiblings() {
        assertEquals(listOf("Brother", "Half sister"), FamilyMap.siblings(graph, 1).map { it.preferredName })
        assertEquals(emptyList<Person>(), FamilyMap.siblings(graph, 20))
    }

    @Test
    fun gapsAndChildrenStates() {
        assertEquals(listOf(MapGap.NO_PARENT, MapGap.NOT_DONE), FamilyMap.gaps(graph, graph.person(2)!!))
        assertEquals(listOf(MapGap.CHILDREN_NOT_REVIEWED, MapGap.NOT_DONE), FamilyMap.gaps(graph, graph.person(22)!!))
        assertEquals(listOf(MapGap.ONE_PARENT, MapGap.BIRTH_MISSING, MapGap.CHILDREN_NOT_REVIEWED, MapGap.NOT_DONE), FamilyMap.gaps(graph, graph.person(14)!!))
        assertEquals(listOf(MapGap.NOT_DONE), FamilyMap.gaps(graph, graph.person(1)!!))
        val doneHans = graph.person(1)!!.copy(reviewedStatus = ReviewedStatus.REVIEWED)
        assertEquals(emptyList<MapGap>(), FamilyMap.gaps(graph, doneHans))
        val confirmed = FamilyGraph(listOf(p(1, "X", noChildren = true), p(2, "Y", reviewed = ReviewedStatus.REVIEWED)), emptyList(), emptyList(), emptyList())
        assertEquals(ChildrenState.CONFIRMED_NONE, FamilyMap.childrenState(confirmed, confirmed.person(1)!!))
        assertEquals(ChildrenState.REVIEWED_NONE, FamilyMap.childrenState(confirmed, confirmed.person(2)!!))
        assertEquals(ChildrenState.RECORDED, FamilyMap.childrenState(graph, graph.person(1)!!))
    }

    @Test
    fun anUnlinkedParentIsSuggestedOnlyWithEvidence() {
        // Solo has only Hans linked; Hans has two spouses, so neither is suggested.
        assertNull(FamilyMap.expectedParent(graph, 14))
        // Half sister has only Mother linked, and Mother's one spouse is Father.
        assertEquals("Father", FamilyMap.expectedParent(graph, 23)?.preferredName)
        assertNull(FamilyMap.expectedParent(graph, 1))
        assertNull(FamilyMap.expectedParent(graph, 2))
    }
}
