package balling.family.descendancytracker.core.rules

import balling.family.descendancytracker.core.model.FamilyGraph
import balling.family.descendancytracker.core.model.OrdinanceKind
import balling.family.descendancytracker.core.model.OrdinanceStatus

data class WorkQueueRow(
    val personId: Long,
    val displayName: String,
    val fsPid: String?,
    val bucket: OrdinanceStatus,
    /** The ordinance that put the person in the queue, so a swipe can set its status. */
    val kind: OrdinanceKind,
    val spouseLinkId: Long?,
    val triggerLabel: String,
    val reason: String,
    val parentCount: Int,
    val childCount: Int,
    val spouseCount: Int,
)

/** Port of the desktop `WorkQueueService`: each person's most urgent ordinance, most urgent people first. */
class WorkQueue(private val eligibility: OrdinanceEligibility = OrdinanceEligibility()) {

    fun build(graph: FamilyGraph): List<WorkQueueRow> {
        val rows = ArrayList<WorkQueueRow>()
        for (person in graph.people) {
            val best = eligibility.buildDashboard(person, graph)
                .filter { isQueueBucket(it.suggestedStatus) }
                .minWithOrNull(compareBy<EligibilityRow> { bucketPriority(it.suggestedStatus) }
                    .thenBy { it.kind.label }
                    .thenBy { it.relatedPersonName })
                ?: continue
            rows += WorkQueueRow(
                personId = person.id,
                displayName = person.displayName,
                fsPid = person.fsPid,
                bucket = best.suggestedStatus,
                kind = best.kind,
                spouseLinkId = best.spouseLinkId,
                triggerLabel = if (best.relatedPersonName.isBlank()) best.kind.label else "${best.kind.label} — ${best.relatedPersonName}",
                reason = best.reason,
                parentCount = graph.parentLinksOf(person.id).size,
                childCount = graph.childLinksOf(person.id).size,
                spouseCount = graph.spouseLinksOf(person.id).size,
            )
        }
        return rows.sortedWith(compareBy<WorkQueueRow> { bucketPriority(it.bucket) }
            .thenBy(String.CASE_INSENSITIVE_ORDER) { it.displayName })
    }

    companion object {
        /** Buckets the desktop "Open/Soon only" filter keeps. */
        fun isActionable(status: OrdinanceStatus): Boolean = status in setOf(
            OrdinanceStatus.OPEN, OrdinanceStatus.SOON_1Y, OrdinanceStatus.SOON_2Y, OrdinanceStatus.SOON_5Y, OrdinanceStatus.SOON_10Y,
        )

        fun isQueueBucket(status: OrdinanceStatus): Boolean = isActionable(status) ||
            status == OrdinanceStatus.UNKNOWN || status == OrdinanceStatus.BLOCKED_110

        fun bucketPriority(status: OrdinanceStatus?): Int = when (status) {
            OrdinanceStatus.OPEN -> 0
            OrdinanceStatus.SOON_1Y -> 1
            OrdinanceStatus.SOON_2Y -> 2
            OrdinanceStatus.SOON_5Y -> 3
            OrdinanceStatus.SOON_10Y -> 4
            OrdinanceStatus.UNKNOWN -> 5
            OrdinanceStatus.BLOCKED_110 -> 6
            OrdinanceStatus.NOT_APPLICABLE -> 7
            OrdinanceStatus.COMPLETE -> 8
            null -> 999
        }

        /** Buckets in desktop filter order. */
        val BUCKETS = listOf(
            OrdinanceStatus.OPEN, OrdinanceStatus.SOON_1Y, OrdinanceStatus.SOON_2Y, OrdinanceStatus.SOON_5Y,
            OrdinanceStatus.SOON_10Y, OrdinanceStatus.UNKNOWN, OrdinanceStatus.BLOCKED_110,
        )
    }
}
