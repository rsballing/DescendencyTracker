package balling.family.descendancytracker.core.rules

import balling.family.descendancytracker.core.model.FamilyGraph
import balling.family.descendancytracker.core.model.OrdinanceEntry
import balling.family.descendancytracker.core.model.OrdinanceKind
import balling.family.descendancytracker.core.model.OrdinanceStatus
import balling.family.descendancytracker.core.model.ParentChildLink
import balling.family.descendancytracker.core.model.Person
import balling.family.descendancytracker.core.model.PersonOrdinances
import balling.family.descendancytracker.core.model.Sex
import balling.family.descendancytracker.core.model.SpouseLink
import balling.family.descendancytracker.core.model.StatusChoice
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

private const val YEAR = 2026

private fun person(id: Long, name: String, death: String? = null, birth: String? = null, sex: Sex = Sex.UNKNOWN, living: Boolean = false, root: Boolean = false) =
    Person(id = id, preferredName = name, deathDateText = death, birthDateText = birth, sex = sex, isLiving = living, isRoot = root)

/** Ported desktop behaviour of the eligibility service, with the current year fixed. */
class OrdinanceEligibilityTest {
    private val eligibility = OrdinanceEligibility { YEAR }

    private fun suggested(p: Person, graph: FamilyGraph = FamilyGraph(listOf(p), emptyList(), emptyList(), emptyList())) =
        eligibility.buildDashboard(p, graph).first { it.kind == OrdinanceKind.BAPTISM }.suggestedStatus

    @Test
    fun appliesThe110YearBuckets() {
        assertEquals(OrdinanceStatus.OPEN, suggested(person(1, "A", death = "1916")))
        assertEquals(OrdinanceStatus.SOON_1Y, suggested(person(1, "A", death = "1917")))
        assertEquals(OrdinanceStatus.SOON_2Y, suggested(person(1, "A", death = "1918")))
        assertEquals(OrdinanceStatus.SOON_5Y, suggested(person(1, "A", death = "1921")))
        assertEquals(OrdinanceStatus.SOON_10Y, suggested(person(1, "A", death = "1926")))
        assertEquals(OrdinanceStatus.BLOCKED_110, suggested(person(1, "A", death = "1927")))
        assertEquals(OrdinanceStatus.UNKNOWN, suggested(person(1, "A", death = "2030")))
        assertEquals(OrdinanceStatus.UNKNOWN, suggested(person(1, "A")))
        assertEquals(OrdinanceStatus.NOT_APPLICABLE, suggested(person(1, "A", living = true)))
    }

    @Test
    fun completeRecordedStatusWins() {
        val p = person(1, "A", death = "1990")
        val graph = FamilyGraph(listOf(p), emptyList(), emptyList(),
            listOf(PersonOrdinances(1, baptism = OrdinanceEntry(OrdinanceStatus.COMPLETE))))
        assertEquals(OrdinanceStatus.COMPLETE, suggested(p, graph))
    }

    @Test
    fun sealedToParentsNeedsAParent() {
        val p = person(1, "A", death = "1900")
        val row = eligibility.buildDashboard(p, FamilyGraph(listOf(p), emptyList(), emptyList(), emptyList()))
            .first { it.kind == OrdinanceKind.SEALED_TO_PARENTS }
        assertEquals(OrdinanceStatus.UNKNOWN, row.suggestedStatus)
        assertEquals("No parent relationship is recorded.", row.reason)
    }

    @Test
    fun spouseSealingUsesLaterDeathYear() {
        val a = person(1, "A", death = "1900")
        val b = person(2, "B", death = "1920")
        val graph = FamilyGraph(listOf(a, b), emptyList(), listOf(SpouseLink(10, 1, 2)), emptyList())
        val row = eligibility.buildDashboard(a, graph).first { it.kind == OrdinanceKind.SEALED_TO_SPOUSE }
        assertEquals(OrdinanceStatus.SOON_5Y, row.suggestedStatus)
        assertEquals(10L, row.spouseLinkId)
    }
}

