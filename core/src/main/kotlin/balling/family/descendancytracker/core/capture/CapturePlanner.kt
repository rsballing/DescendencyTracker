package balling.family.descendancytracker.core.capture

import balling.family.descendancytracker.core.rules.Names

data class FieldValue(val field: CaptureField, val value: String)

data class ReviewItem(
    val field: CaptureField,
    val value: String,
    val source: String,
    /** The value already in the field, when filling would replace it. */
    val oldValue: String?,
    val ticked: Boolean,
)

sealed interface CapturePlan {
    val links: List<CapturedLink>

    /** Fill these fields now; [attached] are derived fields (given/surname, living) applied alongside. */
    data class Fill(
        val fills: List<FieldValue>,
        val attached: List<FieldValue>,
        override val links: List<CapturedLink>,
        /** The text did not look like what the field holds; it went in anyway, for the user to check and undo. */
        val unsure: Boolean = false,
    ) : CapturePlan

    /** Several facts, conflicts or an overwrite: show a review card. */
    data class Review(val items: List<ReviewItem>, val attached: List<FieldValue>, override val links: List<CapturedLink>) : CapturePlan

    /** Free text with no notes field armed: ask the user where it goes. */
    data class AskWhere(val text: String, override val links: List<CapturedLink>) : CapturePlan

    data object Nothing : CapturePlan {
        override val links: List<CapturedLink> = emptyList()
    }
}

/**
 * Decides where each parsed fact goes. A field the user typed in is never overwritten silently:
 * [current] holds the editor's values and [captured] the values Capture itself put there.
 */
object CapturePlanner {

    /** Fields that hold a choice, not text: free text never goes into them. */
    private val NOT_FREE_TEXT = setOf(CaptureField.LIVING, CaptureField.SEX)

    private val ATTACHED_FIELDS = setOf(CaptureField.GIVEN_NAMES, CaptureField.SURNAME, CaptureField.LIVING)

    fun plan(
        result: ParseResult,
        armed: CaptureField?,
        current: Map<CaptureField, String>,
        captured: Map<CaptureField, String>,
        queue: List<CaptureField> = emptyList(),
    ): CapturePlan {
        fun isTyped(field: CaptureField, newValue: String): Boolean {
            val now = current[field].orEmpty()
            return now.isNotBlank() && now != captured[field] && now != newValue
        }

        val resolved = result.facts.mapNotNull { fact ->
            val field = fact.field ?: resolveField(fact, armed, current, queue) ?: return@mapNotNull null
            fact.copy(field = field)
        }
        val primary = resolved.filter { it.field !in ATTACHED_FIELDS }
        val attached = resolved.filter { it.field in ATTACHED_FIELDS && !isTyped(it.field!!, it.value) }
            .map { FieldValue(it.field!!, it.value) }
            .distinctBy { it.field }

        // Waiting for a PID and no PID found: short text goes into the PID field anyway, to be checked.
        if (armed == CaptureField.PID && result.links.isEmpty() && resolved.none { it.field == CaptureField.PID } &&
            resolved.all { it.type == FactType.NAME } && (resolved.isNotEmpty() || result.unclassified.isNotEmpty())
        ) {
            val text = resolved.firstOrNull { it.field == CaptureField.PREFERRED_NAME }?.source ?: result.unclassified.joinToString(" ")
            if (text.isNotBlank()) return CapturePlan.Fill(listOf(FieldValue(CaptureField.PID, text.trim())), emptyList(), result.links, unsure = true)
        }

        if (primary.isEmpty()) {
            // Waiting for a name: whatever short text arrives is the name, split into given names and surname.
            if (armed == CaptureField.PREFERRED_NAME && result.unclassified.isNotEmpty()) {
                nameFill(result.unclassified.joinToString(" "), ::isTyped, result.links)?.let { return it }
            }
            // Any other field waiting for text takes it as it is; the user checks it and can undo.
            if (armed != null && armed !in NOT_FREE_TEXT && result.unclassified.isNotEmpty()) {
                return CapturePlan.Fill(listOf(FieldValue(armed, result.unclassified.joinToString(" "))), emptyList(), result.links, unsure = true)
            }
            if (result.unclassified.isNotEmpty()) return CapturePlan.AskWhere(result.unclassified.joinToString(" "), result.links)
            if (result.links.isNotEmpty() || attached.isNotEmpty()) return CapturePlan.Fill(emptyList(), attached, result.links)
            return CapturePlan.Nothing
        }

        val distinctPrimary = primary.distinctBy { it.field to it.value }
        if (distinctPrimary.size == 1) {
            val fact = distinctPrimary.single()
            val field = fact.field!!
            // Text copied for the field that is waiting for it simply replaces what is there (Undo puts it back).
            return if (field != armed && isTyped(field, fact.value)) {
                CapturePlan.Review(listOf(ReviewItem(field, fact.value, fact.source, current[field], ticked = false)), attached, result.links)
            } else {
                CapturePlan.Fill(listOf(FieldValue(field, fact.value)), attached, result.links)
            }
        }

        val conflicted = distinctPrimary.groupBy { it.field }.filter { it.value.size > 1 }.keys + result.conflicts
        val items = distinctPrimary.map { fact ->
            val field = fact.field!!
            val typed = isTyped(field, fact.value)
            ReviewItem(field, fact.value, fact.source, if (typed) current[field] else null, ticked = field !in conflicted && !typed)
        }
        return CapturePlan.Review(items, attached, result.links)
    }

