package balling.family.descendancytracker.ui.editor

import balling.family.descendancytracker.core.model.ChildrenListed
import balling.family.descendancytracker.core.capture.CaptureField
import balling.family.descendancytracker.core.model.ExternalSite
import balling.family.descendancytracker.core.model.Person
import balling.family.descendancytracker.core.model.PersonOrdinances
import balling.family.descendancytracker.core.model.ReviewedStatus
import balling.family.descendancytracker.core.model.Sex
import balling.family.descendancytracker.core.model.StewardshipStatus

data class PendingLink(val id: Long?, val site: ExternalSite, val value: String)

data class EditorForm(
    val personId: Long = 0,
    val stableUuid: String = "",
    val isRoot: Boolean = false,
    val preferredName: String = "",
    val givenNames: String = "",
    val surname: String = "",
    val fsPid: String = "",
    val sex: Sex = Sex.UNKNOWN,
    val isLiving: Boolean = false,
    val birthDate: String = "",
    val birthPlace: String = "",
    val deathDate: String = "",
    val deathPlace: String = "",
    val marriageDate: String = "",
    val notes: String = "",
    val reviewedStatus: ReviewedStatus = ReviewedStatus.NOT_REVIEWED,
    val lastReviewedOn: String? = null,
    val stewardship: StewardshipStatus = StewardshipStatus.UNASSIGNED,
    val confirmedNoChildren: Boolean = false,
    val confirmedNoSpouse: Boolean = false,
    val nonBloodRelative: Boolean = false,
    val noMoreFindable: Boolean = false,
    val childrenListed: ChildrenListed = ChildrenListed.UNKNOWN,
    val ordinances: PersonOrdinances = PersonOrdinances(0),
    val links: List<PendingLink> = emptyList(),
) {
    fun get(field: CaptureField): String = when (field) {
        CaptureField.PREFERRED_NAME -> preferredName
        CaptureField.GIVEN_NAMES -> givenNames
        CaptureField.SURNAME -> surname
        CaptureField.PID -> fsPid
        CaptureField.SEX -> if (sex == Sex.UNKNOWN) "" else sex.name
        CaptureField.LIVING -> if (isLiving) "true" else ""
        CaptureField.BIRTH_DATE -> birthDate
        CaptureField.BIRTH_PLACE -> birthPlace
        CaptureField.DEATH_DATE -> deathDate
        CaptureField.DEATH_PLACE -> deathPlace
        CaptureField.MARRIAGE_DATE -> marriageDate
        CaptureField.NOTES -> notes
    }

    fun with(field: CaptureField, value: String): EditorForm = when (field) {
        CaptureField.PREFERRED_NAME -> copy(preferredName = value)
        CaptureField.GIVEN_NAMES -> copy(givenNames = value)
        CaptureField.SURNAME -> copy(surname = value)
        CaptureField.PID -> copy(fsPid = value)
        CaptureField.SEX -> copy(sex = Sex.entries.firstOrNull { it.name == value } ?: Sex.UNKNOWN)
        CaptureField.LIVING -> copy(isLiving = value == "true", deathDate = if (value == "true") "" else deathDate)
        CaptureField.BIRTH_DATE -> copy(birthDate = value)
        CaptureField.BIRTH_PLACE -> copy(birthPlace = value)
        CaptureField.DEATH_DATE -> copy(deathDate = value, isLiving = if (value.isNotBlank()) false else isLiving)
        CaptureField.DEATH_PLACE -> copy(deathPlace = value)
        CaptureField.MARRIAGE_DATE -> copy(marriageDate = value)
        CaptureField.NOTES -> copy(notes = value)
    }

    /** True when nothing has been entered: such a form is never kept or saved. */
    fun isBlank(): Boolean = this == EditorForm(personId = personId, stableUuid = stableUuid, ordinances = PersonOrdinances(ordinances.personId))

    fun captureValues(): Map<CaptureField, String> = CaptureField.entries.associateWith { get(it) }.filterValues { it.isNotEmpty() }

    fun toPerson() = Person(
        id = personId, stableUuid = stableUuid, fsPid = fsPid, preferredName = preferredName, givenNames = givenNames,
        surname = surname, sex = sex, isLiving = isLiving, birthDateText = birthDate, birthPlace = birthPlace,
        deathDateText = deathDate, deathPlace = deathPlace, reviewedStatus = reviewedStatus, lastReviewedOn = lastReviewedOn,
        stewardshipStatus = stewardship, notes = notes, isRoot = isRoot, confirmedNoChildren = confirmedNoChildren,
        confirmedNoSpouse = confirmedNoSpouse, nonBloodRelative = nonBloodRelative, noMoreFindable = noMoreFindable,
        childrenListed = childrenListed,
    )

    companion object {
        fun from(person: Person, ordinances: PersonOrdinances, links: List<PendingLink>) = EditorForm(
            personId = person.id, stableUuid = person.stableUuid, isRoot = person.isRoot, preferredName = person.preferredName,
            givenNames = person.givenNames.orEmpty(), surname = person.surname.orEmpty(), fsPid = person.fsPid.orEmpty(),
            sex = person.sex, isLiving = person.isLiving, birthDate = person.birthDateText.orEmpty(),
            birthPlace = person.birthPlace.orEmpty(), deathDate = person.deathDateText.orEmpty(),
            deathPlace = person.deathPlace.orEmpty(), notes = person.notes.orEmpty(), reviewedStatus = person.reviewedStatus,
            lastReviewedOn = person.lastReviewedOn, stewardship = person.stewardshipStatus,
            confirmedNoChildren = person.confirmedNoChildren, confirmedNoSpouse = person.confirmedNoSpouse,
            nonBloodRelative = person.nonBloodRelative, noMoreFindable = person.noMoreFindable,
            childrenListed = person.childrenListed,
            ordinances = ordinances, links = links,
        )
    }
}
