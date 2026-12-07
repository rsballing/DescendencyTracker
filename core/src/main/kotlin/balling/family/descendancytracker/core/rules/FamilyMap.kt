package balling.family.descendancytracker.core.rules

import balling.family.descendancytracker.core.model.ChildrenListed
import balling.family.descendancytracker.core.model.FamilyGraph
import balling.family.descendancytracker.core.model.Person
import balling.family.descendancytracker.core.model.ReviewedStatus
import balling.family.descendancytracker.core.model.SpouseLink

/** A research gap the Family Map can point out, in the words it uses. */
enum class MapGap(val label: String) {
    NO_PARENT("No parent linked"),
    ONE_PARENT("Only one parent linked"),
    BIRTH_MISSING("Birth date missing"),
    CHILDREN_NOT_REVIEWED("Children may be missing"),
    NOT_DONE("Not marked done"),
    REVIEW_DUE("Yearly review due"),
}

/** What is known about a person's children when none are linked, or that some are. */
enum class ChildrenState(val label: String) {
    RECORDED("Children recorded"),
    CONFIRMED_NONE("Confirmed no children"),
    MORE("More children to find"),
    ALL_LISTED("All children listed"),
    REVIEWED_NONE("No children recorded · reviewed"),
    NOT_REVIEWED("Children may be missing"),
}

/**
 * One family of the focused person: the [partner] (a spouse, or a co-parent never recorded as a spouse, or null when
 * the children have no other parent linked) and the children the two share.
 */
data class MapFamily(val partner: Person?, val spouseLink: SpouseLink?, val children: List<Person>) {
    /** Stable across rebuilds, for remembering which families are expanded. */
    val key: String get() = partner?.let { "p${it.id}" } ?: "none"
}

/** The rules behind the Family Map, kept apart from the screen so they can be tested. */
object FamilyMap {

    /**
     * The person's families, so children show under the parents they were recorded with: each spouse in marriage
     * order (with any children they share, or none), then co-parents who are not spouses, then children with no other
     * parent linked.
     */
    fun families(graph: FamilyGraph, personId: Long): List<MapFamily> {
        val children = graph.childrenOf(personId)
        fun otherParent(child: Person): Person? = graph.parentsOf(child.id).firstOrNull { it.id != personId }
        val byPartner = children.groupBy { otherParent(it)?.id }
        val spouseLinks = graph.spouseLinksOf(personId).sortedWith(
            compareBy<SpouseLink> { DateText.extractYear(it.marriageDateText) ?: Int.MAX_VALUE }.thenBy { it.id }
        )
        val result = ArrayList<MapFamily>()
        val shown = HashSet<Long?>()
        for (link in spouseLinks) {
            val partner = graph.person(link.otherId(personId)) ?: continue
            result += MapFamily(partner, link, byPartner[partner.id].orEmpty())
            shown += partner.id
        }
        byPartner.keys.filterNotNull().filter { it !in shown }.forEach { id ->
            result += MapFamily(graph.person(id), null, byPartner[id].orEmpty())
        }
        byPartner[null]?.let { result += MapFamily(null, null, it) }
        return result
    }

    /** Brothers and sisters: anyone sharing a parent, those sharing both parents first. */
    fun siblings(graph: FamilyGraph, personId: Long): List<Person> {
        val parents = graph.parentsOf(personId).map { it.id }.toSet()
        if (parents.isEmpty()) return emptyList()
        return parents.flatMap { graph.childrenOf(it) }.distinctBy { it.id }.filter { it.id != personId }
            .sortedByDescending { s -> graph.parentsOf(s.id).count { it.id in parents } }
    }

    fun childrenState(graph: FamilyGraph, person: Person): ChildrenState = when {
        person.confirmedNoChildren && graph.childrenOf(person.id).isEmpty() -> ChildrenState.CONFIRMED_NONE
        person.childrenListed == ChildrenListed.MORE -> ChildrenState.MORE
        person.childrenListed == ChildrenListed.ALL -> ChildrenState.ALL_LISTED
        graph.childrenOf(person.id).isNotEmpty() -> ChildrenState.RECORDED
        person.reviewedStatus == ReviewedStatus.REVIEWED -> ChildrenState.REVIEWED_NONE
        else -> ChildrenState.NOT_REVIEWED
    }

    fun gaps(graph: FamilyGraph, person: Person): List<MapGap> = listOfNotNull(
        MapGap.NO_PARENT.takeIf { graph.parentsOf(person.id).isEmpty() },
        MapGap.ONE_PARENT.takeIf { graph.parentsOf(person.id).size == 1 },
        MapGap.BIRTH_MISSING.takeIf { person.birthDateText.isNullOrBlank() },
        MapGap.CHILDREN_NOT_REVIEWED.takeIf { childrenState(graph, person).let { it == ChildrenState.NOT_REVIEWED || it == ChildrenState.MORE } },
        MapGap.NOT_DONE.takeIf { person.reviewedStatus != ReviewedStatus.REVIEWED },
        MapGap.REVIEW_DUE.takeIf { ReviewDue.isDue(person) },
    )

    /**
     * A parent the record points to but that is not linked: when exactly one parent is linked and that parent has
     * exactly one spouse, the spouse is likely the other parent. No evidence, no suggestion.
     */
    fun expectedParent(graph: FamilyGraph, personId: Long): Person? {
        val parents = graph.parentsOf(personId)
        if (parents.size != 1) return null
        val spouses = graph.spousesOf(parents[0].id).filter { it.id != personId }
        return spouses.singleOrNull()?.takeUnless { it.confirmedNoChildren }
    }
}
