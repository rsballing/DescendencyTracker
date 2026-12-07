package balling.family.descendancytracker.core.rules

import balling.family.descendancytracker.core.model.DatePrecision
import balling.family.descendancytracker.core.model.ExternalSite
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class DateTextTest {
    @Test
    fun normalizesExactDates() {
        listOf("14 June 1904", "June 14, 1904", "6/14/1904", "1904-06-14", "14 Jun. 1904", "14th June 1904", "jun 14 1904")
            .forEach { assertEquals(it, "14 Jun 1904", DateText.normalize(it)) }
    }

    @Test
    fun normalizesPartialAndQualifiedDates() {
        assertEquals("Jun 1904", DateText.normalize("June 1904"))
        assertEquals("1904", DateText.normalize("1904"))
        assertEquals("abt 1850", DateText.normalize("about 1850"))
        assertEquals("abt 1850", DateText.normalize("ca. 1850"))
        assertEquals("bef 1900", DateText.normalize("before 1900"))
        assertEquals("aft 3 Mar 1900", DateText.normalize("after 3 March 1900"))
        assertEquals("bet 1850 and 1855", DateText.normalize("between 1850 and 1855"))
    }

    @Test
    fun unrecognisedTextIsKept() {
        assertEquals("sometime in spring", DateText.normalize(" sometime in spring "))
        assertNull(DateText.normalizeOrNull("31 Feb 1900"))
        assertNull(DateText.normalize("   "))
    }

    @Test
    fun detectsPrecision() {
        assertEquals(DatePrecision.EXACT, DateText.precisionOf("14 June 1904"))
        assertEquals(DatePrecision.MONTH_YEAR, DateText.precisionOf("Jun 1904"))
        assertEquals(DatePrecision.YEAR_ONLY, DateText.precisionOf("1904"))
        assertEquals(DatePrecision.UNKNOWN, DateText.precisionOf("abt 1850"))
        assertEquals(DatePrecision.UNKNOWN, DateText.precisionOf(null))
    }

    @Test
    fun keepsEveryExistingTextFormat() {
        mapOf(
            "14 June 1904" to "14 Jun 1904", "June 14, 1904" to "14 Jun 1904", "6/14/1904" to "14 Jun 1904",
            "1904-06-14" to "14 Jun 1904", "June 1904" to "Jun 1904", "abt 1850" to "abt 1850", "bef 1900" to "bef 1900",
            "aft 1900" to "aft 1900", "circa 1850" to "abt 1850", "between 1850 and 1855" to "bet 1850 and 1855",
        ).forEach { (typed, expected) ->
            DateOrder.entries.forEach { order -> assertEquals("$typed ($order)", expected, DateText.normalizeOrNull(typed, order)) }
            assertEquals("$typed (strict)", expected, DateText.normalizeOrNull(typed, strict = true))
        }
    }

    @Test
    fun readsYearAndMonthYearDigits() {
        assertEquals(DateReading("1904", DatePrecision.YEAR_ONLY), DateText.read("1904"))
        listOf("6 1904", "6.1904", "6/1904").forEach {
            assertEquals(it, DateReading("Jun 1904", DatePrecision.MONTH_YEAR), DateText.read(it))
        }
        assertNull(DateText.read("13 1904"))
    }

    @Test
    fun readsDayMonthYearDigits() {
        listOf("14 6 1904", "14.6.1904", "14/6/1904", "14-6-1904").forEach { typed ->
            DateOrder.entries.forEach { order ->
                assertEquals("$typed ($order)", DateReading("14 Jun 1904", DatePrecision.EXACT), DateText.read(typed, order))
            }
        }
        DateOrder.entries.forEach { assertEquals("14 Jun 1904", DateText.normalizeOrNull("6 14 1904", it)) }
    }

    @Test
    fun ambiguousDigitsFollowTheSetting() {
        assertEquals("3 Apr 1904", DateText.normalizeOrNull("3 4 1904", DateOrder.DAY_MONTH_YEAR))
        assertEquals("4 Mar 1904", DateText.normalizeOrNull("3 4 1904", DateOrder.MONTH_DAY_YEAR))
    }

    @Test
    fun validatesDayAgainstMonthAndLeapYears() {
        assertNull(DateText.read("31 2 1904"))
        assertEquals("29 Feb 1904", DateText.normalizeOrNull("29 2 1904"))
        assertNull(DateText.read("29 2 1900"))
        assertEquals("29 Feb 2000", DateText.normalizeOrNull("29 2 2000"))
    }

    @Test
    fun readsYearRanges() {
        listOf("1850-1855", "1850 - 1855").forEach {
            assertEquals(it, DateReading("bet 1850 and 1855", DatePrecision.UNKNOWN), DateText.read(it))
        }
        assertNull(DateText.read("1855-1850"))
    }

    @Test
    fun strictModeIgnoresTheDigitGrammar() {
        assertNull(DateText.normalizeOrNull("6 1904", strict = true))
        assertNull(DateText.normalizeOrNull("123", strict = true))
        assertNull(DateText.normalizeOrNull("1850-1855", strict = true))
    }

    @Test
    fun qualifierChipsReplaceThePrefix() {
        assertEquals("abt 1850", DateText.withQualifier("1850", "abt"))
        assertEquals("bef 1850", DateText.withQualifier("abt 1850", "bef"))
        assertEquals("bef 1850", DateText.withQualifier("circa 1850", "bef"))
        assertEquals("1850", DateText.withQualifier("aft 1850", null))
        assertEquals("abt ", DateText.withQualifier("", "abt"))
        assertEquals("abt", DateText.qualifierOf("abt 1850"))
        assertEquals("abt", DateText.qualifierOf("circa 1850"))
        assertEquals("bef", DateText.qualifierOf("bef "))
        assertNull(DateText.qualifierOf("14 Jun 1904"))
        assertNull(DateText.qualifierOf("bet 1850 and 1855"))
        assertEquals(DateReading("abt 1850", DatePrecision.UNKNOWN), DateText.read("abt 1850"))
    }

    @Test
    fun extractsFirstYearLikeDesktop() {
        assertEquals(1850, DateText.extractYear("abt 1850"))
        assertEquals(1904, DateText.extractYear("14 Jun 1904"))
        assertNull(DateText.extractYear("June"))
    }
}

