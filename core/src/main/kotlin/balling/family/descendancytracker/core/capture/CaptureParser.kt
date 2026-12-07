package balling.family.descendancytracker.core.capture

import balling.family.descendancytracker.core.rules.DateText
import balling.family.descendancytracker.core.rules.Names
import balling.family.descendancytracker.core.rules.Pids

/**
 * Turns any captured text into typed facts. Pure Kotlin with no Android dependencies, so it is
 * unit-tested against the fixture corpus on its own. [armed] is the field waiting for text; it
 * breaks ties between types ("Jordan" is a place when Birth place is armed).
 */
object CaptureParser {

    private enum class Event { BIRTH, DEATH, MARRIAGE }

    private val ZERO_WIDTH = Regex("[​‌‍⁠﻿­]")
    private val SEPARATORS = Regex("""\s*(?:\r?\n|\r|\t|[•·|])\s*""")
    private val BULLETS = Regex("""^[\s•·\-–*>]+""")

    private val LABELS: List<Pair<Regex, Event?>> = listOf(
        Regex("""^(?:birth|born|christening|christened|baptism|baptized|chr\.?|bapt?\.?)\b\s*[:\-]?\s*""", RegexOption.IGNORE_CASE) to Event.BIRTH,
        Regex("""^b\.\s*""", RegexOption.IGNORE_CASE) to Event.BIRTH,
        Regex("""^(?:death|died|deceased on|burial|buried|bur\.?)\b\s*[:\-]?\s*""", RegexOption.IGNORE_CASE) to Event.DEATH,
        Regex("""^d\.\s*""", RegexOption.IGNORE_CASE) to Event.DEATH,
        Regex("""^(?:marriage|married)\b\s*[:\-]?\s*""", RegexOption.IGNORE_CASE) to Event.MARRIAGE,
        Regex("""^m\.\s*""", RegexOption.IGNORE_CASE) to Event.MARRIAGE,
        // FamilySearch copies the label with the name: "Name: Anders Hansen", "Name Anders Hansen" or "NameAnders Hansen".
        Regex("""^(?:(?:full|preferred)\s+)?name\b\s*:?\s*(?=\S)""", RegexOption.IGNORE_CASE) to null,
        Regex("""^(?:Full |Preferred )?Name(?=\p{Lu})""") to null,
        Regex("""^(?:sex|gender)\s*:?\s*(?=\S)""", RegexOption.IGNORE_CASE) to null,
        Regex("""^(?:place|location)\s*:\s*""", RegexOption.IGNORE_CASE) to null,
    )
    /** Site names in shared page titles, and a "Name" label on a line of its own, carry no fact. */
    private val SITE_NAMES = Regex("""^(?:(?:full |preferred )?name:?|FamilySearch|Ancestry(?:\.com)?|MyHeritage|Find a Grave)$""", RegexOption.IGNORE_CASE)
    private val STATUS_WORDS = Regex("""\b(Deceased|Living)\b""", RegexOption.IGNORE_CASE)

    private val YEARISH = """(?:(?:abt|bef|aft|about|circa|ca)\.?\s*)?\d{4}"""
    private val LIFE_SPAN = Regex("""^($YEARISH)\s*[–—-]\s*($YEARISH|Deceased|Living)?$""", RegexOption.IGNORE_CASE)
    private val LIFE_SPAN_FULL = Regex("""^(.+?\d{4})\s+[–—-]\s+(.+?\d{4})$""")
    private val B_D_SPAN = Regex("""^b\.?\s*(.+?)\s*[,;]?\s+d\.?\s*(.+)$""", RegexOption.IGNORE_CASE)
    private val TRAILING_SPAN = Regex("""^(.*\D)\s+((?:$YEARISH)\s*[–—-]\s*(?:$YEARISH|Deceased|Living)?)$""", RegexOption.IGNORE_CASE)
    /** "(1850–1920)" in a shared page title such as "Mary Ann Jones (1850–1920) • FamilySearch". */
    private val PAREN_SPAN = Regex("""\(\s*(\d{4}\s*[–—-]\s*(?:\d{4}|Deceased|Living)?)\s*\)""", RegexOption.IGNORE_CASE)
    private val SEX = Regex("""^(male|female|m|f)$""", RegexOption.IGNORE_CASE)
    private const val MAX_NAME_WORDS = 14
    private val NAME_WORD = Regex("""^[\p{L}][\p{L}'’.\-]*$""")
    private val PLACE_WORDS = Regex(
        """\b(county|co\.|parish|township|twp|city|state|province|shire|district|territory|kingdom|republic|united states|usa|england|scotland|wales|ireland|canada|germany|norway|sweden|denmark|mexico)\b""",
        RegexOption.IGNORE_CASE,
    )
    private val US_STATES = setOf(
        "alabama", "alaska", "arizona", "arkansas", "california", "colorado", "connecticut", "delaware", "florida",
        "georgia", "hawaii", "idaho", "illinois", "indiana", "iowa", "kansas", "kentucky", "louisiana", "maine",
        "maryland", "massachusetts", "michigan", "minnesota", "mississippi", "missouri", "montana", "nebraska",
        "nevada", "new hampshire", "new jersey", "new mexico", "new york", "north carolina", "north dakota", "ohio",
        "oklahoma", "oregon", "pennsylvania", "rhode island", "south carolina", "south dakota", "tennessee", "texas",
        "utah", "vermont", "virginia", "washington", "west virginia", "wisconsin", "wyoming",
    )

