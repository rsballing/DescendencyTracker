package balling.family.descendancytracker.core.rules

import balling.family.descendancytracker.core.model.FamilyGraph
import balling.family.descendancytracker.core.model.OrdinanceKind
import balling.family.descendancytracker.core.model.OrdinanceStatus
import balling.family.descendancytracker.core.model.Person
import balling.family.descendancytracker.core.model.ReviewedStatus

/** Badge priority from the desktop specification, most urgent first. */
enum class LineBadge(val label: String) {
    OPEN_NOW("Open now"),
    OPENING_SOON("Opening soon"),
    WAITING_110("Waiting on 110"),
    UNRESOLVED("Unresolved"),
    COMPLETE_FOR_NOW("Complete for now"),
    NOT_REVIEWED("Not reviewed"),
}

data class LineSummary(
    val ancestor: Person,
    val generation: Int,
    val descendantCount: Int,
    val open: Int,
    val soon: Int,
    val blocked: Int,
    val unresolved: Int,
    val complete: Int,
    val reserved: Int,
    /** Earliest year a "soon" item reaches the 110-year mark, if any. */
    val nextOpeningYear: Int?,
    val badge: LineBadge,
)

/** One work item in the line workbench: a recorded status that can be changed with a chip. */
data class WorkItem(
    val personId: Long,
    val kind: OrdinanceKind,
    val spouseLinkId: Long?,
    val label: String,
    val recordedStatus: OrdinanceStatus,
    val reserved: Boolean,
    val suggested: OrdinanceStatus,
)

data class WorkbenchEntry(val person: Person, val depth: Int, val items: List<WorkItem>)

/**
 * Ancestor lines: each end-of-line ancestor of the root (an ancestor with no recorded parents),
 * summarised over everyone descended from them.
 */
class AncestorLines(private val eligibility: OrdinanceEligibility = OrdinanceEligibility()) {

    fun lines(graph: FamilyGraph): List<LineSummary> {
        val root = graph.root ?: return emptyList()
        val ancestors = graph.ancestorsWithGeneration(root.id)
        return ancestors
            .filter { (id, _) -> graph.parentLinksOf(id).isEmpty() }
            .mapNotNull { (id, generation) -> graph.person(id)?.let { summarize(graph, it, generation) } }
            .sortedWith(compareBy<LineSummary> { it.badge.ordinal }.thenBy { it.generation }.thenBy { it.ancestor.sortKey })
    }

    fun summarize(graph: FamilyGraph, ancestor: Person, generation: Int = 0): LineSummary {
        val people = listOf(ancestor) + graph.descendantsInOrder(ancestor.id).map { it.first }
        var open = 0; var soon = 0; var blocked = 0; var unresolved = 0; var complete = 0; var reserved = 0
        var nextYear: Int? = null
        val nowYear = java.time.LocalDate.now().year
        val countedSealings = HashSet<Long>()
        for (person in people) {
            for (item in itemsFor(graph, person)) {
                if (item.spouseLinkId != null && !countedSealings.add(item.spouseLinkId)) continue
                if (item.reserved) reserved++
                when (item.suggested) {
                    OrdinanceStatus.OPEN -> open++
                    OrdinanceStatus.SOON_1Y, OrdinanceStatus.SOON_2Y, OrdinanceStatus.SOON_5Y, OrdinanceStatus.SOON_10Y -> {
                        soon++
                        val opensIn = when (item.suggested) {
                            OrdinanceStatus.SOON_1Y -> 1; OrdinanceStatus.SOON_2Y -> 2; OrdinanceStatus.SOON_5Y -> 5; else -> 10
                        }
                        val deathYear = DateText.extractYear(person.deathDateText)
                        val year = deathYear?.plus(110) ?: (nowYear + opensIn)
                        nextYear = minOf(nextYear ?: year, year)
                    }
                    OrdinanceStatus.BLOCKED_110 -> blocked++
                    OrdinanceStatus.UNKNOWN -> unresolved++
                    OrdinanceStatus.COMPLETE -> complete++
                    OrdinanceStatus.NOT_APPLICABLE -> Unit
                }
            }
        }
        val badge = when {
            open > 0 -> LineBadge.OPEN_NOW
            soon > 0 -> LineBadge.OPENING_SOON
            blocked > 0 -> LineBadge.WAITING_110
            unresolved > 0 -> LineBadge.UNRESOLVED
            complete > 0 || ancestor.reviewedStatus == ReviewedStatus.REVIEWED -> LineBadge.COMPLETE_FOR_NOW
            else -> LineBadge.NOT_REVIEWED
        }
        return LineSummary(ancestor, generation, people.size - 1, open, soon, blocked, unresolved, complete, reserved, nextYear, badge)
    }

    fun workbench(graph: FamilyGraph, ancestorId: Long): List<WorkbenchEntry> {
        val ancestor = graph.person(ancestorId) ?: return emptyList()
        return (listOf(ancestor to 0) + graph.descendantsInOrder(ancestorId))
            .map { (person, depth) -> WorkbenchEntry(person, depth, itemsFor(graph, person)) }
    }

    fun itemsFor(graph: FamilyGraph, person: Person): List<WorkItem> {
        val ordinances = graph.ordinances(person.id)
        val spouseLinks = graph.spouseLinksOf(person.id).associateBy { it.id }
        return eligibility.buildDashboard(person, graph).map { row ->
            val entry = if (row.isPersonOrdinance) ordinances[row.kind] else spouseLinks.getValue(row.spouseLinkId!!).sealing
            WorkItem(
                personId = person.id,
                kind = row.kind,
                spouseLinkId = row.spouseLinkId,
                label = if (row.relatedPersonName.isBlank()) row.kind.label else "${row.kind.label} — ${row.relatedPersonName}",
                recordedStatus = entry.status,
                reserved = entry.reserved,
                suggested = row.suggestedStatus,
            )
        }
    }
}
