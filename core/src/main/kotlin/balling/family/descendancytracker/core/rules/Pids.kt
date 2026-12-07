package balling.family.descendancytracker.core.rules

import balling.family.descendancytracker.core.model.ExternalSite

/** FamilySearch person IDs: four characters, a hyphen, three characters, upper case ("KWJ1-ABC"). */
object Pids {
    private val LABEL = Regex("""^(?:fs\s*)?(?:pid|id|person\s*id|familysearch\s*id|familysearch)\s*[:#]?\s*""", RegexOption.IGNORE_CASE)
    private val HYPHENATED = Regex("""^([A-Za-z0-9]{4})\s*[-–]\s*([A-Za-z0-9]{3})$""")
    private val SPACED_OR_JOINED = Regex("""^([A-Za-z0-9]{4})\s?([A-Za-z0-9]{3})$""")
    private val TREE_URL = Regex(
        """familysearch\.org/(?:[a-z]{2}/)?tree/(?:person|pedigree|fan|descendancy)(?:/[a-z\-]+)*/([A-Za-z0-9]{4}-[A-Za-z0-9]{3})\b""",
        RegexOption.IGNORE_CASE,
    )
    private val URL = Regex("""^(?:https?://|www\.)\S+$""", RegexOption.IGNORE_CASE)

    fun format(text: String): String = text.uppercase()

    /**
     * Returns the PID in [text], or null. The hyphenated form is always accepted. A spaced ("kwj1 abc")
     * or joined ("KWJ1ABC") form needs a digit, so "Mary Ann" is not mistaken for a PID, unless
     * [lenient] is set because the PID field itself is armed or being typed in.
     */
    fun parse(text: String?, lenient: Boolean = false): String? {
        val t = text?.trim()?.replace(LABEL, "")?.trim()?.trimEnd('.', ',', ';') ?: return null
        if (t.isEmpty()) return null
        fromUrl(t)?.let { return it }
        HYPHENATED.matchEntire(t)?.let { m -> return format("${m.groupValues[1]}-${m.groupValues[2]}") }
        SPACED_OR_JOINED.matchEntire(t)?.let { m ->
            if (lenient || t.any { it.isDigit() }) return format("${m.groupValues[1]}-${m.groupValues[2]}")
        }
        return null
    }

    /** The tree PID inside a FamilySearch person URL; null for record (ark:) and other URLs. */
    fun fromUrl(text: String): String? {
        if (text.contains("ark:", ignoreCase = true)) return null
        return TREE_URL.find(text)?.groupValues?.get(1)?.let(::format)
    }

    fun isUrl(text: String): Boolean = URL.matches(text.trim())

    fun siteOf(url: String): ExternalSite {
        val lower = url.lowercase()
        return when {
            "familysearch.org" in lower -> ExternalSite.FAMILYSEARCH
            Regex("""ancestry\.(com|ca|co\.uk|com\.au|de|fr|it|se|mx)""").containsMatchIn(lower) -> ExternalSite.ANCESTRY
            "myheritage." in lower -> ExternalSite.MYHERITAGE
            "findagrave.com" in lower -> ExternalSite.FIND_A_GRAVE
            else -> ExternalSite.OTHER
        }
    }

    fun familySearchUrl(pid: String): String = "https://www.familysearch.org/tree/person/details/$pid"
}
