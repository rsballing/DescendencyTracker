package balling.family.descendancytracker.core.rules

import balling.family.descendancytracker.core.model.Person
import org.junit.Assert.assertEquals
import org.junit.Test

class PlaceLibraryTest {
    private val library = PlaceLibrary.of(
        listOf(
            Person(birthPlace = "Ribe, Denmark", deathPlace = "Aarhus, Denmark"),
            Person(birthPlace = "Ribe, Denmark"),
            Person(birthPlace = "ribe,  denmark"),
            Person(birthPlace = "Odense, Denmark", deathPlace = "Salt Lake City, Utah, USA"),
            Person(birthPlace = "Århus, Danmark"),
            Person(birthPlace = "Richfield, Utah, USA"),
            Person(birthPlace = "  "),
        )
    )

    private fun names(query: String) = library.suggest(query).map { it.name }

    @Test
    fun spellingsMergeIntoTheMostCommonOne() {
        assertEquals(PlaceEntry("Ribe, Denmark", 3), library.places.first())
        assertEquals(6, library.places.size)
    }

    @Test
    fun eachTypedWordStartsAWordOfThePlace() {
        assertEquals(listOf("Ribe, Denmark", "Richfield, Utah, USA"), names("ri"))
        assertEquals(listOf("Ribe, Denmark"), names("rib den"))
        assertEquals(listOf("Richfield, Utah, USA", "Salt Lake City, Utah, USA"), names("utah"))
        assertEquals(listOf("Salt Lake City, Utah, USA"), names("lake"))
        assertEquals(emptyList<String>(), names("ake"))
    }

    @Test
    fun placesStartingWithTheQueryComeBeforeMoreUsedOnes() {
        // "Denmark" is in three places, but none starts with it: the most used comes first.
        assertEquals(listOf("Ribe, Denmark", "Aarhus, Denmark", "Odense, Denmark"), names("denmark"))
        assertEquals(listOf("Odense, Denmark"), names("o"))
    }

    @Test
    fun accentsAndCaseDoNotMatter() {
        assertEquals(listOf("Århus, Danmark"), names("arhus"))
        assertEquals(listOf("Odense, Denmark"), names("ODENSE"))
    }

    @Test
    fun anExactMatchIsNotSuggestedAndBlankGivesTheMostUsed() {
        assertEquals(emptyList<String>(), names("Ribe, Denmark"))
        assertEquals("Ribe, Denmark", library.suggest("", limit = 3).first().name)
        assertEquals(3, library.suggest("", limit = 3).size)
    }
}
