package balling.family.descendancytracker.core.model

/** Values are stored by [name] in SQLite, exactly as the desktop app stores them. */
enum class Sex(val label: String) {
    MALE("Male"),
    FEMALE("Female"),
    UNKNOWN("Unknown"),
}

enum class DatePrecision(val label: String) {
    EXACT("Exact"),
    MONTH_YEAR("Month + Year"),
    YEAR_ONLY("Year Only"),
    UNKNOWN("Unknown"),
}

enum class ReviewedStatus(val label: String) {
    NOT_REVIEWED("Not Reviewed"),
    IN_PROGRESS("In Progress"),
    REVIEWED("Reviewed"),
}

/** Whether every child of a person is linked; an Android addition stored by [name]. */
enum class ChildrenListed(val label: String) {
    UNKNOWN("Not checked"),
    MORE("More to find"),
    ALL("All listed"),
}

enum class StewardshipStatus(val label: String) {
    UNASSIGNED("Unassigned"),
    MINE("Mine"),
    SHARED("Shared"),
    MONITOR_ONLY("Monitor Only"),
    EXTERNALLY_MANAGED("Externally Managed"),
}

enum class SyncStatus {
    LOCAL_ONLY,
    DIRTY_UPDATE,
    DIRTY_DELETE,
    SYNCED,
    CONFLICT,
    ERROR,
}

/** The desktop ordinance status column values. "Reserved" is [OPEN] plus a reserved flag; see [StatusChoice]. */
enum class OrdinanceStatus(val label: String) {
    COMPLETE("Complete"),
    OPEN("Open"),
    BLOCKED_110("Blocked 110"),
    SOON_1Y("Soon 1Y"),
    SOON_2Y("Soon 2Y"),
    SOON_5Y("Soon 5Y"),
    SOON_10Y("Soon 10Y"),
    NOT_APPLICABLE("Not Applicable"),
    UNKNOWN("Unknown"),
}

/**
 * The ten statuses a user can pick from a chip or with a shortcut key.
 * [RESERVED] is stored as [OrdinanceStatus.OPEN] with the reserved flag set.
 */
enum class StatusChoice(val label: String, val shortcut: Char) {
    COMPLETE("Complete", 'C'),
    OPEN("Open", 'O'),
    RESERVED("Reserved", 'R'),
    BLOCKED_110("Blocked 110", 'B'),
    SOON_1Y("Soon 1Y", '1'),
    SOON_2Y("Soon 2Y", '2'),
    SOON_5Y("Soon 5Y", '5'),
    SOON_10Y("Soon 10Y", '0'),
    NOT_APPLICABLE("Not Applicable", 'N'),
    UNKNOWN("Unknown", 'U');

    fun toEntry(): OrdinanceEntry = when (this) {
        RESERVED -> OrdinanceEntry(OrdinanceStatus.OPEN, reserved = true)
        else -> OrdinanceEntry(OrdinanceStatus.valueOf(name), reserved = false)
    }

    companion object {
        fun of(entry: OrdinanceEntry): StatusChoice =
            if (entry.status == OrdinanceStatus.OPEN && entry.reserved) RESERVED
            else valueOf(entry.status.name)

        fun of(status: OrdinanceStatus): StatusChoice = valueOf(status.name)

        fun forShortcut(key: Char): StatusChoice? = entries.firstOrNull { it.shortcut == key.uppercaseChar() }
    }
}

enum class ExternalSite(val label: String) {
    FAMILYSEARCH("FamilySearch"),
    ANCESTRY("Ancestry"),
    MYHERITAGE("MyHeritage"),
    FIND_A_GRAVE("Find a Grave"),
    OTHER("Other"),
}

/** The five person-level ordinances plus the per-spouse sealing. */
enum class OrdinanceKind(val label: String) {
    BAPTISM("Baptism"),
    CONFIRMATION("Confirmation"),
    INITIATORY("Initiatory"),
    ENDOWMENT("Endowment"),
    SEALED_TO_PARENTS("Sealed to Parents"),
    SEALED_TO_SPOUSE("Sealed to Spouse");

    companion object {
        val personal = listOf(BAPTISM, CONFIRMATION, INITIATORY, ENDOWMENT, SEALED_TO_PARENTS)
    }
}

/** Parses a stored enum name, falling back to [default] for null or unrecognised values. */
inline fun <reified E : Enum<E>> enumOrDefault(value: String?, default: E): E =
    if (value == null) default else enumValues<E>().firstOrNull { it.name == value } ?: default
