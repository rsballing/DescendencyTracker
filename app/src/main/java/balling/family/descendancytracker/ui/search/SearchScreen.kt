package balling.family.descendancytracker.ui.search

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import balling.family.descendancytracker.core.rules.PeopleFilters
import balling.family.descendancytracker.data.DerivedViews
import balling.family.descendancytracker.data.FamilyRepository
import balling.family.descendancytracker.data.ThemeMode
import balling.family.descendancytracker.data.UserPrefs
import balling.family.descendancytracker.ui.LocalAppActions
import balling.family.descendancytracker.ui.Routes
import balling.family.descendancytracker.ui.components.PersonRow
import balling.family.descendancytracker.ui.components.SectionHeader
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class SearchViewModel @Inject constructor(
    derived: DerivedViews,
    private val repository: FamilyRepository,
    private val prefs: UserPrefs,
) : ViewModel() {
    val graph = derived.graph
    val attention = derived.attention
    fun setRoot(id: Long) = viewModelScope.launch { repository.setRoot(id) }
    fun togglePin(id: Long) = viewModelScope.launch { prefs.togglePinned(id) }
    fun setTheme(mode: ThemeMode) = viewModelScope.launch { prefs.setTheme(mode) }
}

private data class PaletteAction(val label: String, val keywords: String, val run: () -> Unit)

/** One box over people and actions, like the desktop command palette (Ctrl+K). */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SearchScreen(vm: SearchViewModel = hiltViewModel()) {
    val graph by vm.graph.collectAsStateWithLifecycle()
    val attention by vm.attention.collectAsStateWithLifecycle()
    val actions = LocalAppActions.current
    var query by rememberSaveable { mutableStateOf("") }
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { runCatching { focus.requestFocus() } }

    val people = remember(graph, query) { if (query.isBlank()) emptyList() else graph.people.filter { PeopleFilters.matches(it, query) }.take(40) }
    val top = people.firstOrNull()
    val paletteActions = buildList {
        add(PaletteAction("Add person", "new create person add", { actions.nav.navigate(Routes.editor()) }))
        add(PaletteAction("Open work queue", "queue work ordinances ready", { actions.nav.navigate(Routes.QUEUE) }))
        add(PaletteAction("Open ancestor lines", "lines ancestors workbench", { actions.nav.navigate(Routes.LINES) }))
        add(PaletteAction("Stats and achievements", "stats statistics achievements progress month year", { actions.nav.navigate(Routes.STATS) }))
        add(PaletteAction("Export or import backup", "backup export import sqlite file settings", { actions.nav.navigate(Routes.SETTINGS) }))
        add(PaletteAction("Settings", "settings theme capture options", { actions.nav.navigate(Routes.SETTINGS) }))
        add(PaletteAction("Dark theme", "dark theme night", { vm.setTheme(ThemeMode.DARK) }))
        add(PaletteAction("Light theme", "light theme day", { vm.setTheme(ThemeMode.LIGHT) }))
        add(PaletteAction("Follow system theme", "system theme auto", { vm.setTheme(ThemeMode.SYSTEM) }))
        graph.root?.let { root -> add(PaletteAction("Trees for ${root.displayName}", "tree trees ancestry descendancy pedigree", { actions.nav.navigate(Routes.tree(root.id)) })) }
        top?.let { p ->
            add(PaletteAction("Set ${p.displayName} as root", "root set", { vm.setRoot(p.id); actions.message("${p.displayName} is now the root", null, null) }))
            add(PaletteAction("Pin or unpin ${p.displayName}", "pin unpin", { vm.togglePin(p.id) }))
            add(PaletteAction("Trees for ${p.displayName}", "tree trees ancestry descendancy", { actions.nav.navigate(Routes.tree(p.id)) }))
        }
    }
    val words = query.lowercase().split(' ').filter { it.isNotBlank() }
    val matchingActions = if (words.isEmpty()) paletteActions.take(5) else paletteActions.filter { a ->
        words.any { w -> w in a.keywords || a.label.lowercase().contains(w) }
    }

    Scaffold(topBar = { TopAppBar(title = { Text("Search") }) }) { padding ->
        Column(Modifier.padding(padding).fillMaxSize()) {
            OutlinedTextField(
                value = query, onValueChange = { query = it },
                placeholder = { Text("People and actions") },
                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp).focusRequester(focus),
            )
            LazyColumn {
                if (matchingActions.isNotEmpty()) item { SectionHeader("Actions") }
                items(matchingActions, key = { "a" + it.label }) { action ->
                    Row(
                        Modifier.fillMaxWidth().heightIn(min = 48.dp).clickable { action.run() }.padding(horizontal = 16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(Icons.Filled.Bolt, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.width(12.dp))
                        Text(action.label)
                    }
                }
                if (people.isNotEmpty()) item { SectionHeader("People") }
                items(people, key = { it.id }) { person ->
                    PersonRow(person, attention = attention[person.id], onClick = { actions.openPerson(person.id) })
                    HorizontalDivider()
                }
            }
        }
    }
}

