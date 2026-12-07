package balling.family.descendancytracker.core.rules

import balling.family.descendancytracker.core.model.FamilyGraph
import balling.family.descendancytracker.core.model.Sex

/** Describes how a person is related to the root person ("Great-grandmother", "1st cousin 2× removed"). */
object Kinship {

    fun describe(graph: FamilyGraph, personId: Long): String? {
        val root = graph.root ?: return null
        if (root.id == personId) return "Root person"
        val sex = graph.person(personId)?.sex ?: return null

        if (graph.spouseLinksOf(root.id).any { it.otherId(root.id) == personId }) return gendered(sex, "Husband", "Wife", "Spouse")

        bloodRelation(graph, root.id, personId)?.let { return it }

        // Spouse of a blood relative.
        for (spouse in graph.spousesOf(personId)) {
            val viaSpouse = if (spouse.id == root.id) continue else bloodRelation(graph, root.id, spouse.id) ?: continue
            return "Spouse of ${spouse.displayName} ($viaSpouse)"
        }
        return null
    }

    private fun bloodRelation(graph: FamilyGraph, rootId: Long, personId: Long): String? {
        val rootAncestors = graph.ancestorsWithGeneration(rootId) + (rootId to 0)
        val personAncestors = graph.ancestorsWithGeneration(personId) + (personId to 0)
        // Closest common ancestor by combined distance.
        val common = rootAncestors.keys.intersect(personAncestors.keys)
            .minByOrNull { rootAncestors.getValue(it) + personAncestors.getValue(it) } ?: return null
        val up = rootAncestors.getValue(common)   // generations from root up to the common ancestor
        val down = personAncestors.getValue(common) // generations from the person up to the common ancestor
        return blood(up, down, graph.person(personId)?.sex ?: Sex.UNKNOWN)
    }

    private fun blood(up: Int, down: Int, sex: Sex): String = when {
        down == 0 -> ancestorName(up, sex)
        up == 0 -> descendantName(down, sex)
        up == 1 && down == 1 -> gendered(sex, "Brother", "Sister", "Sibling")
        down == 1 -> greats(up - 2) + gendered(sex, "Uncle", "Aunt", "Parent's sibling").let { if (up == 2) it else it.lowercase() }
        up == 1 -> greats(down - 2) + gendered(sex, "Nephew", "Niece", "Sibling's child").let { if (down == 2) it else it.lowercase() }
        else -> {
            val degree = minOf(up, down) - 1
            val removed = kotlin.math.abs(up - down)
            "${ordinal(degree)} cousin" + if (removed > 0) " $removed× removed" else ""
        }
    }

    private fun ancestorName(generation: Int, sex: Sex): String {
        val base = gendered(sex, "Father", "Mother", "Parent")
        return when (generation) {
            1 -> base
            2 -> "Grand" + base.lowercase()
            else -> greats(generation - 2) + "grand" + base.lowercase()
        }
    }

    private fun descendantName(generation: Int, sex: Sex): String {
        val base = gendered(sex, "Son", "Daughter", "Child")
        return when (generation) {
            1 -> base
            2 -> "Grand" + base.lowercase()
            else -> greats(generation - 2) + "grand" + base.lowercase()
        }
    }

    /** "", "Great-", "2× great-", ... */
    private fun greats(count: Int): String = when {
        count <= 0 -> ""
        count == 1 -> "Great-"
        else -> "$count× great-"
    }

    private fun gendered(sex: Sex, male: String, female: String, neutral: String) = when (sex) {
        Sex.MALE -> male
        Sex.FEMALE -> female
        Sex.UNKNOWN -> neutral
    }

    private fun ordinal(n: Int): String = n.toString() + when {
        n % 100 in 11..13 -> "th"
        n % 10 == 1 -> "st"
        n % 10 == 2 -> "nd"
        n % 10 == 3 -> "rd"
        else -> "th"
    }
}
