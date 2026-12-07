package balling.family.descendancytracker.core.rules

import balling.family.descendancytracker.core.model.ChildrenListed
import balling.family.descendancytracker.core.model.FamilyGraph
import balling.family.descendancytracker.core.model.OrdinanceKind
import balling.family.descendancytracker.core.model.OrdinanceStatus
import balling.family.descendancytracker.core.model.Person
import balling.family.descendancytracker.core.model.ReviewedStatus
import java.time.LocalDate

/** One thing still to do for a person, and what it adds to their score. */
enum class WorkFactor(val label: String, val points: Int, val explanation: String) {
    NO_PARENTS("No parents linked", 5, "No parent linked"),
    ONE_PARENT("One parent linked", 3, "Only one parent linked"),
    CHILDREN("Children may be missing", 3, "Marked More children to find, or no children linked and not marked All listed or No children"),
    SPOUSE("Spouse may be missing", 2, "No spouse linked, and not confirmed to have had none"),
    NO_BIRTH("No birth date", 2, "No birth date"),
    NO_DEATH("No death date", 2, "Deceased, with no death date"),
    NOT_STARTED("Review not started", 4, "Review not started"),
    IN_PROGRESS("Review in progress", 2, "Review in progress (Done adds nothing)"),
    REVIEW_DUE("Yearly review due", 3, "Living and marked done more than a year ago: time to check for new marriages, children or a death"),
    ORDINANCES("Ordinances to do", 2, "Each ordinance still to do, for the deceased; a child who died before 8 needs only the sealing to parents"),
    NO_PID("No FamilySearch PID", 1, "No FamilySearch PID"),
}

/**
 * [factors] with how many times each counts (ordinances count once for each one to do). [closeness] is from 1 for the
 * root person down towards 0 for distant relatives; [weighted] is the total scaled by it, which the ranking uses.
 */
data class WorkScore(val total: Int, val factors: List<Pair<WorkFactor, Int>>, val closeness: Double = 1.0) {
    val weighted: Double get() = total * closeness

    /** The weighted score as shown: whole numbers from 10 up, one decimal below, "<0.1" for tiny ones, "–" if not connected. */
    val shown: String get() = when {
        total == 0 -> "0"
        closeness == 0.0 -> "–"
        weighted >= 10 -> Math.round(weighted).toString()
        weighted >= 0.05 -> String.format(java.util.Locale.ROOT, "%.1f", weighted)
        else -> "<0.1"
    }

    /** The biggest reasons first, as words. */
    fun summary(limit: Int = 3): String = factors.sortedByDescending { (f, n) -> f.points * n }.take(limit)
        .joinToString(" · ") { (f, n) -> if (f == WorkFactor.ORDINANCES) "$n ordinance${if (n == 1) "" else "s"} to do" else f.label }
}

/**
 * Scores how much is left to do for a person, so those with the most can be ranked first. Family and date factors are
 * left out for someone marked "No more findable", and spouse and children for a child who died before 8.
 */
object WorkScores {
    fun of(graph: FamilyGraph, person: Person, today: LocalDate = LocalDate.now()): WorkScore {
        val factors = ArrayList<Pair<WorkFactor, Int>>()
        fun add(f: WorkFactor, n: Int = 1) { if (n > 0) factors += f to n }
        val young = PeopleFilters.diedBeforeEight(person)
        if (!person.noMoreFindable) {
            when (graph.parentLinksOf(person.id).size) {
                0 -> add(WorkFactor.NO_PARENTS)
                1 -> add(WorkFactor.ONE_PARENT)
            }
            val childrenOpen = when (person.childrenListed) {
                ChildrenListed.MORE -> true
                ChildrenListed.ALL -> false
                ChildrenListed.UNKNOWN -> graph.childLinksOf(person.id).isEmpty() && !person.confirmedNoChildren
            }
            if (!young && childrenOpen) add(WorkFactor.CHILDREN)
            if (!young && graph.spouseLinksOf(person.id).isEmpty() && !person.confirmedNoSpouse) add(WorkFactor.SPOUSE)
            if (person.birthDateText.isNullOrBlank()) add(WorkFactor.NO_BIRTH)
            if (!person.isLiving && person.deathDateText.isNullOrBlank()) add(WorkFactor.NO_DEATH)
        }
        when (person.reviewedStatus) {
            ReviewedStatus.NOT_REVIEWED -> add(WorkFactor.NOT_STARTED)
            ReviewedStatus.IN_PROGRESS -> add(WorkFactor.IN_PROGRESS)
            ReviewedStatus.REVIEWED -> if (ReviewDue.isDue(person, today)) add(WorkFactor.REVIEW_DUE)
        }
        if (!person.isLiving) add(WorkFactor.ORDINANCES, ordinancesToDo(graph, person, young))
        if (person.fsPid.isNullOrBlank()) add(WorkFactor.NO_PID)
        return WorkScore(factors.sumOf { (f, n) -> f.points * n }, factors)
    }

    /** How much each step away from the root person keeps of a score. */
    const val CLOSENESS_PER_STEP = 0.9

    /**
     * Everyone in [people] with work to do, most first. With [byCloseness] each score is scaled by closeness to the
     * root person; ties by the unscaled score, then by name. People with nothing to do are left out.
     */
    fun rank(
        graph: FamilyGraph,
        people: List<Person>,
        byCloseness: Boolean = true,
        today: LocalDate = LocalDate.now(),
    ): List<Pair<Person, WorkScore>> {
        val steps = if (byCloseness) stepsFromRoot(graph) else null
        return people.map { p ->
            val score = of(graph, p, today)
            p to if (steps == null) score else score.copy(closeness = closeness(steps[p.id]))
        }
            .filter { it.second.total > 0 }
            .sortedWith(
                compareByDescending<Pair<Person, WorkScore>> { it.second.weighted }
                    .thenByDescending { it.second.total }.thenBy { it.first.sortKey },
            )
    }

    /** 1 for the root, [CLOSENESS_PER_STEP] per step away, 0 when not connected at all. */
    fun closeness(steps: Int?): Double = if (steps == null) 0.0 else Math.pow(CLOSENESS_PER_STEP, steps.toDouble())

    /**
     * The fewest parent, child or spouse links between the root person and each connected person: a child or spouse is
     * 1, a sibling or grandparent 2, a first cousin 4, the spouse of a 25th cousin 21 times removed 74. Null when there is
     * no root person, in which case closeness is not used.
     */
    fun stepsFromRoot(graph: FamilyGraph): Map<Long, Int>? {
        val root = graph.root ?: return null
        val steps = hashMapOf(root.id to 0)
        val queue = ArrayDeque(listOf(root.id))
        while (queue.isNotEmpty()) {
            val id = queue.removeFirst()
            val next = steps.getValue(id) + 1
            val near = graph.parentLinksOf(id).map { it.parentId } + graph.childLinksOf(id).map { it.childId } +
                graph.spouseLinksOf(id).mapNotNull { it.otherId(id) }
            for (other in near) if (other !in steps) { steps[other] = next; queue.addLast(other) }
        }
        return steps
    }

    private fun ordinancesToDo(graph: FamilyGraph, person: Person, young: Boolean): Int {
        val o = graph.ordinances(person.id)
        val statuses = if (young) listOf(o[OrdinanceKind.SEALED_TO_PARENTS].status)
        else OrdinanceKind.personal.map { o[it].status } + graph.spouseLinksOf(person.id).map { it.sealing.status }
        return statuses.count { it != OrdinanceStatus.COMPLETE && it != OrdinanceStatus.NOT_APPLICABLE }
    }
}