class WorkQueueTest {
    @Test
    fun picksMostUrgentOrdinanceAndSortsByBucket() {
        val open = person(1, "Zed", death = "1900")
        val soon = person(2, "Amy", death = "1917")
        val done = person(3, "Bob", death = "1900")
        val complete = OrdinanceEntry(OrdinanceStatus.COMPLETE)
        val graph = FamilyGraph(
            listOf(open, soon, done), emptyList(), emptyList(),
            listOf(PersonOrdinances(3, complete, complete, complete, complete, complete)),
        )
        val rows = WorkQueue(OrdinanceEligibility { YEAR }).build(graph)
        // Bob has every ordinance complete, so he is not in the queue.
        assertEquals(listOf("Zed", "Amy"), rows.map { it.displayName })
        assertEquals(OrdinanceStatus.OPEN, rows[0].bucket)
        assertEquals(OrdinanceKind.BAPTISM, rows[0].kind)
        assertEquals(OrdinanceStatus.SOON_1Y, rows[1].bucket)
    }
}

class RelationshipRulesTest {
    private val a = person(1, "A"); private val b = person(2, "B"); private val c = person(3, "C"); private val d = person(4, "D")
    private val graph = FamilyGraph(listOf(a, b, c, d), listOf(ParentChildLink(1, 1, 2), ParentChildLink(2, 2, 3)), emptyList(), emptyList())

    @Test
    fun rejectsCycles() {
        val e = assertThrows(ValidationException::class.java) { RelationshipRules.validateParentChild(graph, parentId = 3, childId = 1) }
        assertEquals("That parent-child relationship would create a cycle in the family tree.", e.message)
    }

    @Test
    fun rejectsDuplicatesSelfAndThirdParent() {
        assertThrows(ValidationException::class.java) { RelationshipRules.validateParentChild(graph, 1, 2) }
        assertThrows(ValidationException::class.java) { RelationshipRules.validateParentChild(graph, 1, 1) }
        val twoParents = FamilyGraph(listOf(a, b, c, d), listOf(ParentChildLink(1, 1, 3), ParentChildLink(2, 2, 3)), emptyList(), emptyList())
        assertThrows(ValidationException::class.java) { RelationshipRules.validateParentChild(twoParents, 4, 3) }
        RelationshipRules.validateParentChild(graph, 4, 3)
    }

    @Test
    fun confirmedNoneBarsNewChildrenAndSpouses() {
        val x = a.copy(confirmedNoChildren = true, confirmedNoSpouse = true)
        val g = FamilyGraph(listOf(x, b, c, d), emptyList(), emptyList(), emptyList())
        assertThrows(ValidationException::class.java) { RelationshipRules.validateParentChild(g, parentId = 1, childId = 2) }
        // From either side.
        assertThrows(ValidationException::class.java) { RelationshipRules.validateSpouse(g, 1, 2) }
        assertThrows(ValidationException::class.java) { RelationshipRules.validateSpouse(g, 2, 1) }
        // Parents can still be added.
        RelationshipRules.validateParentChild(g, parentId = 2, childId = 1)
        RelationshipRules.validateSpouse(g, 2, 3)
    }

    @Test
    fun rejectsDuplicateSpouse() {
        val g = FamilyGraph(listOf(a, d), emptyList(), listOf(SpouseLink(1, 1, 4)), emptyList())
        assertThrows(ValidationException::class.java) { RelationshipRules.validateSpouse(g, 4, 1) }
    }
}

class PersonRulesTest {
    @Test
    fun normalizesDatesPrecisionPidAndSplitsName() {
        val p = PersonRules.normalize(Person(preferredName = " Mary Ann Jones ", birthDateText = "June 14, 1904", fsPid = "kwj1 abc")) { "now" }
        assertEquals("Mary Ann Jones", p.preferredName)
        assertEquals("Mary Ann", p.givenNames)
        assertEquals("Jones", p.surname)
        assertEquals("14 Jun 1904", p.birthDateText)
        assertEquals(balling.family.descendancytracker.core.model.DatePrecision.EXACT, p.birthDatePrecision)
        assertEquals("KWJ1-ABC", p.fsPid)
    }

    @Test
    fun keepsTypedNameParts() {
        val p = PersonRules.normalize(Person(preferredName = "Polly Jones", givenNames = "Mary Ann")) { "now" }
        assertEquals("Mary Ann", p.givenNames)
        assertEquals(null, p.surname)
    }

