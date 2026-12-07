package balling.family.descendancytracker.ui.people

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.AccountTree
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import balling.family.descendancytracker.core.model.FamilyGraph
import balling.family.descendancytracker.core.model.OrdinanceStatus
import balling.family.descendancytracker.core.model.Person
import balling.family.descendancytracker.core.model.Sex
import balling.family.descendancytracker.core.rules.PeopleFilter
import balling.family.descendancytracker.core.rules.PeopleFilters
import balling.family.descendancytracker.ui.theme.DescendancyTrackerTheme
import balling.family.descendancytracker.data.ThemePalette
import balling.family.descendancytracker.ui.selectedTabColors

/** The two records in the reference screenshot. */
object PeoplePreviewData {
    val twoPeople: PeopleUiState = state(
        listOf(
            Person(id = 1, preferredName = "Riley Balling", surname = "Balling", fsPid = "KWHG-QQ6", isLiving = true, isRoot = true),
            Person(id = 2, preferredName = "Milly Kate Balling", surname = "Balling"),
        ),
        recent = listOf(1),
    )

    /** A larger made-up family for layout only: names, dates and statuses are sample values. */
    val populated: PeopleUiState = run {
        val names = listOf(
            "Riley Balling" to "1988", "Milly Kate Balling" to null, "Hans Christian Balling" to "1823–1893",
            "Anna Sophie Jensen" to "1829–1901", "Peder Andersen" to "1851–1920", "Karen Marie Andersen" to "1856–1932",
            "Lars Christensen" to "1802–1870", "Maren Christensen" to "1808–1881", "Ole Dahl" to "1840–1899",
            "Ingrid Dahl" to "1845–1910", "Erik Eriksen" to "1866–1944", "Johanne Frederiksen" to "1870–1951",
            "Niels Hansen" to "1798–1860", "Mette Hansen" to "1801–1866", "Jens Jensen" to "1833–1907",
            "Kirsten Larsen" to "1838–1915", "Søren Madsen" to "1860–1938", "Ane Nielsen" to "1863–1940",
            "Christen Olsen" to "1815–1880", "Else Pedersen" to "1819–1889", "Rasmus Rasmussen" to "1877–1955",
            "Sidsel Sørensen" to "1880–1962", "Thomas Thomsen" to "1890–1971", "Inger Vestergaard" to "1893–1978",
        )
        val people = names.mapIndexed { i, (name, span) ->
            val years = span?.split("–")
            Person(
                id = i + 1L, preferredName = name, surname = name.substringAfterLast(' '),
                sex = if (i % 2 == 0) Sex.MALE else Sex.FEMALE,
                birthDateText = years?.getOrNull(0), deathDateText = years?.getOrNull(1),
                isLiving = i == 0, isRoot = i == 0,
                fsPid = if (i % 3 == 1) null else "K${(1000 + i * 37).toString(36).uppercase()}-${(2000 + i * 53).toString(36).uppercase()}",
            )
        }
        state(
            people,
            recent = listOf(4, 3, 9),
            pinned = listOf(5),
            attention = mapOf(3L to OrdinanceStatus.OPEN, 4L to OrdinanceStatus.OPEN, 13L to OrdinanceStatus.OPEN, 7L to OrdinanceStatus.SOON_1Y),
        )
    }

    fun state(
        people: List<Person>,
        recent: List<Long> = emptyList(),
        pinned: List<Long> = emptyList(),
        attention: Map<Long, OrdinanceStatus> = emptyMap(),
        filters: Set<PeopleFilter> = emptySet(),
        query: String = "",
    ): PeopleUiState {
        val graph = FamilyGraph(people, emptyList(), emptyList(), emptyList())
        return PeopleUiState(
            graph = graph,
            people = PeopleFilters.apply(graph, filters, query),
            pinned = pinned.mapNotNull(graph::person),
            recent = recent.mapNotNull(graph::person),
            attention = attention,
            query = query,
            filters = filters,
        )
    }
}

/** The People screen inside a stand-in for the app's bottom tabs, as it appears on a phone. */
@Composable
fun PeoplePreviewFrame(state: PeopleUiState, dark: Boolean = false, palette: ThemePalette = ThemePalette.ULTRAMARINE) {
    DescendancyTrackerTheme(darkTheme = dark, palette = palette) {
        Scaffold(
            bottomBar = {
                NavigationBar {
                    NavigationBarItem(colors = selectedTabColors(), selected = true, onClick = {}, icon = { Icon(Icons.Filled.People, null) }, label = { Text("People") })
                    NavigationBarItem(selected = false, onClick = {}, icon = { Icon(Icons.AutoMirrored.Filled.List, null) }, label = { Text("Work Queue") })
                    NavigationBarItem(selected = false, onClick = {}, icon = { Icon(Icons.Filled.AccountTree, null) }, label = { Text("Lines") })
                    NavigationBarItem(selected = false, onClick = {}, icon = { Icon(Icons.Filled.Search, null) }, label = { Text("Search") })
                }
            },
        ) { padding ->
            Box(Modifier.padding(padding)) {
                PeopleContent(state, onOpen = {}, onSettings = {}, onAdd = {}, onQuery = {}, onFilter = {}, onSetRoot = {})
            }
        }
    }
}

@Preview(name = "Two people", widthDp = 403, heightDp = 897)
@Composable
private fun TwoPeoplePreview() = PeoplePreviewFrame(PeoplePreviewData.twoPeople)

@Preview(name = "Populated", widthDp = 403, heightDp = 897)
@Composable
private fun PopulatedPreview() = PeoplePreviewFrame(PeoplePreviewData.populated)

@Preview(name = "Populated · dark", widthDp = 403, heightDp = 897)
@Composable
private fun PopulatedDarkPreview() = PeoplePreviewFrame(PeoplePreviewData.populated, dark = true)

@Preview(name = "Two people · large text", widthDp = 403, heightDp = 897, fontScale = 1.6f)
@Composable
private fun LargeTextPreview() = PeoplePreviewFrame(PeoplePreviewData.twoPeople)

@Preview(name = "Blackberry", widthDp = 403, heightDp = 897)
@Composable
private fun BlackberryPreview() = PeoplePreviewFrame(PeoplePreviewData.populated, palette = ThemePalette.BLACKBERRY)

@Preview(name = "Canyon", widthDp = 403, heightDp = 897)
@Composable
private fun CanyonPreview() = PeoplePreviewFrame(PeoplePreviewData.populated, palette = ThemePalette.CANYON)

@Preview(name = "Midnight", widthDp = 403, heightDp = 897)
@Composable
private fun MidnightPreview() = PeoplePreviewFrame(PeoplePreviewData.populated, palette = ThemePalette.MIDNIGHT)
