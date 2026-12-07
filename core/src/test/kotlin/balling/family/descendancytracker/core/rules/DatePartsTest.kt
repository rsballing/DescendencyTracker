package balling.family.descendancytracker.core.rules

import balling.family.descendancytracker.core.model.FamilyGraph
import balling.family.descendancytracker.core.model.ParentChildLink
import balling.family.descendancytracker.core.model.Person
import balling.family.descendancytracker.core.model.Sex
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class DatePartsTest {
    @Test
    fun modeFollowsTheValue() {
        assertNull(DateMode.of(""))
        assertEquals(DateMode.EXACT, DateMode.of("14 Jun 1904"))
        assertEquals(DateMode.EXACT, DateMode.of("June 1904"))
        assertEquals(DateMode.EXACT, DateMode.of("1904"))
        assertEquals(DateMode.ABOUT, DateMode.of("abt 1904"))
        assertEquals(DateMode.ABOUT, DateMode.of("circa 1904"))
        assertEquals(DateMode.OTHER, DateMode.of("abt 14 Jun 1904"))
        assertEquals(DateMode.OTHER, DateMode.of("bef 1900"))
        assertEquals(DateMode.OTHER, DateMode.of("bet 1850 and 1855"))
        assertEquals(DateMode.OTHER, DateMode.of("sometime in spring"))
        assertEquals(1904, DateMode.aboutYear("abt 1904"))
        assertNull(DateMode.aboutYear("1904"))
    }

    @Test
    fun partsRoundTripThroughText() {
        listOf("14 Jun 1904", "Jun 1904", "1904").forEach { assertEquals(it, DateParts.parse(it)?.text) }
        assertEquals(DateParts(14, 6, 1904), DateParts.parse("14 Jun 1904"))
        assertNull(DateParts.parse("abt 1904"))
        // A day without a month cannot be written, so it is dropped.
        assertEquals("1904", DateParts(14, null, 1904).text)
    }

    @Test
    fun clampingKeepsTheDayInItsMonth() {
        assertEquals(DateParts(28, 2, 1903), DateParts(31, 2, 1903).clamped())
        assertEquals(DateParts(29, 2, 1904), DateParts(31, 2, 1904).clamped())
        assertEquals(DateParts(29, 2, 2000), DateParts(30, 2, 2000).clamped())
        assertEquals(DateParts(28, 2, 1900), DateParts(30, 2, 1900).clamped())
        assertEquals(DateParts(30, 4, 1904), DateParts(31, 4, 1904).clamped())
    }

    @Test
    fun birthYearComesFromYoungestSiblingThenMotherThenFatherThenOldestChild() {
        assertEquals(2018, DateSuggestions.birthYear(listOf(2012, 2016, 2014), listOf(2040), 1990, 1988))
        assertEquals(1850, DateSuggestions.birthYear(emptyList(), listOf(1885, 1880, 1890), 1830, 1825))
        assertEquals(1845, DateSuggestions.birthYear(emptyList(), listOf(1885), null, 1825))
        assertEquals(1860, DateSuggestions.birthYear(emptyList(), listOf(1885, 1880, 1890), null, null))
        assertNull(DateSuggestions.birthYear(emptyList(), emptyList(), null, null))
    }

    @Test
    fun birthYearFromTheGraph() {
        val people = listOf(
            Person(id = 1, preferredName = "Subject"),
            Person(id = 2, preferredName = "Mother", sex = Sex.FEMALE, birthDateText = "abt 1830"),
            Person(id = 3, preferredName = "Father", sex = Sex.MALE, birthDateText = "4 May 1826"),
            Person(id = 4, preferredName = "Child", birthDateText = "1881"),
            Person(id = 5, preferredName = "Undated child"),
        )
        val links = listOf(ParentChildLink(id = 1, parentId = 2, childId = 1), ParentChildLink(id = 2, parentId = 3, childId = 1))
        val noChildren = FamilyGraph(people, links, emptyList(), emptyList())
        assertEquals(1850, DateSuggestions.birthYear(noChildren, 1))
        val withChildren = FamilyGraph(people, links + ParentChildLink(id = 3, parentId = 1, childId = 4) + ParentChildLink(id = 4, parentId = 1, childId = 5), emptyList(), emptyList())
        // Parents are dated, so the children do not decide it.
        assertEquals(1850, DateSuggestions.birthYear(withChildren, 1))
        val noParents = FamilyGraph(people, listOf(ParentChildLink(id = 3, parentId = 1, childId = 4)), emptyList(), emptyList())
        assertEquals(1861, DateSuggestions.birthYear(noParents, 1))
        // A dated sister: two years after her, whatever the parents say.
        val sister = Person(id = 6, preferredName = "Sister", birthDateText = "1856")
        val withSister = FamilyGraph(people + sister, links + ParentChildLink(id = 5, parentId = 2, childId = 6), emptyList(), emptyList())
        assertEquals(1858, DateSuggestions.birthYear(withSister, 1))
        val fatherOnly = FamilyGraph(people, links.drop(1), emptyList(), emptyList())
        assertEquals(1846, DateSuggestions.birthYear(fatherOnly, 1))
    }
}
