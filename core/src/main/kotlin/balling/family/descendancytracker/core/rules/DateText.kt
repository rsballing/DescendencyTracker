package balling.family.descendancytracker.core.rules

import balling.family.descendancytracker.core.model.DatePrecision

/** How to read an all-number date such as "3 4 1904" when both of the first two numbers could be the month. */
enum class DateOrder(val label: String) {
    DAY_MONTH_YEAR("Day–Month–Year"),
    MONTH_DAY_YEAR("Month–Day–Year"),
}

/** A date as the parser reads it: the standard text and its precision. */
data class DateReading(val text: String, val precision: DatePrecision)

/**
 * Genealogy date text: normalisation to "14 Jun 1904", precision detection and year extraction.
 * Dates are kept as text, as on desktop, so partial and qualified dates survive unchanged.
 *
 * Besides the text formats, the parser reads digits typed on a number pad: "1904", "6 1904",
 * "14.6.1904", "1850-1855". [strict] turns that digit grammar off and reads only the original
 * formats; Capture uses it so that numbers inside pasted text are not mistaken for dates.
 */
object DateText {
    private val YEAR_PATTERN = Regex("""\b(\d{4})\b""")

    val MONTHS = listOf("Jan", "Feb", "Mar", "Apr", "May", "Jun", "Jul", "Aug", "Sep", "Oct", "Nov", "Dec")
    private val MONTH_NAMES = listOf(
        "january", "february", "march", "april", "may", "june",
        "july", "august", "september", "october", "november", "december",
    )
    private val DAYS_IN_MONTH = intArrayOf(31, 29, 31, 30, 31, 30, 31, 31, 30, 31, 30, 31)

    private const val MONTH = """([A-Za-z]{3,9})\.?"""
    private val ISO = Regex("""^(\d{4})-(\d{1,2})-(\d{1,2})$""")
    private val SLASH = Regex("""^(\d{1,2})/(\d{1,2})/(\d{4})$""")
    private val DAY_MONTH_YEAR = Regex("""^(\d{1,2})(?:st|nd|rd|th)?\s+$MONTH,?\s+(\d{4})$""")
    private val MONTH_DAY_YEAR = Regex("""^$MONTH\s+(\d{1,2})(?:st|nd|rd|th)?,?\s+(\d{4})$""")
    private val MONTH_YEAR = Regex("""^$MONTH,?\s+(\d{4})$""")
    private val YEAR_ONLY = Regex("""^(\d{4})$""")
    private val BETWEEN = Regex("""^(?:bet\.?|btw\.?|between)\s+(.+?)\s+(?:and|&|-|–)\s+(.+)$""", RegexOption.IGNORE_CASE)
    private val FROM_TO = Regex("""^from\s+(.+?)\s+to\s+(.+)$""", RegexOption.IGNORE_CASE)

    /** Digit grammar: a run of spaces, dots, commas, slashes or dashes separates the numbers. */
    private val SEPARATOR_RUN = Regex("""[\s.,/\-–]+""")
    private val DIGITS_AND_SEPARATORS = Regex("""^[\d\s.,/\-–]*\d[\d\s.,/\-–]*$""")
    private val YEAR_RANGE = Regex("""^(\d{4})\s*[-–]\s*(\d{4})$""")

    private val QUALIFIERS: List<Pair<Regex, String>> = listOf(
        Regex("""^(?:abt\.?|about|circa|ca\.?|c\.|c|approx\.?|approximately|around|est\.?|estimated|~)\s*(.+)$""", RegexOption.IGNORE_CASE) to "abt",
        Regex("""^(?:bef\.?|before|by)\s+(.+)$""", RegexOption.IGNORE_CASE) to "bef",
        Regex("""^(?:aft\.?|after)\s+(.+)$""", RegexOption.IGNORE_CASE) to "aft",
    )

    /** The qualifier words the entry chips toggle, and the prefixes that light each one. */
    val CHIP_QUALIFIERS = listOf("abt", "bef", "aft")
    private val QUALIFIER_PREFIXES: List<Pair<Regex, String>> = listOf(
        Regex("""^(?:approximately|approx\.?|estimated|est\.?|around|about|circa|abt\.?|ca\.?|c\.|c(?=\d)|~)(?=[\s\d]|$)\s*""", RegexOption.IGNORE_CASE) to "abt",
        Regex("""^(?:before|bef\.?|by)(?=\s|$)\s*""", RegexOption.IGNORE_CASE) to "bef",
        Regex("""^(?:after|aft\.?)(?=\s|$)\s*""", RegexOption.IGNORE_CASE) to "aft",
    )