    fun parse(text: String, armed: CaptureField? = null): ParseResult {
        val cleanedWhole = cleanPiece(text)
        val facts = ArrayList<CaptureFact>()
        val links = ArrayList<CapturedLink>()
        val unclassified = ArrayList<String>()

        // Notes take the whole selection unless it is a single strong fact such as a PID or URL.
        if (armed == CaptureField.NOTES) {
            val single = cleanedWhole.let { Pids.parse(it) ?: if (Pids.isUrl(it)) it else null }
            if (single == null) {
                val notes = normalizeWhitespaceKeepLines(text)
                return ParseResult(listOf(CaptureFact(FactType.FREE_TEXT, CaptureField.NOTES, notes, notes)), emptyList(), emptyList(), emptySet())
            }
        }

        var event: Event? = eventForArmed(armed)
        for (rawPiece in text.split(SEPARATORS)) {
            var piece = cleanPiece(rawPiece)
            if (piece.isEmpty() || SITE_NAMES.matches(piece)) continue

            // Status words are dropped but noted as a hint for the Living flag.
            STATUS_WORDS.find(piece)?.let { match ->
                val pieceWithout = piece.replace(STATUS_WORDS, "").trim().trim(',', '–', '-', '—').trim()
                val isOnlyStatus = pieceWithout.isEmpty()
                val isSpanEnd = LIFE_SPAN.matches(piece)
                if (isOnlyStatus || !isSpanEnd) {
                    facts += CaptureFact(FactType.LIVING, CaptureField.LIVING, (match.value.lowercase() == "living").toString(), match.value)
                    piece = pieceWithout
                }
            }
            if (piece.isEmpty()) continue

            // Leading labels set the event context for this piece and the pieces that follow it.
            var labelled = false
            for ((label, labelEvent) in LABELS) {
                val m = label.find(piece) ?: continue
                if (labelEvent == null && label.pattern.startsWith("^(?:sex")) {
                    // "Sex: Male" — only strip when what follows is a sex value.
                    if (!SEX.matches(piece.substring(m.range.last + 1).trim())) continue
                }
                if (labelEvent != null && B_D_SPAN.matches(piece)) break
                piece = piece.substring(m.range.last + 1).trim()
                if (labelEvent != null) event = labelEvent
                labelled = true
                break
            }
            if (piece.isEmpty()) continue
            classifyPiece(piece, rawPiece.trim(), event, armed, labelled, facts, links, unclassified)
        }

        val claimed = facts.filter { it.field != null && it.type != FactType.LIVING }.groupBy { it.field!! }
        val conflicts = claimed.filter { (_, list) -> list.map { it.value }.distinct().size > 1 }.keys
        return ParseResult(facts.distinct(), links.distinct(), unclassified, conflicts)
    }

