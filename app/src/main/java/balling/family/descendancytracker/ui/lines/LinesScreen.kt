package balling.family.descendancytracker.ui.lines

import balling.family.descendancytracker.ui.Features
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import balling.family.descendancytracker.core.model.FamilyGraph
import balling.family.descendancytracker.core.model.OrdinanceEntry
import balling.family.descendancytracker.core.model.StatusChoice
import balling.family.descendancytracker.core.model.StewardshipStatus
import balling.family.descendancytracker.core.rules.LineBadge
import balling.family.descendancytracker.core.rules.LineSummary
import balling.family.descendancytracker.core.rules.WorkItem
import balling.family.descendancytracker.data.DerivedViews
import balling.family.descendancytracker.data.FamilyRepository
import balling.family.descendancytracker.ui.LocalAppActions
import balling.family.descendancytracker.ui.Routes
import balling.family.descendancytracker.ui.components.EmptyState
import balling.family.descendancytracker.ui.components.StatusChip
import balling.family.descendancytracker.ui.components.StatusSheet
import balling.family.descendancytracker.ui.theme.LocalDarkTheme
import balling.family.descendancytracker.ui.theme.badgeColor
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class LinesViewModel @Inject constructor(
    private val derived: DerivedViews,
    private val repository: FamilyRepository,
) : ViewModel() {
    val graph = derived.graph
    val lines = derived.graph.map { derived.ancestorLines.lines(it) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    fun summary(graph: FamilyGraph, ancestorId: Long) = graph.person(ancestorId)?.let { derived.ancestorLines.summarize(graph, it) }
    fun workbench(graph: FamilyGraph, ancestorId: Long) = derived.ancestorLines.workbench(graph, ancestorId)

    fun setStatus(item: WorkItem, choice: StatusChoice) = viewModelScope.launch { repository.setStatus(item.personId, item.kind, item.spouseLinkId, choice) }
    fun setStewardship(personId: Long, status: StewardshipStatus) = viewModelScope.launch { repository.setStewardship(personId, status) }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LinesScreen(vm: LinesViewModel = hiltViewModel()) {
    val lines by vm.lines.collectAsStateWithLifecycle()
    val graph by vm.graph.collectAsStateWithLifecycle()
    val actions = LocalAppActions.current
    Scaffold(topBar = { TopAppBar(title = { Text("Ancestor lines") }) }) { padding ->
        when {
            graph.root == null -> EmptyState("No root person", "Set a root person from a person's More menu to see ancestor lines.", Modifier.padding(padding))
            lines.isEmpty() -> EmptyState("No ancestor lines yet", "Add parents for ${graph.root?.displayName} to build lines.", Modifier.padding(padding))
            else -> LazyColumn(Modifier.padding(padding), contentPadding = PaddingValues(16.dp)) {
                item {
                    Text(
                        "Each line is an end-of-line ancestor of ${graph.root?.displayName}, summarised over all their descendants.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(bottom = 8.dp),
                    )
                }
                items(lines, key = { it.ancestor.id }) { line ->
                    LineCard(line) { actions.nav.navigate(Routes.line(line.ancestor.id)) }
                }
            }
        }
    }
}

@Composable
fun BadgeLabel(badge: LineBadge) {
    val color = badgeColor(badge, LocalDarkTheme.current)
    Surface(shape = RoundedCornerShape(8.dp), color = color.copy(alpha = 0.15f), contentColor = color) {
        Text(badge.label, style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp))
    }
}

@Composable
private fun LineCard(line: LineSummary, onClick: () -> Unit) {
    Card(onClick = onClick, modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
        Column(Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(line.ancestor.displayName, style = MaterialTheme.typography.titleMedium)
                    Text(
                        listOfNotNull(line.ancestor.lifeSpan.ifEmpty { null }, "generation ${line.generation}", "${line.descendantCount} descendants").joinToString(" · "),
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
                BadgeLabel(line.badge)
            }
            Spacer(Modifier.size(8.dp))
            Text(
                "Open ${line.open} · Soon ${line.soon} · Blocked ${line.blocked} · Unresolved ${line.unresolved} · Complete ${line.complete}" +
                    (if (line.reserved > 0) " · Reserved ${line.reserved}" else "") +
                    (line.nextOpeningYear?.let { " · next opens $it" } ?: ""),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (Features.STEWARDSHIP && line.ancestor.stewardshipStatus != StewardshipStatus.UNASSIGNED) {
                Text("Stewardship: ${line.ancestor.stewardshipStatus.label}", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
            }
        }
    }
}

/** The line workbench: every descendant of the ancestor in outline order, with status chips per work item. */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun LineWorkbenchScreen(ancestorId: Long, vm: LinesViewModel = hiltViewModel()) {
    val graph by vm.graph.collectAsStateWithLifecycle()
    val actions = LocalAppActions.current
    val summary = remember(graph, ancestorId) { vm.summary(graph, ancestorId) }
    val entries = remember(graph, ancestorId) { vm.workbench(graph, ancestorId) }
    var sheetFor by remember { mutableStateOf<WorkItem?>(null) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Line · ${summary?.ancestor?.displayName.orEmpty()}", maxLines = 1) },
                navigationIcon = { IconButton(onClick = { actions.back() }) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back") } },
            )
        },
    ) { padding ->
        if (summary == null) return@Scaffold
        LazyColumn(Modifier.padding(padding).fillMaxSize()) {
            item {
                Column(Modifier.padding(16.dp)) {
                    BadgeLabel(summary.badge)
                    if (Features.STEWARDSHIP) {
                        Text("Stewardship", style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(top = 8.dp))
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            StewardshipStatus.entries.forEach { status ->
                                balling.family.descendancytracker.ui.components.ChoiceChip(
                                    status.label,
                                    selected = summary.ancestor.stewardshipStatus == status,
                                    onClick = { vm.setStewardship(summary.ancestor.id, status) },
                                )
                            }
                        }
                    }
                }
                HorizontalDivider()
            }
            items(entries, key = { it.person.id }) { entry ->
                Column(Modifier.fillMaxWidth().padding(start = (16 + entry.depth * 16).dp, end = 16.dp, top = 12.dp, bottom = 4.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            entry.person.displayName,
                            style = MaterialTheme.typography.titleSmall,
                            modifier = Modifier.weight(1f),
                        )
                        Text(entry.person.lifeSpan, style = MaterialTheme.typography.bodySmall)
                        Spacer(Modifier.width(4.dp))
                        IconButton(onClick = { actions.openPerson(entry.person.id) }) {
                            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = "Open ${entry.person.displayName}")
                        }
                    }
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        entry.items.forEach { item ->
                            StatusChip(
                                StatusChoice.of(OrdinanceEntry(item.recordedStatus, item.reserved)),
                                label = item.label,
                                compact = true,
                                onClick = { sheetFor = item },
                            )
                        }
                    }
                }
            }
        }
    }
    sheetFor?.let { item ->
        val name = graph.person(item.personId)?.displayName
        StatusSheet(
            item.label, name?.let { "$it · suggested ${StatusChoice.of(item.suggested).label}" },
            StatusChoice.of(OrdinanceEntry(item.recordedStatus, item.reserved)),
            onPick = { vm.setStatus(item, it) }, onDismiss = { sheetFor = null },
        )
    }
}
