package balling.family.descendancytracker.core.rules

import balling.family.descendancytracker.core.model.FamilyGraph
import balling.family.descendancytracker.core.model.StatusChoice

/** One marriage's sealing, as the person's sixth ordinance shows it. Each spouse link keeps its own status. */
data class SpouseSealing(val linkId: Long, val spouseId: Long, val spouseName: String, val marriageDate: String?, val statusDate: String?, val choice: StatusChoice)

/**
 * A person can be sealed to more than one spouse, so "sealed to spouse" is a status per marriage. The summary says
 * how many there are, how many are complete or open, and the one status they share when they all agree.
 */
data class SealingSummary(val count: Int, val complete: Int, val open: Int, val shared: StatusChoice?) {
    val none: Boolean get() = count == 0
}

object SpouseSealings {
    fun of(graph: FamilyGraph, personId: Long): List<SpouseSealing> = graph.spouseLinksOf(personId).mapNotNull { link ->
        val spouse = graph.person(link.otherId(personId)) ?: return@mapNotNull null
        SpouseSealing(link.id, spouse.id, spouse.displayName, link.marriageDateText, link.sealingStatusDate, link.sealing.choice)
    }

    fun summary(choices: List<StatusChoice>): SealingSummary = SealingSummary(
        count = choices.size,
        complete = choices.count { it == StatusChoice.COMPLETE },
        open = choices.count { it == StatusChoice.OPEN },
        shared = choices.distinct().singleOrNull(),
    )
}