    /** First four-digit run in the text, exactly like the desktop `extractYear`. */
    fun extractYear(text: String?): Int? {
        if (text.isNullOrBlank()) return null
        return YEAR_PATTERN.find(text)?.groupValues?.get(1)?.toInt()
    }

    /**
     * Returns the standard form of [text] when it is recognised as a date, otherwise null.
     * "14 June 1904", "June 14, 1904", "6/14/1904", "1904-06-14" and "14.6.1904" all become "14 Jun 1904".
     * [order] settles all-number dates whose first two numbers are both 12 or less.
     */
    fun normalizeOrNull(text: String?, order: DateOrder = DateOrder.DAY_MONTH_YEAR, strict: Boolean = false): String? {
        val t = text?.trim()?.replace(Regex("""\s+"""), " ")?.trimEnd('.', ',', ';') ?: return null
        if (t.isEmpty()) return null
        if (!strict) {
            YEAR_RANGE.matchEntire(t)?.let { m ->
                val (a, b) = m.destructured
                return if (b.toInt() >= a.toInt()) "bet $a and $b" else null
            }
        }
        parsePlain(t, order, strict)?.let { return it }
        BETWEEN.matchEntire(t)?.let { m ->
            val a = parsePlain(m.groupValues[1].trim(), order, strict) ?: return null
            val b = parsePlain(m.groupValues[2].trim(), order, strict) ?: return null
            return "bet $a and $b"
        }
        FROM_TO.matchEntire(t)?.let { m ->
            val a = parsePlain(m.groupValues[1].trim(), order, strict) ?: return null
            val b = parsePlain(m.groupValues[2].trim(), order, strict) ?: return null
            return "from $a to $b"
        }
        for ((pattern, qualifier) in QUALIFIERS) {
            val m = pattern.matchEntire(t) ?: continue
            val inner = parsePlain(m.groupValues[1].trim(), order, strict) ?: return null
            return "$qualifier $inner"
        }
        return null
    }

    /** Normalises recognised dates and returns anything else trimmed but unchanged. */
    fun normalize(text: String?, order: DateOrder = DateOrder.DAY_MONTH_YEAR): String? {
        val trimmed = text?.trim()?.takeIf { it.isNotEmpty() } ?: return null
        return normalizeOrNull(trimmed, order) ?: trimmed
    }

    fun isDate(text: String?): Boolean = normalizeOrNull(text) != null

    /** The standard text and precision of [text], or null when it is blank or cannot be read as a date. */
    fun read(text: String?, order: DateOrder = DateOrder.DAY_MONTH_YEAR): DateReading? {
        val normalized = normalizeOrNull(text, order) ?: return null
        return DateReading(normalized, precisionOfNormalized(normalized))
    }

    /** Precision of a date as typed or normalised. Qualified and unrecognised dates are [DatePrecision.UNKNOWN]. */
    fun precisionOf(text: String?, order: DateOrder = DateOrder.DAY_MONTH_YEAR): DatePrecision {
        val normalized = normalizeOrNull(text, order) ?: return DatePrecision.UNKNOWN
        return precisionOfNormalized(normalized)
    }

    private val EXACT_FORM = Regex("""^\d{1,2} [A-Z][a-z]{2} \d{3,4}$""")
    private val MONTH_YEAR_FORM = Regex("""^[A-Z][a-z]{2} \d{3,4}$""")
    private val YEAR_FORM = Regex("""^\d{3,4}$""")

    private fun precisionOfNormalized(normalized: String): DatePrecision = when {
        EXACT_FORM.matches(normalized) -> DatePrecision.EXACT
        MONTH_YEAR_FORM.matches(normalized) -> DatePrecision.MONTH_YEAR
        YEAR_FORM.matches(normalized) -> DatePrecision.YEAR_ONLY
        else -> DatePrecision.UNKNOWN
    }

    /** "abt", "bef" or "aft" when [text] starts with that qualifier (or a synonym such as "circa"), else null. */
    fun qualifierOf(text: String?): String? {
        val t = text?.trimStart() ?: return null
        return QUALIFIER_PREFIXES.firstOrNull { (pattern, _) -> pattern.containsMatchIn(t) }?.second
    }

