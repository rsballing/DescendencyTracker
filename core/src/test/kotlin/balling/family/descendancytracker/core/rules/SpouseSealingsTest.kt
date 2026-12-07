package balling.family.descendancytracker.core.rules

import balling.family.descendancytracker.core.model.FamilyGraph
import balling.family.descendancytracker.core.model.OrdinanceEntry
import balling.family.descendancytracker.core.model.OrdinanceStatus
import balling.family.descendancytracker.core.model.Person
import balling.family.descendancytracker.core.model.SpouseLink
import balling.family.descendancytracker.core.model.StatusChoice
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SpouseSealingsTest {
    @Test
    fun eachMarriageKeepsItsOwnStatus() {
        val graph = FamilyGraph(
            listOf(Person(id = 1, preferredName = "Hans"), Person(id = 2, preferredName = "Anna"), Person(id = 3, preferredName = "Maren")),
            emptyList(),
            listOf(
                SpouseLink(10, 1, 2, marriageDateText = "1850", sealing = OrdinanceEntry(OrdinanceStatus.COMPLETE)),
                SpouseLink(11, 3, 1, sealing = OrdinanceEntry(OrdinanceStatus.OPEN)),
            ),
            emptyList(),
        )
        val sealings = SpouseSealings.of(graph, 1)
        assertEquals(listOf("Anna" to StatusChoice.COMPLETE, "Maren" to StatusChoice.OPEN), sealings.map { it.spouseName to it.choice })
        assertEquals(listOf(StatusChoice.COMPLETE), SpouseSealings.of(graph, 2).map { it.choice })
        assertTrue(SpouseSealings.of(graph, 99).isEmpty())
    }

    @Test
    fun summaryCountsAndASharedStatusOnlyWhenAllAgree() {
        assertTrue(SpouseSealings.summary(emptyList()).none)
        val mixed = SpouseSealings.summary(listOf(StatusChoice.COMPLETE, StatusChoice.OPEN, StatusChoice.UNKNOWN))
        assertEquals(SealingSummary(3, 1, 1, null), mixed)
        assertNull(mixed.shared)
        assertEquals(StatusChoice.COMPLETE, SpouseSealings.summary(listOf(StatusChoice.COMPLETE, StatusChoice.COMPLETE)).shared)
    }
}
