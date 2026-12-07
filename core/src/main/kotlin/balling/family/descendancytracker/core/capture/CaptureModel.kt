package balling.family.descendancytracker.core.capture

/** Editor fields that captured text can land in. [armable] fields have a capture icon. */
enum class CaptureField(val label: String, val armable: Boolean = true) {
    PREFERRED_NAME("Preferred name"),
    GIVEN_NAMES("Given names", armable = false),
    SURNAME("Surname", armable = false),
    PID("FamilySearch PID"),
    SEX("Sex", armable = false),
    LIVING("Living", armable = false),
    BIRTH_DATE("Birth date"),
    BIRTH_PLACE("Birth place"),
    DEATH_DATE("Death date"),
    DEATH_PLACE("Death place"),
    MARRIAGE_DATE("Marriage date"),
    NOTES("Notes");

    val isDate: Boolean get() = this == BIRTH_DATE || this == DEATH_DATE || this == MARRIAGE_DATE
    val isPlace: Boolean get() = this == BIRTH_PLACE || this == DEATH_PLACE

    companion object {
        /** The default person-capture queue, in the order the design specifies. */
        val DEFAULT_PERSON_QUEUE = listOf(PREFERRED_NAME, PID, BIRTH_DATE, BIRTH_PLACE, DEATH_DATE, DEATH_PLACE)
    }
}

enum class FactType { PID, LINK, DATE, PLACE, NAME, SEX, LIVING, FREE_TEXT }

/** One recognised fact and the field it should go to. */
data class CaptureFact(
    val type: FactType,
    val field: CaptureField?,
    val value: String,
    /** The piece of the selection the fact came from, shown in the review card. */
    val source: String,
)

data class CapturedLink(val site: balling.family.descendancytracker.core.model.ExternalSite, val url: String)

data class ParseResult(
    val facts: List<CaptureFact>,
    /** Record URLs; these become external links on the person and never need review. */
    val links: List<CapturedLink>,
    /** Pieces that matched no recogniser. */
    val unclassified: List<String>,
    /** Fields claimed by more than one piece; their facts are shown unticked. */
    val conflicts: Set<CaptureField>,
) {
    val isEmpty: Boolean get() = facts.isEmpty() && links.isEmpty() && unclassified.isEmpty()
}
