package balling.family.descendancytracker.ui.tree

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import balling.family.descendancytracker.core.model.FamilyGraph
import balling.family.descendancytracker.core.model.OrdinanceStatus
import balling.family.descendancytracker.core.model.Person
import balling.family.descendancytracker.data.DerivedViews
import balling.family.descendancytracker.data.FamilyRepository
import balling.family.descendancytracker.ui.LocalAppActions
import balling.family.descendancytracker.ui.LocalTwoPane
import balling.family.descendancytracker.ui.components.AttentionDot
import balling.family.descendancytracker.ui.components.SectionHeader
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class TreeViewModel @Inject constructor(derived: DerivedViews, private val repository: FamilyRepository) : ViewModel() {
    val state = combine(derived.graph, derived.attention) { g, a -> g to a }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), FamilyGraph.EMPTY to emptyMap())

    fun setRoot(id: Long, onDone: () -> Unit) = viewModelScope.launch { repository.setRoot(id); onDone() }
}

private data class TreeLine(val person: Person, val depth: Int, val key: String, val hasMore: Boolean, val expanded: Boolean, val note: String?)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TreeScreen(personId: Long, vm: TreeViewModel = hiltViewModel()) {
    val (graph, attention) = vm.state.collectAsStateWithLifecycle().value
    val actions = LocalAppActions.current
    val twoPane = LocalTwoPane.current
    var tab by rememberSaveable { mutableStateOf(0) }
    var expanded by rememberSaveable { mutableStateOf(setOf<String>()) }
    var collapsed by rememberSaveable { mutableStateOf(setOf<String>()) }
    val person = graph.person(personId)

    // Nodes start expanded for the first two generations; taps toggle them.
    fun isOpen(key: String, depth: Int) = key in expanded || (depth < 2 && key !in collapsed)
    fun toggle(key: String, depth: Int) {
        if (isOpen(key, depth)) { expanded = expanded - key; collapsed = collapsed + key } else { expanded = expanded + key; collapsed = collapsed - key }
    }
    val onSetRoot: (Person) -> Unit = { p -> vm.setRoot(p.id) { actions.message("${p.displayName} is now the root", null, null) } }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Trees · ${person?.displayName.orEmpty()}", maxLines = 1) },
                navigationIcon = { IconButton(onClick = { actions.back() }) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back") } },
            )
        },
    ) { padding ->
        if (person == null) return@Scaffold
        val ancestry = ancestryLines(graph, person, ::isOpen)
        val descendancy = descendancyLines(graph, person, ::isOpen)
        if (twoPane) {
            Row(Modifier.padding(padding).fillMaxSize()) {
                Column(Modifier.weight(1f)) {
                    SectionHeader("Ancestry")
                    TreeList(ancestry, attention, { actions.openPerson(it.id) }, onSetRoot) { toggle(it.key, it.depth) }
                }
                VerticalDivider()
                Column(Modifier.weight(1f)) {
                    SectionHeader("Descendancy")
                    TreeList(descendancy, attention, { actions.openPerson(it.id) }, onSetRoot) { toggle(it.key, it.depth) }
                }
            }
        } else {
            Column(Modifier.padding(padding).fillMaxSize()) {
                PrimaryTabRow(selectedTabIndex = tab) {
                    Tab(selected = tab == 0, onClick = { tab = 0 }, text = { Text("Ancestry") })
                    Tab(selected = tab == 1, onClick = { tab = 1 }, text = { Text("Descendancy") })
                }
                TreeList(if (tab == 0) ancestry else descendancy, attention, { actions.openPerson(it.id) }, onSetRoot) { toggle(it.key, it.depth) }
            }
        }
    }
}

private fun ancestryLines(graph: FamilyGraph, start: Person, isOpen: (String, Int) -> Boolean): List<TreeLine> {
    val lines = ArrayList<TreeLine>()
    fun visit(person: Person, depth: Int, key: String, seen: Set<Long>) {
        val parents = graph.parentsOf(person.id).filter { it.id !in seen }
        val open = isOpen(key, depth)
        lines += TreeLine(person, depth, key, parents.isNotEmpty(), open, null)
        if (open) parents.forEach { visit(it, depth + 1, "$key/${it.id}", seen + it.id) }
    }
    visit(start, 0, "a${start.id}", setOf(start.id))
    return lines
}

private fun descendancyLines(graph: FamilyGraph, start: Person, isOpen: (String, Int) -> Boolean): List<TreeLine> {
    val lines = ArrayList<TreeLine>()
    fun visit(person: Person, depth: Int, key: String, seen: Set<Long>) {
        val children = graph.childrenOf(person.id).filter { it.id !in seen }
        val spouses = graph.spousesOf(person.id).joinToString { it.displayName }.ifEmpty { null }
        val open = isOpen(key, depth)
        lines += TreeLine(person, depth, key, children.isNotEmpty(), open, spouses?.let { "m. $it" })
        if (open) children.forEach { visit(it, depth + 1, "$key/${it.id}", seen + it.id) }
    }
    visit(start, 0, "d${start.id}", setOf(start.id))
    return lines
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun TreeList(
    lines: List<TreeLine>,
    attention: Map<Long, OrdinanceStatus>,
    onOpen: (Person) -> Unit,
    onSetRoot: (Person) -> Unit,
    onToggle: (TreeLine) -> Unit,
) {
    LazyColumn(Modifier.fillMaxSize()) {
        items(lines, key = { it.key }) { line ->
            Row(
                Modifier.fillMaxWidth().heightIn(min = 52.dp)
                    .combinedClickable(onClick = { onOpen(line.person) }, onLongClick = { onSetRoot(line.person) }, onLongClickLabel = "Set as root")
                    .padding(start = (8 + line.depth * 20).dp, end = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (line.hasMore) {
                    IconButton(onClick = { onToggle(line) }) {
                        Icon(
                            if (line.expanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                            contentDescription = if (line.expanded) "Collapse ${line.person.displayName}" else "Expand ${line.person.displayName}",
                        )
                    }
                } else Spacer(Modifier.width(48.dp))
                AttentionDot(attention[line.person.id])
                Spacer(Modifier.size(12.dp))
                Column {
                    Text(line.person.displayName, style = MaterialTheme.typography.bodyLarge)
                    Text(
                        listOfNotNull(line.person.lifeSpan.ifEmpty { null }, line.person.fsPid, line.note).joinToString(" · "),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}