    private fun classifyPiece(
        piece: String,
        source: String,
        event: Event?,
        armed: CaptureField?,
        labelled: Boolean,
        facts: MutableList<CaptureFact>,
        links: MutableList<CapturedLink>,
        unclassified: MutableList<String>,
    ) {
        // URLs: a FamilySearch tree URL yields the PID; every record URL becomes an external link.
        if (Pids.isUrl(piece)) {
            val url = piece.substringBefore(' ')
            Pids.fromUrl(url)?.let { facts += CaptureFact(FactType.PID, CaptureField.PID, it, source) }
            links += CapturedLink(Pids.siteOf(url), url)
            return
        }

        Pids.parse(piece, lenient = armed == CaptureField.PID)?.let {
            facts += CaptureFact(FactType.PID, CaptureField.PID, it, source); return
        }

        lifeSpan(piece)?.let { (birth, death) ->
            birth?.let { facts += CaptureFact(FactType.DATE, CaptureField.BIRTH_DATE, it, source) }
            death?.let { facts += CaptureFact(FactType.DATE, CaptureField.DEATH_DATE, it, source) }
            return
        }

        DateText.normalizeOrNull(piece, strict = true)?.let {
            facts += CaptureFact(FactType.DATE, dateField(event, armed), it, source); return
        }

        if (SEX.matches(piece) && (piece.length > 1 || armed == CaptureField.SEX || labelled)) {
            val value = if (piece.lowercase().startsWith("m")) "MALE" else "FEMALE"
            facts += CaptureFact(FactType.SEX, CaptureField.SEX, value, source); return
        }

        // "14 June 1850 Springville, Utah" or "14 June 1850, Springville, Utah": a date then a place.
        splitDatePlace(piece)?.let { (date, place) ->
            facts += CaptureFact(FactType.DATE, dateField(event, armed), date, source)
            if (event == Event.MARRIAGE) unclassified += place
            else facts += CaptureFact(FactType.PLACE, placeField(event, armed), place, source)
            return
        }

        // "John Smith 1850–1920": a name followed by a life span.
        TRAILING_SPAN.matchEntire(piece)?.let { m ->
            val namePart = m.groupValues[1].trim()
            if (looksLikeName(namePart)) {
                addName(namePart, source, facts)
                lifeSpan(m.groupValues[2])?.let { (birth, death) ->
                    birth?.let { facts += CaptureFact(FactType.DATE, CaptureField.BIRTH_DATE, it, source) }
                    death?.let { facts += CaptureFact(FactType.DATE, CaptureField.DEATH_DATE, it, source) }
                }
                return
            }
        }

        // "Hansen, Anders" while the name is waiting: a surname first, not a place.
        if (armed == CaptureField.PREFERRED_NAME && looksLikeReversedName(piece)) {
            val split = Names.split(piece)
            addName("${split.given} ${split.surname}", source, facts); return
        }

        val placeScore = placeScore(piece)
        val nameLike = looksLikeName(piece)
        val armedPlace = armed?.isPlace == true
        val armedName = armed == CaptureField.PREFERRED_NAME
        val isPlace = when {
            placeScore >= 2 -> true
            nameLike && placeScore == 0 -> armedPlace && piece.split(' ').size <= 3 || event != null && armedPlace
            placeScore == 1 -> !armedName || !nameLike
            // No evidence either way: only an armed place field takes short, capitalised text.
            else -> armedPlace && piece.split(' ').let { words -> words.size <= 6 && words.count { it.first().isUpperCase() } * 2 >= words.size }
        }
        when {
            isPlace && event == Event.MARRIAGE -> unclassified += piece
            isPlace -> facts += CaptureFact(FactType.PLACE, placeField(event, armed), piece.trimEnd(',', '.'), source)
            nameLike -> addName(piece, source, facts)
            else -> unclassified += piece
        }
    }

    private fun addName(text: String, source: String, facts: MutableList<CaptureFact>) {
        val trimmed = text.trim().trimEnd(',', '.')
        // All capitals or all lower case is written as a name: "ANDERS HANSEN" and "anders hansen" → "Anders Hansen".
        val name = if (trimmed.none { it.isUpperCase() }) trimmed.split(' ').joinToString(" ") { it.replaceFirstChar(Char::uppercaseChar) }
        else Names.titleCaseIfAllCaps(trimmed)
        val split = Names.split(name)
        facts += CaptureFact(FactType.NAME, CaptureField.PREFERRED_NAME, name, source)
        split.given?.let { facts += CaptureFact(FactType.NAME, CaptureField.GIVEN_NAMES, it, source) }
        split.surname?.let { facts += CaptureFact(FactType.NAME, CaptureField.SURNAME, it, source) }
    }

    /** Birth and death from "1850–1920", "1850 - 1920", "b. 1850 d. 1920" or "14 Jun 1850 – 3 Mar 1920". */
    private fun lifeSpan(piece: String): Pair<String?, String?>? {
        LIFE_SPAN.matchEntire(piece)?.let { m ->
            val birth = DateText.normalizeOrNull(m.groupValues[1], strict = true) ?: return null
            val deathText = m.groupValues[2]
            val death = if (deathText.isEmpty() || deathText.equals("deceased", true) || deathText.equals("living", true)) null
            else DateText.normalizeOrNull(deathText, strict = true) ?: return null
            return birth to death
        }
        B_D_SPAN.matchEntire(piece)?.let { m ->
            val birth = DateText.normalizeOrNull(m.groupValues[1], strict = true) ?: return null
            val death = DateText.normalizeOrNull(m.groupValues[2], strict = true) ?: return null
            return birth to death
        }
        LIFE_SPAN_FULL.matchEntire(piece)?.let { m ->
            val birth = DateText.normalizeOrNull(m.groupValues[1], strict = true) ?: return null
            val death = DateText.normalizeOrNull(m.groupValues[2], strict = true) ?: return null
            return birth to death
        }
        return null
    }

