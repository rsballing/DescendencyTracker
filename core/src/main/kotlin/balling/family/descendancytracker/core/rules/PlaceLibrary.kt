package balling.family.descendancytracker.core.rules

import balling.family.descendancytracker.core.model.Person
import java.text.Normalizer

/** A place used in the tree, as it is most often spelled, and how many people's events use it. */
data class PlaceEntry(val name: String, val uses: Int)

/**
 * Every birth and death place entered so far, for suggesting places as they are typed. Spellings that differ only
 * in capitals, accents or spacing are one place, shown in its most common spelling.
 */
class PlaceLibrary(val places: List<PlaceEntry>) {

    /**
     * Places matching [query], best first, at most [limit]. Each typed word must start a word of the place
     * ("rib den" finds "Ribe, Denmark"). Places that begin with the query come first, then the most used.
     * A blank query gives the most used places. A place exactly equal to the query is left out.
     */
    fun suggest(query: String, limit: Int = 5): List<PlaceEntry> {
        val typed = key(query)
        if (typed.isEmpty()) return places.take(limit)
        val words = typed.split(' ')
        return places.asSequence()
            .map { it to key(it.name) }
            .filter { (_, k) -> k != typed && words.all { w -> k.split(' ').any { it.startsWith(w) } } }
            .sortedWith(compareByDescending<Pair<PlaceEntry, String>> { (_, k) -> k.startsWith(typed) }.thenByDescending { it.first.uses }.thenBy { it.second })
            .take(limit)
            .map { it.first }
            .toList()
    }

    companion object {
        val EMPTY = PlaceLibrary(emptyList())

        fun of(people: List<Person>): PlaceLibrary = fromTexts(people.flatMap { listOfNotNull(it.birthPlace, it.deathPlace) })

        fun fromTexts(placeTexts: List<String>): PlaceLibrary {
            val groups = placeTexts.map { it.trim().replace(Regex("""\s+"""), " ") }.filter { it.isNotEmpty() }.groupBy(::key)
            val entries = groups.values.map { spellings ->
                val common = spellings.groupingBy { it }.eachCount().entries.sortedWith(compareByDescending<Map.Entry<String, Int>> { it.value }.thenBy { it.key }).first().key
                PlaceEntry(common, spellings.size)
            }
            return PlaceLibrary(entries.sortedWith(compareByDescending<PlaceEntry> { it.uses }.thenBy { it.name.lowercase() }))
        }

        /** Lower case, accents removed, punctuation as spaces: "Århus,  Danmark" and "arhus danmark" match. */
        fun key(text: String): String = Normalizer.normalize(text.lowercase(), Normalizer.Form.NFD)
            .replace(Regex("""\p{Mn}+"""), "")
            .replace('ø', 'o').replace('æ', 'a').replace('ß', 's')
            .replace(Regex("""[^\p{L}\p{N}]+"""), " ")
            .trim()
    }
}
