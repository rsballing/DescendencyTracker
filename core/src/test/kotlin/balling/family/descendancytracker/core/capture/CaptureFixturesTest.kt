package balling.family.descendancytracker.core.capture

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Runs every case in `capture-fixtures.txt` through [CaptureParser]. */
class CaptureFixturesTest {

    private data class Fixture(val title: String, val armed: CaptureField?, val input: String, val expected: List<String>)

    private fun loadFixtures(): List<Fixture> {
        val text = javaClass.classLoader!!.getResource("capture-fixtures.txt")!!.readText(Charsets.UTF_8)
        val fixtures = ArrayList<Fixture>()
        for (block in text.split(Regex("""(?m)^=== """)).drop(1)) {
            val title = block.substringBefore('\n').trim()
            val body = block.substringAfter('\n')
            val armed = Regex("""(?m)^armed: (\w+)$""").find(body)?.groupValues?.get(1)?.let(CaptureField::valueOf)
            val input = body.substringAfter("input:\n").substringBefore("\nexpect:")
            val expected = body.substringAfter("expect:\n").lines().map { it.trim() }.filter { it.isNotEmpty() && !it.startsWith("#") }
            fixtures += Fixture(title, armed, input, expected)
        }
        return fixtures
    }

    private fun describe(result: ParseResult): List<String> =
        result.facts.map { "${it.field?.name ?: "?"} = ${it.value}" } +
            result.links.map { "link: ${it.site.name} ${it.url}" } +
            result.unclassified.map { "unclassified: $it" } +
            result.conflicts.map { "conflict: ${it.name}" }

    @Test
    fun corpusIsNotEmpty() {
        assertTrue(loadFixtures().size >= 40)
    }

    @Test
    fun everyFixturePasses() {
        val failures = loadFixtures().mapNotNull { fixture ->
            // Multi-line notes are expected as one fact spanning several lines.
            val expected = if (fixture.armed == CaptureField.NOTES && fixture.expected.first().startsWith("NOTES = ")) {
                listOf(fixture.expected.joinToString("\n"))
            } else fixture.expected
            val actual = describe(CaptureParser.parse(fixture.input, fixture.armed))
            if (actual.sorted() == expected.sorted()) null
            else "${fixture.title}\n  expected: ${expected.sorted()}\n  actual:   ${actual.sorted()}"
        }
        assertEquals("Failing fixtures:\n" + failures.joinToString("\n"), 0, failures.size)
    }
}
