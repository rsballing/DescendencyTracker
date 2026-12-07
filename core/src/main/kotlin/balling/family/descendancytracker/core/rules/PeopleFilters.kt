package balling.family.descendancytracker.core.rules

import balling.family.descendancytracker.core.model.FamilyGraph
import balling.family.descendancytracker.core.model.OrdinanceKind
import balling.family.descendancytracker.core.model.OrdinanceStatus
import balling.family.descendancytracker.core.model.DatePrecision
import balling.family.descendancytracker.core.model.Person
import balling.family.descendancytracker.core.model.ReviewedStatus
import java.time.LocalDate

/** The People list filters. Any number can be on at once; a person must pass every one; none on shows everyone. */
enum class PeopleFilter(val label: String) {
    BORN_110("Born 110+ years ago"),
    ORDINANCES_TO_DO("Ordinances still to do"),
    IN_PROGRESS("Review in progress"),
    NO_PARENTS("No parents entered"),
    NO_CHILDREN("No children entered"),
    BLOOD("Blood relatives"),
}

object PeopleFilters {

    fun apply(
        graph: FamilyGraph,
        filter: PeopleFilter,
        query: String,
        currentYear: Int = LocalDate.now().year,
    ): List<Person> = apply(graph, setOf(filter), query, currentYear)

    /** People matching [query] who pass every filter in [filters]. */
    fun apply(
        graph: FamilyGraph,
        filters: Set<PeopleFilter>,
        query: String,
        currentYear: Int = LocalDate.now().year,
    ): List<Person> {
        val blood = if (PeopleFilter.BLOOD in filters) bloodRelatives(graph) else emptySet()
        return graph.people.filter { person ->
            matches(person, query) && filters.all { passes(graph, person, it, currentYear, blood) }
        }
    }

    /**
     * The root person and everyone who shares an ancestor with them: their ancestors, their descendants, and the
     * descendants of any ancestor (siblings, aunts, cousins and so on). Spouses are left out unless related by blood
     * themselves. Empty when there is no root person.
     */
    fun bloodRelatives(graph: FamilyGraph): Set<Long> {
        val root = graph.root ?: return emptySet()
        val result = HashSet<Long>()
        val stack = ArrayDeque(graph.ancestorsWithGeneration(root.id).keys + root.id)
        while (stack.isNotEmpty()) {
            val id = stack.removeLast()
            if (!result.add(id)) continue
            graph.childLinksOf(id).forEach { stack.addLast(it.childId) }
        }
        return result
    }

    private fun passes(graph: FamilyGraph, person: Person, filter: PeopleFilter, currentYear: Int, blood: Set<Long>): Boolean = when (filter) {
        PeopleFilter.BORN_110 -> born110(person, currentYear)
        PeopleFilter.ORDINANCES_TO_DO -> hasIncompleteOrdinance(graph, person)
        PeopleFilter.IN_PROGRESS -> person.reviewedStatus == ReviewedStatus.IN_PROGRESS
        PeopleFilter.NO_PARENTS -> graph.parentLinksOf(person.id).isEmpty()
        PeopleFilter.NO_CHILDREN -> graph.childLinksOf(person.id).isEmpty()
        PeopleFilter.BLOOD -> person.id in blood
    }

    fun born110(person: Person, currentYear: Int): Boolean {
        val birthYear = DateText.extractYear(person.birthDateText) ?: return false
        return currentYear - birthYear >= 110
    }

    /**
     * Whether any ordinance this person needs is still open: anything not Complete or Not applicable. A person who
     * died before turning eight needs only to be sealed to parents; everything else is not applicable to them. The
     * living are left out, as their ordinances are not done by proxy.
     */
    fun hasIncompleteOrdinance(graph: FamilyGraph, person: Person): Boolean {
        if (person.isLiving) return false
        val ordinances = graph.ordinances(person.id)
        val needed = if (diedBeforeEight(person)) listOf(ordinances[OrdinanceKind.SEALED_TO_PARENTS].status)
        else OrdinanceKind.personal.map { ordinances[it].status } + graph.spouseLinksOf(person.id).map { it.sealing.status }
        return needed.any { it != OrdinanceStatus.COMPLETE && it != OrdinanceStatus.NOT_APPLICABLE }
    }

    /**
     * True only when the dates show death before the eighth birthday: with full dates, by the day; with years alone,
     * when the years are less than eight apart. An unclear case (years exactly eight apart, or a date missing) counts
     * as eight or older, so no ordinance is passed over.
     */
    fun diedBeforeEight(person: Person): Boolean {
        val birth = exact(person.birthDateText)
        val death = exact(person.deathDateText)
        if (birth != null && death != null) return death.isBefore(birth.plusYears(8))
        val birthYear = DateText.extractYear(person.birthDateText) ?: return false
        val deathYear = DateText.extractYear(person.deathDateText) ?: return false
        return deathYear - birthYear < 8
    }

    private val EXACT = java.time.format.DateTimeFormatter.ofPattern("d MMM yyyy", java.util.Locale.ENGLISH)

    private fun exact(text: String?): LocalDate? {
        val reading = DateText.read(text) ?: return null
        if (reading.precision != DatePrecision.EXACT) return null
        return runCatching { LocalDate.parse(reading.text, EXACT) }.getOrNull()
    }

    /** Case-insensitive match on name, PID, dates, places and notes; every word must match somewhere. */
    fun matches(person: Person, query: String): Boolean {
        val words = query.trim().lowercase().split(Regex("""\s+""")).filter { it.isNotEmpty() }
        if (words.isEmpty()) return true
        val haystack = listOfNotNull(
            person.displayName, person.givenNames, person.surname, person.fsPid, person.fsPid?.replace("-", ""),
            person.birthDateText, person.deathDateText, person.birthPlace, person.deathPlace, person.notes,
        ).joinToString(" ").lowercase()
        return words.all { it in haystack }
    }
}
