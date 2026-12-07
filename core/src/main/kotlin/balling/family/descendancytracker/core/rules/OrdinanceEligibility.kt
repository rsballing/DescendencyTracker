package balling.family.descendancytracker.core.rules

import balling.family.descendancytracker.core.model.FamilyGraph
import balling.family.descendancytracker.core.model.OrdinanceKind
import balling.family.descendancytracker.core.model.OrdinanceStatus
import balling.family.descendancytracker.core.model.Person
import java.time.LocalDate

data class EligibilityRow(
    val kind: OrdinanceKind,
    /** Spouse sealing rows only. */
    val spouseLinkId: Long? = null,
    val relatedPersonName: String = "",
    val recordedStatus: OrdinanceStatus,
    val suggestedStatus: OrdinanceStatus,
    val reason: String,
) {
    val isPersonOrdinance: Boolean get() = kind != OrdinanceKind.SEALED_TO_SPOUSE
}

/**
 * Port of the desktop `OrdinanceEligibilityService`: suggests a status for each ordinance from the
 * 110-year rule, using the recorded death year (or the later death year of two spouses).
 */
class OrdinanceEligibility(private val currentYear: () -> Int = { LocalDate.now().year }) {

    fun buildDashboard(person: Person, graph: FamilyGraph): List<EligibilityRow> {
        val status = graph.ordinances(person.id)
        val rows = ArrayList<EligibilityRow>()
        for (kind in listOf(OrdinanceKind.BAPTISM, OrdinanceKind.CONFIRMATION, OrdinanceKind.INITIATORY, OrdinanceKind.ENDOWMENT)) {
            rows += personRow(kind, status[kind].status, person)
        }
        rows += sealedToParentsRow(status.sealedToParents.status, person, graph.parentLinksOf(person.id).isNotEmpty())
        for (link in graph.spouseLinksOf(person.id)) {
            rows += spouseSealingRow(person, link.id, link.sealing.status, graph.person(link.otherId(person.id)))
        }
        return rows
    }

    private fun personRow(kind: OrdinanceKind, recorded: OrdinanceStatus, person: Person): EligibilityRow {
        val suggestion = suggestionFromPerson(person)
        val complete = recorded == OrdinanceStatus.COMPLETE
        return EligibilityRow(
            kind = kind,
            recordedStatus = recorded,
            suggestedStatus = if (complete) OrdinanceStatus.COMPLETE else suggestion.status,
            reason = if (complete) "Already marked complete." else suggestion.reason,
        )
    }

    private fun sealedToParentsRow(recorded: OrdinanceStatus, person: Person, hasParents: Boolean): EligibilityRow {
        val kind = OrdinanceKind.SEALED_TO_PARENTS
        return when {
            recorded == OrdinanceStatus.COMPLETE ->
                EligibilityRow(kind, recordedStatus = recorded, suggestedStatus = OrdinanceStatus.COMPLETE, reason = "Already marked complete.")
            person.isLiving ->
                EligibilityRow(kind, recordedStatus = recorded, suggestedStatus = OrdinanceStatus.NOT_APPLICABLE, reason = "Selected person is marked living.")
            !hasParents ->
                EligibilityRow(kind, recordedStatus = recorded, suggestedStatus = OrdinanceStatus.UNKNOWN, reason = "No parent relationship is recorded.")
            else -> {
                val suggestion = suggestionFromPerson(person)
                EligibilityRow(kind, recordedStatus = recorded, suggestedStatus = suggestion.status, reason = suggestion.reason)
            }
        }
    }

    private fun spouseSealingRow(person: Person, linkId: Long, recorded: OrdinanceStatus, spouse: Person?): EligibilityRow {
        val kind = OrdinanceKind.SEALED_TO_SPOUSE
        val name = spouse?.displayName.orEmpty()
        if (recorded == OrdinanceStatus.COMPLETE) {
            return EligibilityRow(kind, linkId, name, recorded, OrdinanceStatus.COMPLETE, "Already marked complete.")
        }
        if (spouse == null) {
            return EligibilityRow(kind, linkId, name, recorded, OrdinanceStatus.UNKNOWN, "Related spouse record could not be resolved.")
        }
        if (person.isLiving || spouse.isLiving) {
            return EligibilityRow(kind, linkId, name, recorded, OrdinanceStatus.NOT_APPLICABLE, "At least one spouse is marked living.")
        }
        val personDeath = DateText.extractYear(person.deathDateText)
        val spouseDeath = DateText.extractYear(spouse.deathDateText)
        if (personDeath == null || spouseDeath == null) {
            return EligibilityRow(kind, linkId, name, recorded, OrdinanceStatus.UNKNOWN, "A death year is missing for one or both spouses.")
        }
        val suggestion = suggestionFromDeathYear(maxOf(personDeath, spouseDeath))
        return EligibilityRow(
            kind, linkId, name, recorded, suggestion.status,
            suggestion.reason + " Conservatively based on the later recorded death year.",
        )
    }

    private fun suggestionFromPerson(person: Person): Suggestion {
        if (person.isLiving) return Suggestion(OrdinanceStatus.NOT_APPLICABLE, "Selected person is marked living.")
        val deathYear = DateText.extractYear(person.deathDateText)
            ?: return Suggestion(OrdinanceStatus.UNKNOWN, "No death year could be parsed from the death date text.")
        return suggestionFromDeathYear(deathYear)
    }

    fun suggestionFromDeathYear(deathYear: Int): Suggestion {
        val now = currentYear()
        if (deathYear > now) return Suggestion(OrdinanceStatus.UNKNOWN, "The recorded death year is in the future.")
        val yearsUntil110 = 110 - (now - deathYear)
        return when {
            yearsUntil110 <= 0 -> Suggestion(OrdinanceStatus.OPEN, "Recorded death year $deathYear is at least 110 years ago.")
            yearsUntil110 <= 1 -> Suggestion(OrdinanceStatus.SOON_1Y, "Recorded death year $deathYear reaches 110 years within 1 year.")
            yearsUntil110 <= 2 -> Suggestion(OrdinanceStatus.SOON_2Y, "Recorded death year $deathYear reaches 110 years within 2 years.")
            yearsUntil110 <= 5 -> Suggestion(OrdinanceStatus.SOON_5Y, "Recorded death year $deathYear reaches 110 years within 5 years.")
            yearsUntil110 <= 10 -> Suggestion(OrdinanceStatus.SOON_10Y, "Recorded death year $deathYear reaches 110 years within 10 years.")
            else -> Suggestion(OrdinanceStatus.BLOCKED_110, "Recorded death year $deathYear is more than 10 years away from the 110-year mark.")
        }
    }

    data class Suggestion(val status: OrdinanceStatus, val reason: String)
}
