package balling.family.descendancytracker.core.rules

data class SplitName(val given: String?, val surname: String?)

/** Name splitting and casing, used by the editor and by Capture. */
object Names {
    private val SUFFIXES = setOf("jr", "sr", "ii", "iii", "iv", "v")
    private val PARTICLES = setOf("van", "von", "de", "der", "den", "del", "della", "da", "di", "du", "la", "le", "ter", "ten", "st", "st.")

    /**
     * "Mary Ann Jones" → given "Mary Ann", surname "Jones". "Jones, Mary Ann" is also understood.
     * Lower-case particles stay with the surname ("Ludwig van Beethoven" → "van Beethoven").
     */
    fun split(fullName: String?): SplitName {
        val name = fullName?.trim()?.replace(Regex("""\s+"""), " ").orEmpty()
        if (name.isEmpty()) return SplitName(null, null)
        if (name.count { it == ',' } == 1) {
            val (surname, given) = name.split(',').map { it.trim() }
            if (surname.isNotEmpty() && given.isNotEmpty() && SUFFIXES.none { given.lowercase().trimEnd('.') == it }) {
                return SplitName(given, surname)
            }
        }
        val tokens = name.replace(",", "").split(' ').toMutableList()
        while (tokens.size > 1 && tokens.last().lowercase().trimEnd('.') in SUFFIXES) tokens.removeAt(tokens.lastIndex)
        if (tokens.size == 1) return SplitName(tokens[0], null)
        var surnameStart = tokens.lastIndex
        while (surnameStart > 1 && tokens[surnameStart - 1].lowercase() in PARTICLES) surnameStart--
        return SplitName(
            given = tokens.subList(0, surnameStart).joinToString(" "),
            surname = tokens.subList(surnameStart, tokens.size).joinToString(" "),
        )
    }

    /** True when the text has letters and none of them are lower case. */
    fun isAllCaps(text: String): Boolean = text.any { it.isLetter() } && text.none { it.isLowerCase() }

    /** "MARY ANN MCDONALD-O'BRIEN" → "Mary Ann McDonald-O'Brien". Mixed-case text is returned unchanged. */
    fun titleCaseIfAllCaps(text: String): String {
        if (!isAllCaps(text)) return text
        return text.lowercase().split(' ').joinToString(" ") { word ->
            word.split('-').joinToString("-") { part -> titleCaseWord(part) }
        }
    }

    private fun titleCaseWord(word: String): String {
        if (word.isEmpty()) return word
        if (word.trimEnd('.') in SUFFIXES && word.trimEnd('.').length > 1 && word.trimEnd('.').all { it in "iv" }) return word.uppercase()
        val base = word.replaceFirstChar { it.uppercaseChar() }
        return when {
            base.startsWith("Mc") && base.length > 2 -> "Mc" + base.substring(2).replaceFirstChar { it.uppercaseChar() }
            base.length > 2 && base[1] == '\'' -> base.substring(0, 2) + base.substring(2).replaceFirstChar { it.uppercaseChar() }
            else -> base
        }
    }
}
