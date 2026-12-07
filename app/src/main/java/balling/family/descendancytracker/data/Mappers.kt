package balling.family.descendancytracker.data

import balling.family.descendancytracker.core.model.ChildrenListed
import balling.family.descendancytracker.core.model.DatePrecision
import balling.family.descendancytracker.core.model.ExternalLink
import balling.family.descendancytracker.core.model.ExternalSite
import balling.family.descendancytracker.core.model.OrdinanceEntry
import balling.family.descendancytracker.core.model.OrdinanceStatus
import balling.family.descendancytracker.core.model.ParentChildLink
import balling.family.descendancytracker.core.model.Person
import balling.family.descendancytracker.core.model.PersonOrdinances
import balling.family.descendancytracker.core.model.ReviewedStatus
import balling.family.descendancytracker.core.model.Sex
import balling.family.descendancytracker.core.model.SpouseLink
import balling.family.descendancytracker.core.model.StewardshipStatus
import balling.family.descendancytracker.core.model.enumOrDefault
import balling.family.descendancytracker.data.db.ExternalLinkEntity
import balling.family.descendancytracker.data.db.OrdinanceEntity
import balling.family.descendancytracker.data.db.ParentChildLinkEntity
import balling.family.descendancytracker.data.db.PersonEntity
import balling.family.descendancytracker.data.db.SpouseLinkEntity

private fun status(value: String?) = enumOrDefault(value, OrdinanceStatus.UNKNOWN)

fun PersonEntity.toModel() = Person(
    id = personId,
    stableUuid = stableUuid,
    fsPid = fsPid,
    preferredName = preferredName,
    givenNames = givenNames,
    surname = surname,
    sex = enumOrDefault(sex, Sex.UNKNOWN),
    isLiving = isLiving,
    birthDateText = birthDateText,
    birthDatePrecision = enumOrDefault(birthDatePrecision, DatePrecision.UNKNOWN),
    birthPlace = birthPlace,
    deathDateText = deathDateText,
    deathDatePrecision = enumOrDefault(deathDatePrecision, DatePrecision.UNKNOWN),
    deathPlace = deathPlace,
    reviewedStatus = enumOrDefault(reviewedStatus, ReviewedStatus.NOT_REVIEWED),
    lastReviewedOn = lastReviewedOn,
    stewardshipStatus = enumOrDefault(stewardshipStatus, StewardshipStatus.UNASSIGNED),
    notes = notes,
    isRoot = isRoot,
    confirmedNoChildren = confirmedNoChildren,
    confirmedNoSpouse = confirmedNoSpouse,
    nonBloodRelative = nonBloodRelative,
    noMoreFindable = noMoreFindable,
    childrenListed = enumOrDefault(childrenListed, ChildrenListed.UNKNOWN),
    createdAt = createdAt,
)

/** Copies the editable fields of [person] onto this row, keeping identity and sync metadata. */
fun PersonEntity.withModel(person: Person) = copy(
    fsPid = person.fsPid,
    preferredName = person.preferredName,
    givenNames = person.givenNames,
    surname = person.surname,
    sex = person.sex.name,
    isLiving = person.isLiving,
    birthDateText = person.birthDateText,
    deathDateText = person.deathDateText,
    birthDatePrecision = person.birthDatePrecision.name,
    deathDatePrecision = person.deathDatePrecision.name,
    reviewedStatus = person.reviewedStatus.name,
    lastReviewedOn = person.lastReviewedOn,
    stewardshipStatus = person.stewardshipStatus.name,
    notes = person.notes,
    birthPlace = person.birthPlace,
    deathPlace = person.deathPlace,
    confirmedNoChildren = person.confirmedNoChildren,
    confirmedNoSpouse = person.confirmedNoSpouse,
    nonBloodRelative = person.nonBloodRelative,
    noMoreFindable = person.noMoreFindable,
    childrenListed = person.childrenListed.name,
)

fun newPersonEntity(person: Person, uuid: String, now: String, device: String) = PersonEntity(
    stableUuid = uuid, fsPid = null, preferredName = "", givenNames = null, surname = null, sex = Sex.UNKNOWN.name,
    isLiving = false, birthDateText = null, deathDateText = null, birthDatePrecision = DatePrecision.UNKNOWN.name,
    deathDatePrecision = DatePrecision.UNKNOWN.name, reviewedStatus = ReviewedStatus.NOT_REVIEWED.name, lastReviewedOn = null,
    stewardshipStatus = StewardshipStatus.UNASSIGNED.name, notes = null, isRoot = false, isDeleted = false, createdAt = now,
    updatedAt = now, deletedAt = null, version = 1, syncStatus = "LOCAL_ONLY", lastSyncedAt = null,
    lastModifiedByDevice = device, birthPlace = null, deathPlace = null, confirmedNoChildren = false,
    confirmedNoSpouse = false, nonBloodRelative = false, noMoreFindable = false,
).withModel(person)

fun OrdinanceEntity.toModel() = PersonOrdinances(
    personId = personId,
    baptism = OrdinanceEntry(status(baptismStatus), baptismReserved),
    confirmation = OrdinanceEntry(status(confirmationStatus), confirmationReserved),
    initiatory = OrdinanceEntry(status(initiatoryStatus), initiatoryReserved),
    endowment = OrdinanceEntry(status(endowmentStatus), endowmentReserved),
    sealedToParents = OrdinanceEntry(status(sealedToParentsStatus), sealedToParentsReserved),
    notes = ordinanceNotes,
)

fun PersonOrdinances.toEntity(previous: OrdinanceEntity?, now: String, device: String) = OrdinanceEntity(
    personId = personId,
    baptismStatus = baptism.status.name,
    confirmationStatus = confirmation.status.name,
    initiatoryStatus = initiatory.status.name,
    endowmentStatus = endowment.status.name,
    sealedToParentsStatus = sealedToParents.status.name,
    ordinanceNotes = notes?.trim()?.ifEmpty { null },
    updatedAt = now,
    version = (previous?.version ?: 0) + 1,
    syncStatus = previous?.syncStatus ?: "LOCAL_ONLY",
    lastSyncedAt = previous?.lastSyncedAt,
    lastModifiedByDevice = device,
    baptismReserved = baptism.reserved,
    confirmationReserved = confirmation.reserved,
    initiatoryReserved = initiatory.reserved,
    endowmentReserved = endowment.reserved,
    sealedToParentsReserved = sealedToParents.reserved,
)

fun ParentChildLinkEntity.toModel() = ParentChildLink(linkId, parentPersonId, childPersonId, childOrder, notes)

fun SpouseLinkEntity.toModel() = SpouseLink(
    id = spouseLinkId,
    personAId = personAId,
    personBId = personBId,
    marriageDateText = marriageDateText,
    marriageNotes = marriageNotes,
    sealing = OrdinanceEntry(status(sealingToSpouseStatus), sealingReserved),
    sealingStatusDate = sealingStatusDate,
    sealingNotes = sealingNotes,
)

fun ExternalLinkEntity.toModel() = ExternalLink(externalLinkId, personId, enumOrDefault(site, ExternalSite.OTHER), value)
