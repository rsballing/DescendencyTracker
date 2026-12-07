package balling.family.descendancytracker.core.capture

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CapturePlannerTest {

    private fun plan(
        text: String,
        armed: CaptureField?,
        current: Map<CaptureField, String> = emptyMap(),
        captured: Map<CaptureField, String> = emptyMap(),
    ) = CapturePlanner.plan(CaptureParser.parse(text, armed), armed, current, captured, CaptureField.DEFAULT_PERSON_QUEUE)

    @Test
    fun dateFillsArmedField() {
        val plan = plan("14 June 1904", CaptureField.BIRTH_DATE) as CapturePlan.Fill
        assertEquals(listOf(FieldValue(CaptureField.BIRTH_DATE, "14 Jun 1904")), plan.fills)
    }

    @Test
    fun pidWhileNameArmedFillsPid() {
        val plan = plan("KWJ1-ABC", CaptureField.PREFERRED_NAME) as CapturePlan.Fill
        assertEquals(CaptureField.PID, plan.fills.single().field)
    }

    @Test
    fun nameFillsGivenAndSurnameAlongside() {
        val plan = plan("MARY ANN JONES", CaptureField.PREFERRED_NAME) as CapturePlan.Fill
        assertEquals("Mary Ann Jones", plan.fills.single().value)
        assertTrue(FieldValue(CaptureField.GIVEN_NAMES, "Mary Ann") in plan.attached)
        assertTrue(FieldValue(CaptureField.SURNAME, "Jones") in plan.attached)
    }

    @Test
    fun typedFieldIsNeverOverwrittenSilently() {
        val plan = plan("Birth: 1905", CaptureField.PREFERRED_NAME, current = mapOf(CaptureField.BIRTH_DATE to "abt 1904")) as CapturePlan.Review
        val item = plan.items.single()
        assertEquals("abt 1904", item.oldValue)
        assertFalse(item.ticked)
    }

    @Test
    fun textForTheWaitingFieldReplacesWhatWasTyped() {
        val plan = plan("Anders Hansen", CaptureField.PREFERRED_NAME, current = mapOf(CaptureField.PREFERRED_NAME to "Anders")) as CapturePlan.Fill
        assertEquals("Anders Hansen", plan.fills.single().value)
        assertTrue(FieldValue(CaptureField.SURNAME, "Hansen") in plan.attached)
    }

    @Test
    fun longNamesAreKeptWhole() {
        val long = "Johan Frederik Christian Ludvig Wilhelm von Holstein Rathlou"
        for (text in listOf(long, "Name\n$long", "$long\n1850–1920", "$long 1850–1920", "Maria de los Angeles Garcia y Lopez")) {
            val plan = plan(text, CaptureField.PREFERRED_NAME)
            val name = when (plan) {
                is CapturePlan.Fill -> plan.fills.first { it.field == CaptureField.PREFERRED_NAME }.value
                is CapturePlan.Review -> plan.items.first { it.field == CaptureField.PREFERRED_NAME }.value
                else -> error("$text: $plan")
            }
            assertTrue(text, name == long || name == "Maria de los Angeles Garcia y Lopez")
        }
    }

    @Test
    fun theNameLabelFamilySearchCopiesIsDropped() {
        for (text in listOf("Name Anders Hansen", "Name: Anders Hansen", "NameAnders Hansen", "Name\nAnders Hansen", "name anders hansen")) {
            val plan = plan(text, CaptureField.PREFERRED_NAME) as CapturePlan.Fill
            assertEquals(text, "Anders Hansen", plan.fills.single().value)
            assertTrue(text, FieldValue(CaptureField.GIVEN_NAMES, "Anders") in plan.attached)
            assertTrue(text, FieldValue(CaptureField.SURNAME, "Hansen") in plan.attached)
        }
    }

    @Test
    fun anyShortTextIsANameWhileTheNameIsWaiting() {
        for ((text, given, surname) in listOf(
            Triple("hansen, anders christian", "Anders Christian", "Hansen"),
            Triple("Hansen, Anders", "Anders", "Hansen"),
            Triple("anders hansen", "Anders", "Hansen"),
            Triple("Johan (John) Smith", "Johan (John)", "Smith"),
        )) {
            val plan = plan(text, CaptureField.PREFERRED_NAME) as CapturePlan.Fill
            assertEquals(text, "$given $surname", plan.fills.single().value)
            assertTrue(text, FieldValue(CaptureField.GIVEN_NAMES, given) in plan.attached)
            assertTrue(text, FieldValue(CaptureField.SURNAME, surname) in plan.attached)
        }
    }

    @Test
    fun capturedValueCanBeReplacedWithoutReview() {
        val plan = plan(
            "1905", CaptureField.BIRTH_DATE,
            current = mapOf(CaptureField.BIRTH_DATE to "1904"),
            captured = mapOf(CaptureField.BIRTH_DATE to "1904"),
        )
        assertTrue(plan is CapturePlan.Fill)
    }

    @Test
    fun multiFactTextShowsReviewWithAllTicked() {
        val plan = plan("John Smith · 1850–1920 · KWJ1-ABC", CaptureField.PREFERRED_NAME) as CapturePlan.Review
        assertEquals(
            setOf(CaptureField.PREFERRED_NAME, CaptureField.BIRTH_DATE, CaptureField.DEATH_DATE, CaptureField.PID),
            plan.items.map { it.field }.toSet(),
        )
        assertTrue(plan.items.all { it.ticked })
    }

    @Test
    fun conflictingPiecesAreShownUnticked() {
        val plan = plan("Birth: 1850\nBirth: 1851", null) as CapturePlan.Review
        assertEquals(2, plan.items.size)
        assertTrue(plan.items.none { it.ticked })
    }

    @Test
    fun unlabelledDateGoesToFirstEmptyDateField() {
        val plan = plan("1920", CaptureField.PREFERRED_NAME, current = mapOf(CaptureField.BIRTH_DATE to "1850")) as CapturePlan.Fill
        assertEquals(CaptureField.DEATH_DATE, plan.fills.single().field)
    }

    @Test
    fun freeTextWithNothingWaitingAsksWhere() {
        assertTrue(plan("see the 1880 census for more", null) is CapturePlan.AskWhere)
    }

    @Test
    fun freeTextGoesIntoTheWaitingFieldToBeChecked() {
        val plan = plan("see the 1880 census for more", CaptureField.BIRTH_PLACE) as CapturePlan.Fill
        assertEquals(FieldValue(CaptureField.BIRTH_PLACE, "see the 1880 census for more"), plan.fills.single())
        assertTrue(plan.unsure)
    }

    @Test
    fun oddTextWaitingForAPidGoesInToBeChecked() {
        val plan = plan("Smith", CaptureField.PID) as CapturePlan.Fill
        assertEquals(FieldValue(CaptureField.PID, "Smith"), plan.fills.single())
        assertTrue(plan.unsure)
        val pid = plan("KWJ1-ABC", CaptureField.PID) as CapturePlan.Fill
        assertFalse(pid.unsure)
    }

    @Test
    fun aRecognisedNameIsNotFlagged() {
        assertFalse((plan("Mary Ann Jones", CaptureField.PREFERRED_NAME) as CapturePlan.Fill).unsure)
        assertTrue((plan("mary ann jones", CaptureField.PREFERRED_NAME) as CapturePlan.Fill).unsure)
    }

    @Test
    fun recordUrlOnlyAddsALink() {
        val plan = plan("https://www.findagrave.com/memorial/1/x", CaptureField.BIRTH_DATE) as CapturePlan.Fill
        assertTrue(plan.fills.isEmpty())
        assertEquals(1, plan.links.size)
    }

    @Test
    fun nextEmptySkipsFilledFields() {
        val next = CapturePlanner.nextEmpty(
            CaptureField.DEFAULT_PERSON_QUEUE,
            mapOf(CaptureField.PREFERRED_NAME to "Mary", CaptureField.PID to "KWJ1-ABC"),
        )
        assertEquals(CaptureField.BIRTH_DATE, next)
    }
}