    @Test
    fun validatesLikeDesktop() {
        assertThrows(ValidationException::class.java) { PersonRules.validate(Person(preferredName = "")) }
        assertThrows(ValidationException::class.java) { PersonRules.validate(Person(preferredName = "A", isLiving = true, deathDateText = "1900")) }
        assertThrows(ValidationException::class.java) { PersonRules.validate(Person(preferredName = "A", birthDateText = "1900", deathDateText = "1850")) }
        val graph = FamilyGraph(listOf(Person(id = 1, preferredName = "B", fsPid = "KWJ1-ABC")), emptyList(), emptyList(), emptyList())
        assertThrows(ValidationException::class.java) { PersonRules.validate(Person(id = 2, preferredName = "A", fsPid = "KWJ1-ABC"), graph) }
    }
}

class KinshipTest {
    private val root = person(1, "Me", root = true)
    private val dad = person(2, "Dad", sex = Sex.MALE)
    private val grandma = person(3, "Grandma", sex = Sex.FEMALE)
    private val greatGrandpa = person(4, "GGpa", sex = Sex.MALE)
    private val aunt = person(5, "Aunt", sex = Sex.FEMALE)
    private val cousin = person(6, "Cousin")
    private val cousinChild = person(7, "Cousin child")
    private val wife = person(8, "Wife", sex = Sex.FEMALE)
    private val uncleByMarriage = person(9, "Uncle-in-law", sex = Sex.MALE)
    private val graph = FamilyGraph(
        listOf(root, dad, grandma, greatGrandpa, aunt, cousin, cousinChild, wife, uncleByMarriage),
        listOf(
            ParentChildLink(1, 2, 1), ParentChildLink(2, 3, 2), ParentChildLink(3, 4, 3),
            ParentChildLink(4, 3, 5), ParentChildLink(5, 5, 6), ParentChildLink(6, 6, 7),
        ),
        listOf(SpouseLink(1, 1, 8), SpouseLink(2, 5, 9)),
        emptyList(),
    )

    @Test
    fun describesRelationships() {
        assertEquals("Root person", Kinship.describe(graph, 1))
        assertEquals("Father", Kinship.describe(graph, 2))
        assertEquals("Grandmother", Kinship.describe(graph, 3))
        assertEquals("Great-grandfather", Kinship.describe(graph, 4))
        assertEquals("Aunt", Kinship.describe(graph, 5))
        assertEquals("1st cousin", Kinship.describe(graph, 6))
        assertEquals("1st cousin 1× removed", Kinship.describe(graph, 7))
        assertEquals("Wife", Kinship.describe(graph, 8))
        assertEquals("Spouse of Aunt (Aunt)", Kinship.describe(graph, 9))
    }
}

class AncestorLinesTest {
    @Test
    fun summarisesEndOfLineAncestors() {
        val root = person(1, "Me", root = true, living = true)
        val dad = person(2, "Dad", death = "1990")
        val gpa = person(3, "Grandpa", death = "1900")
        val graph = FamilyGraph(listOf(root, dad, gpa), listOf(ParentChildLink(1, 2, 1), ParentChildLink(2, 3, 2)), emptyList(), emptyList())
        val lines = AncestorLines(OrdinanceEligibility { YEAR }).lines(graph)
        assertEquals(1, lines.size)
        val line = lines.single()
        assertEquals("Grandpa", line.ancestor.displayName)
        assertEquals(2, line.generation)
        assertEquals(LineBadge.OPEN_NOW, line.badge)
        assertTrue(line.open > 0)
        assertTrue(line.blocked > 0)
    }

    @Test
    fun reservedChoiceRoundTrips() {
        val entry = StatusChoice.RESERVED.toEntry()
        assertEquals(OrdinanceStatus.OPEN, entry.status)
        assertTrue(entry.reserved)
        assertEquals(StatusChoice.RESERVED, StatusChoice.of(entry))
        assertFalse(StatusChoice.OPEN.toEntry().reserved)
        assertEquals(StatusChoice.SOON_10Y, StatusChoice.forShortcut('0'))
    }
}
