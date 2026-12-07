package balling.family.descendancytracker.core.model

import balling.family.descendancytracker.core.rules.DateText

data class Person(
    val id: Long = 0,
    val stableUuid: String = "",
    val fsPid: String? = null,
    val preferredName: String = "",
    val givenNames: String? = null,
    val surname: String? = null,
    val sex: Sex = Sex.UNKNOWN,
    val isLiving: Boolean = false,
    val birthDateText: String? = null,
    val birthDatePrecision: DatePrecision = DatePrecision.UNKNOWN,
    val birthPlace: String? = null,
    val deathDateText: String? = null,
    val deathDatePrecision: DatePrecision = DatePrecision.UNKNOWN,
    val deathPlace: String? = null,
    val reviewedStatus: ReviewedStatus = ReviewedStatus.NOT_REVIEWED,
    val lastReviewedOn: String? = null,
    val stewardshipStatus: StewardshipStatus = StewardshipStatus.UNASSIGNED,
    val notes: String? = null,
    val isRoot: Boolean = false,
    val confirmedNoChildren: Boolean = false,
    val confirmedNoSpouse: Boolean = false,
    val nonBloodRelative: Boolean = false,
    val noMoreFindable: Boolean = false,
    /** Whether more children are still to be found; "No children" is [confirmedNoChildren]. */
    val childrenListed: ChildrenListed = ChildrenListed.UNKNOWN,
    /** When the record was first made, as stored; only read, for the statistics. */
    val createdAt: String? = null,
) {
    /** Same rule as the desktop `Person.getDisplayName()`. */
    val displayName: String
        get() {
            if (preferredName.isNotBlank()) return preferredName
            val built = listOfNotNull(givenNames?.trim(), surname?.trim()).filter { it.isNotEmpty() }.joinToString(" ")
            return built.ifEmpty { "(unnamed)" }
        }

    /** "1850–1920", "1850–", "–1920", "Living" or "". */
    val lifeSpan: String
        get() {
            val birth = DateText.extractYear(birthDateText)?.toString() ?: birthDateText.orEmpty().takeIf { it.length <= 12 }.orEmpty()
            if (isLiving) return if (birth.isEmpty()) "Living" else "$birth–Living"
            val death = DateText.extractYear(deathDateText)?.toString() ?: deathDateText.orEmpty().takeIf { it.length <= 12 }.orEmpty()
            if (birth.isEmpty() && death.isEmpty()) return ""
            return "$birth–$death"
        }

    /** Sort key used by the People list: surname, then given names, then preferred name. */
    val sortKey: String
        get() = listOf(surname ?: displayName.trim().substringAfterLast(' '), givenNames ?: displayName, displayName)
            .joinToString("\u0000") { it.lowercase() }

    /** First letter used by the alphabet fast-scroll. */
    val indexLetter: Char
        get() = (surname ?: displayName.trim().substringAfterLast(' ')).firstOrNull()?.uppercaseChar()
            ?.takeIf { it.isLetter() } ?: '#'
}

data class OrdinanceEntry(
    val status: OrdinanceStatus = OrdinanceStatus.UNKNOWN,
    val reserved: Boolean = false,
) {
    val choice: StatusChoice get() = StatusChoice.of(this)
}

data class PersonOrdinances(
    val personId: Long,
    val baptism: OrdinanceEntry = OrdinanceEntry(),
    val confirmation: OrdinanceEntry = OrdinanceEntry(),
    val initiatory: OrdinanceEntry = OrdinanceEntry(),
    val endowment: OrdinanceEntry = OrdinanceEntry(),
    val sealedToParents: OrdinanceEntry = OrdinanceEntry(),
    val notes: String? = null,
) {
    operator fun get(kind: OrdinanceKind): OrdinanceEntry = when (kind) {
        OrdinanceKind.BAPTISM -> baptism
        OrdinanceKind.CONFIRMATION -> confirmation
        OrdinanceKind.INITIATORY -> initiatory
        OrdinanceKind.ENDOWMENT -> endowment
        OrdinanceKind.SEALED_TO_PARENTS -> sealedToParents
        OrdinanceKind.SEALED_TO_SPOUSE -> throw IllegalArgumentException("Sealing to spouse is stored on the spouse link.")
    }

    fun with(kind: OrdinanceKind, entry: OrdinanceEntry): PersonOrdinances = when (kind) {
        OrdinanceKind.BAPTISM -> copy(baptism = entry)
        OrdinanceKind.CONFIRMATION -> copy(confirmation = entry)
        OrdinanceKind.INITIATORY -> copy(initiatory = entry)
        OrdinanceKind.ENDOWMENT -> copy(endowment = entry)
        OrdinanceKind.SEALED_TO_PARENTS -> copy(sealedToParents = entry)
        OrdinanceKind.SEALED_TO_SPOUSE -> throw IllegalArgumentException("Sealing to spouse is stored on the spouse link.")
    }
}

data class ParentChildLink(
    val id: Long = 0,
    val parentId: Long,
    val childId: Long,
    val childOrder: Int? = null,
    val notes: String? = null,
)

data class SpouseLink(
    val id: Long = 0,
    val personAId: Long,
    val personBId: Long,
    val marriageDateText: String? = null,
    val marriageNotes: String? = null,
    val sealing: OrdinanceEntry = OrdinanceEntry(),
    val sealingStatusDate: String? = null,
    val sealingNotes: String? = null,
) {
    fun otherId(personId: Long): Long? = when (personId) {
        personAId -> personBId
        personBId -> personAId
        else -> null
    }

    fun involves(personId: Long): Boolean = personAId == personId || personBId == personId
}

data class ExternalLink(
    val id: Long = 0,
    val personId: Long,
    val site: ExternalSite,
    val value: String,
)
