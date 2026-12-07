package balling.family.descendancytracker.core.rules

import balling.family.descendancytracker.core.model.FamilyGraph
import balling.family.descendancytracker.core.model.Person
import balling.family.descendancytracker.core.model.ReviewedStatus

class ValidationException(message: String) : IllegalArgumentException(message)

/** Port of the desktop `PersonService` normalise and validate steps, plus automatic precision and name splitting. */
object PersonRules {

    fun normalize(person: Person, now: () -> String): Person {
        val preferred = person.preferredName.trim()
        val split = Names.split(preferred)
        val given = trimToNull(person.givenNames)
        val surname = trimToNull(person.surname)
        val birth = DateText.normalize(person.birthDateText)
        val death = DateText.normalize(person.deathDateText)
        val reviewedOn = trimToNull(person.lastReviewedOn)
            ?: if (person.reviewedStatus != ReviewedStatus.NOT_REVIEWED) now() else null
        return person.copy(
            preferredName = preferred,
            fsPid = trimToNull(person.fsPid)?.let { Pids.parse(it, lenient = true) ?: it.uppercase() },
            // Name splitting fills blank given/surname fields only; typed values are never replaced.
            givenNames = given ?: if (surname == null) split.given else null,
            surname = surname ?: if (given == null) split.surname else null,
            birthDateText = birth,
            birthDatePrecision = DateText.precisionOf(birth),
            birthPlace = trimToNull(person.birthPlace),
            deathDateText = death,
            deathDatePrecision = DateText.precisionOf(death),
            deathPlace = trimToNull(person.deathPlace),
            notes = trimToNull(person.notes),
            lastReviewedOn = reviewedOn,
        )
    }

    /** Throws [ValidationException] with the desktop's messages. [graph] enables the PID uniqueness check. */
    fun validate(person: Person, graph: FamilyGraph? = null) {
        if (person.preferredName.isBlank()) throw ValidationException("Preferred name is required.")
        if (person.isLiving && person.deathDateText != null) throw ValidationException("A living person cannot have a death date.")
        val birthYear = DateText.extractYear(person.birthDateText)
        val deathYear = DateText.extractYear(person.deathDateText)
        if (birthYear != null && deathYear != null && deathYear < birthYear) {
            throw ValidationException("Death year cannot be earlier than birth year.")
        }
        val pid = person.fsPid
        if (pid != null && graph != null) {
            val other = graph.people.firstOrNull { it.fsPid.equals(pid, ignoreCase = true) && it.id != person.id }
            if (other != null) throw ValidationException("PID $pid already belongs to ${other.displayName}.")
        }
    }

    fun trimToNull(value: String?): String? = value?.trim()?.takeIf { it.isNotEmpty() }
}

/** Port of the desktop `RelationshipService` validations, plus the two-parent limit. */
object RelationshipRules {

    /** Why [person] can be given no child, or null. Links already there are left alone. */
    fun noChildrenReason(person: Person): String? =
        if (person.confirmedNoChildren) "${person.displayName} is confirmed to have no children. To add one, first turn that off under Edit, Research." else null

    /** Why [person] can be given no spouse, or null. Links already there are left alone. */
    fun noSpouseReason(person: Person): String? =
        if (person.confirmedNoSpouse) "${person.displayName} is confirmed to have no spouse. To add one, first turn that off under Edit, Research." else null

    fun validateParentChild(graph: FamilyGraph, parentId: Long, childId: Long, childOrder: Int? = null, existingLinkId: Long? = null) {
        if (parentId == childId) throw ValidationException("A person cannot be their own parent.")
        if (graph.person(parentId) == null || graph.person(childId) == null) throw ValidationException("Person not found.")
        if (childOrder != null && childOrder <= 0) throw ValidationException("Child order must be a positive number when provided.")
        val parents = graph.parentLinksOf(childId).filter { it.id != existingLinkId }
        if (parents.any { it.parentId == parentId }) throw ValidationException("That parent-child relationship already exists.")
        graph.person(parentId)?.let(::noChildrenReason)?.let { throw ValidationException(it) }
        if (parents.size >= 2) throw ValidationException("${graph.person(childId)?.displayName} already has two parents.")
        if (graph.isDescendant(childId, parentId)) {
            throw ValidationException("That parent-child relationship would create a cycle in the family tree.")
        }
    }

    fun validateSpouse(graph: FamilyGraph, personId: Long, spouseId: Long, existingLinkId: Long? = null) {
        if (personId == spouseId) throw ValidationException("A person cannot be their own spouse.")
        if (graph.person(personId) == null || graph.person(spouseId) == null) throw ValidationException("Person not found.")
        if (graph.spouseLinksOf(personId).any { it.id != existingLinkId && it.otherId(personId) == spouseId }) {
            throw ValidationException("That spouse relationship already exists.")
        }
        listOf(personId, spouseId).firstNotNullOfOrNull { id -> graph.person(id)?.let(::noSpouseReason) }?.let { throw ValidationException(it) }
    }
}