    private fun splitDatePlace(piece: String): Pair<String, String>? {
        val tokens = piece.split(' ')
        for (end in tokens.size - 1 downTo 1) {
            val datePart = tokens.subList(0, end).joinToString(" ").trimEnd(',')
            val placePart = tokens.subList(end, tokens.size).joinToString(" ").trim().removePrefix("in ").trim().trimStart(',').trim()
            if (placePart.isEmpty() || placePart.first().isDigit()) continue
            val date = DateText.normalizeOrNull(datePart, strict = true) ?: continue
            return date to placePart.trimEnd(',', '.')
        }
        return null
    }

    private fun looksLikeReversedName(text: String): Boolean {
        val parts = text.trim().trimEnd('.').split(',').map { it.trim() }
        if (parts.size != 2 || parts.any { it.isEmpty() } || PLACE_WORDS.containsMatchIn(text) || parts[1].lowercase() in US_STATES) return false
        val words = parts.flatMap { it.split(' ') }.filter { it.isNotEmpty() }
        return words.size in 2..MAX_NAME_WORDS && words.all { NAME_WORD.matches(it) }
    }

    private fun looksLikeName(text: String): Boolean {
        if (text.contains(',') || text.any { it.isDigit() }) return false
        val words = text.trim().trimEnd('.').split(' ').filter { it.isNotEmpty() }
        // Long names are real ("Johan Frederik Christian Ludvig Wilhelm von Holstein Rathlou"): up to MAX_NAME_WORDS.
        if (words.isEmpty() || words.size > MAX_NAME_WORDS) return false
        return words.all { NAME_WORD.matches(it) } &&
            words.count { it.first().isUpperCase() } >= (words.size + 1) / 2
    }

    /** 0 = no evidence it is a place, 1 = some, 2 = strong. */
    private fun placeScore(text: String): Int {
        val parts = text.split(',').map { it.trim().lowercase() }.filter { it.isNotEmpty() }
        var score = 0
        if (parts.size >= 3) score += 2 else if (parts.size == 2) score += 1
        if (PLACE_WORDS.containsMatchIn(text)) score += 1
        if (parts.size >= 2 && parts.last() in US_STATES) score += 1
        if (parts.size == 1 && parts[0] in US_STATES) score += 1
        return score.coerceAtMost(2)
    }

    private fun eventForArmed(armed: CaptureField?): Event? = when (armed) {
        CaptureField.BIRTH_DATE, CaptureField.BIRTH_PLACE -> Event.BIRTH
        CaptureField.DEATH_DATE, CaptureField.DEATH_PLACE -> Event.DEATH
        CaptureField.MARRIAGE_DATE -> Event.MARRIAGE
        else -> null
    }

    /** A labelled event wins; otherwise the armed date field; otherwise unresolved (null) for the planner. */
    private fun dateField(event: Event?, armed: CaptureField?): CaptureField? = when (event) {
        Event.BIRTH -> CaptureField.BIRTH_DATE
        Event.DEATH -> CaptureField.DEATH_DATE
        Event.MARRIAGE -> CaptureField.MARRIAGE_DATE
        null -> armed?.takeIf { it.isDate }
    }

    private fun placeField(event: Event?, armed: CaptureField?): CaptureField? = when (event) {
        Event.BIRTH -> CaptureField.BIRTH_PLACE
        Event.DEATH -> CaptureField.DEATH_PLACE
        Event.MARRIAGE -> null
        null -> armed?.takeIf { it.isPlace }
    }

    /** Trim, collapse whitespace, remove zero-width characters, straighten quotes, strip bullets. */
    fun cleanPiece(text: String): String = text
        .replace(ZERO_WIDTH, "")
        .replace('‘', '\'').replace('’', '\'').replace('“', '"').replace('”', '"')
        .replace(' ', ' ')
        .replace(PAREN_SPAN, " $1")
        .replace(Regex("""\s+"""), " ")
        .replace(BULLETS, "")
        .trim()
        .trim('"')
        .trim()

    private fun normalizeWhitespaceKeepLines(text: String): String = text
        .replace(ZERO_WIDTH, "")
        .replace('‘', '\'').replace('’', '\'').replace('“', '"').replace('”', '"')
        .lines().map { it.replace(Regex("""[ \t ]+"""), " ").trim() }
        .filter { it.isNotEmpty() }
        .joinToString("\n")
}
