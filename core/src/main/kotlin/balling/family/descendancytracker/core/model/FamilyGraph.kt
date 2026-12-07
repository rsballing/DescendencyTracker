package balling.family.descendancytracker.core.model

import balling.family.descendancytracker.core.rules.DateText

/**
 * An immutable snapshot of every active (not deleted) row. The derived views — work queue,
 * eligibility, trees and ancestor lines — are all computed from one of these.
 */
class FamilyGraph(
    people: List<Person>,
    val parentLinks: List<ParentChildLink>,
    val spouseLinks: List<SpouseLink>,
    ordinances: List<PersonOrdinances>,
    val externalLinks: List<ExternalLink> = emptyList(),
) {
    val people: List<Person> = people.sortedBy { it.sortKey }
    private val byId: Map<Long, Person> = people.associateBy { it.id }
    private val ordinanceById: Map<Long, PersonOrdinances> = ordinances.associateBy { it.personId }
    private val parentLinksByChild: Map<Long, List<ParentChildLink>> = parentLinks.groupBy { it.childId }
    private val childLinksByParent: Map<Long, List<ParentChildLink>> = parentLinks.groupBy { it.parentId }
    private val spouseLinksByPerson: Map<Long, List<SpouseLink>> =
        spouseLinks.flatMap { listOf(it.personAId to it, it.personBId to it) }.groupBy({ it.first }, { it.second })

    val root: Person? = people.firstOrNull { it.isRoot }

    fun person(id: Long?): Person? = id?.let { byId[it] }

    /** Same defaults as the desktop `OrdinanceService.getOrCreateForPerson`. */
    fun ordinances(personId: Long): PersonOrdinances = ordinanceById[personId] ?: PersonOrdinances(personId)

    fun parentLinksOf(childId: Long): List<ParentChildLink> =
        parentLinksByChild[childId].orEmpty().filter { byId.containsKey(it.parentId) }

    fun childLinksOf(parentId: Long): List<ParentChildLink> =
        childLinksByParent[parentId].orEmpty().filter { byId.containsKey(it.childId) }
            .sortedWith(compareBy<ParentChildLink> { it.childOrder ?: Int.MAX_VALUE }
                .thenBy { DateText.extractYear(byId[it.childId]?.birthDateText) ?: Int.MAX_VALUE }
                .thenBy { byId[it.childId]?.displayName.orEmpty() })

    fun spouseLinksOf(personId: Long): List<SpouseLink> =
        spouseLinksByPerson[personId].orEmpty().filter { link -> byId.containsKey(link.otherId(personId)) }

    fun parentsOf(personId: Long): List<Person> = parentLinksOf(personId).mapNotNull { byId[it.parentId] }

    fun childrenOf(personId: Long): List<Person> = childLinksOf(personId).mapNotNull { byId[it.childId] }

    fun spousesOf(personId: Long): List<Person> = spouseLinksOf(personId).mapNotNull { byId[it.otherId(personId)] }

    fun externalLinksOf(personId: Long): List<ExternalLink> = externalLinks.filter { it.personId == personId }

    /** True when [descendantId] can be reached from [ancestorId] through child links. */
    fun isDescendant(ancestorId: Long, descendantId: Long): Boolean {
        val visited = HashSet<Long>()
        val stack = ArrayDeque(listOf(ancestorId))
        while (stack.isNotEmpty()) {
            val current = stack.removeLast()
            if (!visited.add(current)) continue
            for (link in childLinksByParent[current].orEmpty()) {
                if (link.childId == descendantId) return true
                stack.addLast(link.childId)
            }
        }
        return false
    }

    /** Every ancestor of [personId] with its generation (1 = parent), nearest generation first. */
    fun ancestorsWithGeneration(personId: Long): Map<Long, Int> {
        val result = LinkedHashMap<Long, Int>()
        var frontier = listOf(personId)
        var generation = 0
        while (frontier.isNotEmpty()) {
            generation++
            val next = frontier.flatMap { parentLinksOf(it).map(ParentChildLink::parentId) }
                .filter { it != personId && !result.containsKey(it) }
                .distinct()
            next.forEach { result[it] = generation }
            frontier = next
        }
        return result
    }

    /** Every descendant of [personId], depth first in child order, with its depth (1 = child). */
    fun descendantsInOrder(personId: Long): List<Pair<Person, Int>> {
        val result = ArrayList<Pair<Person, Int>>()
        val visited = hashSetOf(personId)
        fun visit(id: Long, depth: Int) {
            for (child in childrenOf(id)) {
                if (!visited.add(child.id)) continue
                result += child to depth
                visit(child.id, depth + 1)
            }
        }
        visit(personId, 1)
        return result
    }

    companion object {
        val EMPTY = FamilyGraph(emptyList(), emptyList(), emptyList(), emptyList())
    }
}