    /** "Hansen, Anders" or "anders hansen" as a name: the preferred name, given names and surname. */
    private fun nameFill(text: String, isTyped: (CaptureField, String) -> Boolean, links: List<CapturedLink>): CapturePlan.Fill? {
        val cleaned = text.trim().trim(',', '.', ';', ':').replace(Regex("""\s+"""), " ")
        if (cleaned.isEmpty()) return null
        val split = Names.split(Names.titleCaseIfAllCaps(cleaned))
        val given = split.given?.let(::capitalizeWords)
        val surname = split.surname?.let(::capitalizeWords)
        val name = listOfNotNull(given, surname).joinToString(" ")
        val attached = listOfNotNull(given?.let { FieldValue(CaptureField.GIVEN_NAMES, it) }, surname?.let { FieldValue(CaptureField.SURNAME, it) })
            .filterNot { isTyped(it.field, it.value) }
        return CapturePlan.Fill(listOf(FieldValue(CaptureField.PREFERRED_NAME, name)), attached, links, unsure = true)
    }

    /** "anders hansen" → "Anders Hansen"; a name typed with any capitals is left as it was written. */
    private fun capitalizeWords(text: String): String =
        if (text.any { it.isUpperCase() }) text else text.split(' ').joinToString(" ") { it.replaceFirstChar(Char::uppercaseChar) }

    /** Dates and places with no labelled event or armed field go to the first empty matching field. */
    private fun resolveField(
        fact: CaptureFact,
        armed: CaptureField?,
        current: Map<CaptureField, String>,
        queue: List<CaptureField>,
    ): CaptureField? {
        val candidates = when (fact.type) {
            FactType.DATE -> listOf(CaptureField.BIRTH_DATE, CaptureField.DEATH_DATE)
            FactType.PLACE -> listOf(CaptureField.BIRTH_PLACE, CaptureField.DEATH_PLACE)
            else -> return null
        }
        armed?.takeIf { it in candidates }?.let { return it }
        val ordered = candidates.sortedBy { queue.indexOf(it).takeIf { i -> i >= 0 } ?: Int.MAX_VALUE }
        return ordered.firstOrNull { current[it].isNullOrBlank() } ?: ordered.first()
    }

    /** The next empty field in [queue], or null when the queue is finished. */
    fun nextEmpty(queue: List<CaptureField>, values: Map<CaptureField, String>, skipped: Set<CaptureField> = emptySet()): CaptureField? =
        queue.firstOrNull { values[it].isNullOrBlank() && it !in skipped }
}