    /** [text] with its abt/bef/aft prefix replaced by [qualifier], or removed when [qualifier] is null. */
    fun withQualifier(text: String, qualifier: String?): String {
        val t = text.trimStart()
        val rest = QUALIFIER_PREFIXES.firstNotNullOfOrNull { (pattern, _) -> pattern.find(t)?.let { t.substring(it.range.last + 1) } } ?: t
        return when {
            qualifier == null -> rest
            rest.isEmpty() -> "$qualifier "
            else -> "$qualifier $rest"
        }
    }

    private fun parsePlain(t: String, order: DateOrder, strict: Boolean): String? {
        ISO.matchEntire(t)?.let { m ->
            val (y, mo, d) = m.destructured
            return exact(d.toInt(), mo.toInt(), y.toInt())
        }
        if (strict) {
            SLASH.matchEntire(t)?.let { m ->
                val (mo, d, y) = m.destructured
                // US order first, as FamilySearch and Ancestry use in the US; fall back to day/month when the month is impossible.
                return exact(d.toInt(), mo.toInt(), y.toInt()) ?: exact(mo.toInt(), d.toInt(), y.toInt())
            }
        } else if (DIGITS_AND_SEPARATORS.matches(t)) {
            return parseDigits(t.split(SEPARATOR_RUN).filter { it.isNotEmpty() }, order)
        }
        parseWords(t)?.let { return it }
        if (YEAR_ONLY.matches(t)) return t
        // "14-Jun-1904" or "14.June.1904": any other separators between a day, month name and year.
        if (!strict) {
            val spaced = t.replace(SEPARATOR_RUN, " ").trim()
            if (spaced != t) parseWords(spaced)?.let { return it }
        }
        return null
    }

    private fun parseWords(t: String): String? {
        DAY_MONTH_YEAR.matchEntire(t)?.let { m ->
            val month = monthNumber(m.groupValues[2]) ?: return null
            return exact(m.groupValues[1].toInt(), month, m.groupValues[3].toInt())
        }
        MONTH_DAY_YEAR.matchEntire(t)?.let { m ->
            val month = monthNumber(m.groupValues[1]) ?: return null
            return exact(m.groupValues[2].toInt(), month, m.groupValues[3].toInt())
        }
        MONTH_YEAR.matchEntire(t)?.let { m ->
            val month = monthNumber(m.groupValues[1]) ?: return null
            return "${MONTHS[month - 1]} ${m.groupValues[2]}"
        }
        return null
    }

    /** "1904" → year; "6 1904" → month and year; "14 6 1904" → day, month and year (see [DateOrder]). */
    private fun parseDigits(numbers: List<String>, order: DateOrder): String? {
        fun isYear(s: String) = s.length in 3..4
        fun isSmall(s: String) = s.length in 1..2
        return when (numbers.size) {
            1 -> numbers[0].takeIf(::isYear)
            2 -> {
                val (m, y) = numbers
                if (!isSmall(m) || !isYear(y) || m.toInt() !in 1..12) null else "${MONTHS[m.toInt() - 1]} $y"
            }
            3 -> {
                val (a, b, y) = numbers
                if (!isSmall(a) || !isSmall(b) || !isYear(y)) return null
                val first = a.toInt()
                val second = b.toInt()
                val dayFirst = when {
                    first > 12 && second <= 12 -> true
                    first <= 12 && second > 12 -> false
                    else -> order == DateOrder.DAY_MONTH_YEAR
                }
                if (dayFirst) exact(first, second, y.toInt()) else exact(second, first, y.toInt())
            }
            else -> null
        }
    }

    private fun isLeapYear(year: Int) = year % 4 == 0 && (year % 100 != 0 || year % 400 == 0)

    private fun exact(day: Int, month: Int, year: Int): String? {
        if (month !in 1..12 || day < 1 || day > DAYS_IN_MONTH[month - 1]) return null
        if (month == 2 && day == 29 && !isLeapYear(year)) return null
        return "$day ${MONTHS[month - 1]} $year"
    }

    /** 1-based month number for "Jun", "June", "jun." or "Sept"; null for anything else. */
    fun monthNumber(token: String): Int? {
        val lower = token.lowercase().trimEnd('.')
        if (lower.length < 3) return null
        if (lower == "sept") return 9
        val index = MONTH_NAMES.indexOfFirst { it == lower || (lower.length == 3 && it.startsWith(lower)) }
        return if (index >= 0) index + 1 else null
    }
}