class NamesTest {
    @Test
    fun splitsNames() {
        assertEquals(SplitName("Mary Ann", "Jones"), Names.split("Mary Ann Jones"))
        assertEquals(SplitName("Mary Ann", "Jones"), Names.split("Jones, Mary Ann"))
        assertEquals(SplitName("Ludwig", "van Beethoven"), Names.split("Ludwig van Beethoven"))
        assertEquals(SplitName("John", "Smith"), Names.split("John Smith Jr."))
        assertEquals(SplitName("Cher", null), Names.split("Cher"))
        assertEquals(SplitName(null, null), Names.split("  "))
    }

    @Test
    fun titleCasesAllCapsOnly() {
        assertEquals("Mary Ann Jones", Names.titleCaseIfAllCaps("MARY ANN JONES"))
        assertEquals("Sean McDonald-O'Brien", Names.titleCaseIfAllCaps("SEAN MCDONALD-O'BRIEN"))
        assertEquals("John Smith III", Names.titleCaseIfAllCaps("JOHN SMITH III"))
        assertEquals("mary deVries", Names.titleCaseIfAllCaps("mary deVries"))
    }
}

class PidsTest {
    @Test
    fun parsesPidForms() {
        assertEquals("KWJ1-ABC", Pids.parse("KWJ1-ABC"))
        assertEquals("KWJ1-ABC", Pids.parse("kwj1 abc"))
        assertEquals("KWJ1-ABC", Pids.parse("kwj1abc"))
        assertEquals("KWJ1-ABC", Pids.parse("ID: KWJ1-ABC"))
        assertEquals("KWJ1-ABC", Pids.parse("https://www.familysearch.org/tree/person/details/KWJ1-ABC"))
        assertNull(Pids.parse("Mary Ann"))
        assertEquals("MARY-ANN", Pids.parse("Mary Ann", lenient = true))
        assertNull(Pids.parse("https://www.familysearch.org/ark:/61903/1:1:QVJ4-ABC"))
    }

    @Test
    fun detectsSites() {
        assertEquals(ExternalSite.ANCESTRY, Pids.siteOf("https://www.ancestry.co.uk/x"))
        assertEquals(ExternalSite.MYHERITAGE, Pids.siteOf("https://www.myheritage.com/x"))
        assertEquals(ExternalSite.OTHER, Pids.siteOf("https://example.org/x"))
    }
}
