package balling.family.descendancytracker.core.rules

import balling.family.descendancytracker.core.model.FamilyGraph
import balling.family.descendancytracker.core.model.Person
import balling.family.descendancytracker.core.model.Sex

/** How a date field is being entered: a known date, an approximate year, or free text (bef, aft, between…). */
enum class DateMode(val label: String) {
    EXACT("Exact"),
    ABOUT("About"),
    OTHER("Other");

    companion object {
        private val ABOUT_YEAR = Regex("""^abt (\d{3,4})$""")

        /**
         * The mode that shows [text] best: "14 Jun 1904", "Jun 1904" and "1904" are [EXACT] (missing day or month
         * left blank), "abt 1904" is [ABOUT], anything else is [OTHER]. Null when [text] is blank.
         */
        fun of(text: String?, order: DateOrder = DateOrder.DAY_MONTH_YEAR): DateMode? {
            if (text.isNullOrBlank()) return null
            val normalized = DateText.normalizeOrNull(text, order) ?: return OTHER
            return when {
                DateParts.parse(normalized) != null -> EXACT
                ABOUT_YEAR.matches(normalized) -> ABOUT
                else -> OTHER
            }
        }

        /** The year of an "abt 1904" date, else null. */
        fun aboutYear(text: String?, order: DateOrder = DateOrder.DAY_MONTH_YEAR): Int? =
            DateText.normalizeOrNull(text, order)?.let { ABOUT_YEAR.matchEntire(it) }?.groupValues?.get(1)?.toInt()
    }
}

/** A date picked on the day / month / year wheels; [day] and [month] may be left blank. */
data class DateParts(val day: Int?, val month: Int?, val year: Int) {
    /** "14 Jun 1904", "Jun 1904" or "1904"; a day without a month is dropped. */
    val text: String
        get() = when {
            month == null -> "$year"
            day == null -> "${DateText.MONTHS[month - 1]} $year"
            else -> "$day ${DateText.MONTHS[month - 1]} $year"
        }

    /** The same date with the day pulled back into range for its month and year (31 Feb → 28 or 29 Feb). */
    fun clamped(): DateParts {
        val d = day ?: return this
        return copy(day = d.coerceIn(1, daysIn(month, year)))
    }

    companion object {
        private val EXACT = Regex("""^(\d{1,2}) ([A-Z][a-z]{2}) (\d{3,4})$""")
        private val MONTH_YEAR = Regex("""^([A-Z][a-z]{2}) (\d{3,4})$""")
        private val YEAR = Regex("""^(\d{3,4})$""")

        /** Splits a normalised plain date ("14 Jun 1904", "Jun 1904", "1904"); null for anything qualified or unread. */
        fun parse(normalized: String?): DateParts? {
            val t = normalized?.trim() ?: return null
            EXACT.matchEntire(t)?.let { m ->
                val month = DateText.monthNumber(m.groupValues[2]) ?: return null
                return DateParts(m.groupValues[1].toInt(), month, m.groupValues[3].toInt())
            }
            MONTH_YEAR.matchEntire(t)?.let { m ->
                val month = DateText.monthNumber(m.groupValues[1]) ?: return null
                return DateParts(null, month, m.groupValues[2].toInt())
            }
            YEAR.matchEntire(t)?.let { return DateParts(null, null, it.groupValues[1].toInt()) }
            return null
        }

        /** Days in [month] of [year]; 31 when the month is not known. */
        fun daysIn(month: Int?, year: Int): Int = when (month) {
            null -> 31
            2 -> if (year % 4 == 0 && (year % 100 != 0 || year % 400 == 0)) 29 else 28
            4, 6, 9, 11 -> 30
            else -> 31
        }
    }
}

/**
 * Starting years for the date wheels, worked out from relatives so the user spins a few notches instead of centuries.
 * A birth is placed [SIBLING_GAP] years after the youngest sibling; with no dated sibling, one generation
 * ([GENERATION] years) after the mother's birth, else the father's; with no dated parent, a generation before the
 * oldest child.
 */
object DateSuggestions {
    const val GENERATION = 20
    const val LIFESPAN = 70
    const val SIBLING_GAP = 2

    fun birthYear(siblingBirthYears: List<Int>, childBirthYears: List<Int>, motherBirthYear: Int?, fatherBirthYear: Int?): Int? =
        siblingBirthYears.maxOrNull()?.plus(SIBLING_GAP)
            ?: motherBirthYear?.plus(GENERATION)
            ?: fatherBirthYear?.plus(GENERATION)
            ?: childBirthYears.minOrNull()?.minus(GENERATION)

    /** [birthYear] from the siblings, parents and children recorded for [personId] in [graph]. */
    fun birthYear(graph: FamilyGraph, personId: Long): Int? {
        val parents = graph.parentsOf(personId)
        return birthYear(graph.childrenOf(personId), parents, siblingsThrough(graph, parents, exclude = personId))
    }

    /** Everyone with a parent among [parents], except [exclude]: full and half siblings alike. */
    fun siblingsThrough(graph: FamilyGraph, parents: List<Person>, exclude: Long? = null): List<Person> =
        parents.flatMap { graph.childrenOf(it.id) }.filter { it.id != exclude }.distinctBy { it.id }

    /** [birthYear] from people: parents of unknown sex count after the father. */
    fun birthYear(children: List<Person>, parents: List<Person>, siblings: List<Person> = emptyList()): Int? {
        fun year(p: Person) = DateText.extractYear(p.birthDateText)
        val mother = parents.filter { it.sex == Sex.FEMALE }.firstNotNullOfOrNull(::year)
        val father = parents.filter { it.sex == Sex.MALE }.firstNotNullOfOrNull(::year)
            ?: parents.filter { it.sex == Sex.UNKNOWN }.firstNotNullOfOrNull(::year)
        return birthYear(siblings.mapNotNull(::year), children.mapNotNull(::year), mother, father)
    }

    /** A death a lifetime after the birth year. */
    fun deathYear(birthYear: Int?): Int? = birthYear?.plus(LIFESPAN)

    /** A marriage a generation after the birth year. */
    fun marriageYear(birthYear: Int?): Int? = birthYear?.plus(GENERATION)
}
