package balling.family.descendancytracker.ui.queue

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.VerticalDivider
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import balling.family.descendancytracker.core.model.FamilyGraph
import balling.family.descendancytracker.core.model.OrdinanceKind
import balling.family.descendancytracker.core.model.OrdinanceStatus
import balling.family.descendancytracker.core.model.StatusChoice
import balling.family.descendancytracker.core.rules.WorkQueue
import balling.family.descendancytracker.core.rules.WorkQueueRow
import balling.family.descendancytracker.data.DerivedViews
import balling.family.descendancytracker.data.FamilyRepository
import balling.family.descendancytracker.ui.LocalAppActions
import balling.family.descendancytracker.ui.LocalTwoPane
import balling.family.descendancytracker.ui.components.EmptyState
import balling.family.descendancytracker.ui.components.StatusChip
import balling.family.descendancytracker.ui.components.StatusSheet
import balling.family.descendancytracker.ui.person.PersonScreen
import balling.family.descendancytracker.ui.theme.LocalDarkTheme
import balling.family.descendancytracker.ui.theme.statusColor
import balling.family.descendancytracker.ui.components.ReadyBadge
import balling.family.descendancytracker.ui.components.ChoiceChip
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

/** Desktop queue filters: Open/Soon only, or one bucket. */
sealed interface QueueFilter {
    data object All : QueueFilter
    data object Actionable : QueueFilter
    data class Bucket(val status: OrdinanceStatus) : QueueFilter
}

data class QueueUiState(val rows: List<WorkQueueRow> = emptyList(), val total: Int = 0, val graph: FamilyGraph = FamilyGraph.EMPTY)

@HiltViewModel
class WorkQueueViewModel @Inject constructor(
    derived: DerivedViews,
    private val repository: FamilyRepository,
) : ViewModel() {
    val filter = MutableStateFlow<QueueFilter>(QueueFilter.All)
    val query = MutableStateFlow("")

    val state = combine(derived.workQueue, derived.graph, filter, query) { rows, graph, f, q ->
        val filtered = rows.filter { row ->
            when (f) {
                QueueFilter.All -> true
                QueueFilter.Actionable -> WorkQueue.isActionable(row.bucket)
                is QueueFilter.Bucket -> row.bucket == f.status
            } && (q.isBlank() || listOfNotNull(row.displayName, row.fsPid, row.triggerLabel).any { it.contains(q.trim(), ignoreCase = true) })
        }
        QueueUiState(filtered, rows.size, graph)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), QueueUiState())

    fun setStatus(row: WorkQueueRow, choice: StatusChoice) = viewModelScope.launch {
        repository.setStatus(row.personId, row.kind, row.spouseLinkId, choice)
    }

    /** The recorded status before a swipe, so Undo can restore it. */
    fun recorded(row: WorkQueueRow): StatusChoice {
        val graph = state.value.graph
        val entry = if (row.kind == OrdinanceKind.SEALED_TO_SPOUSE) graph.spouseLinksOf(row.personId).firstOrNull { it.id == row.spouseLinkId }?.sealing
        else graph.ordinances(row.personId)[row.kind]
        return entry?.choice ?: StatusChoice.UNKNOWN
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WorkQueueScreen(vm: WorkQueueViewModel = hiltViewModel()) {
    val state by vm.state.collectAsStateWithLifecycle()
    val filter by vm.filter.collectAsStateWithLifecycle()
    val query by vm.query.collectAsStateWithLifecycle()
    val actions = LocalAppActions.current
    val twoPane = LocalTwoPane.current
    var sheetFor by remember { mutableStateOf<WorkQueueRow?>(null) }
    var selected by rememberSaveable { mutableStateOf<Long?>(null) }

    val markComplete: (WorkQueueRow) -> Unit = { row ->
        val before = vm.recorded(row)
        vm.setStatus(row, StatusChoice.COMPLETE)
        actions.message("${row.triggerLabel} complete for ${row.displayName}", "Undo") { vm.setStatus(row, before) }
    }

    Scaffold(topBar = { TopAppBar(title = { Text("Work Queue · ${state.rows.size} of ${state.total}") }) }) { padding ->
        Row(Modifier.padding(padding).fillMaxSize()) {
            Column(if (twoPane) Modifier.width(420.dp) else Modifier.weight(1f)) {
                OutlinedTextField(
                    value = query, onValueChange = { vm.query.value = it },
                    placeholder = { Text("Search queue") },
                    leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                )
                val filters = listOf(QueueFilter.All, QueueFilter.Actionable) + WorkQueue.BUCKETS.map { QueueFilter.Bucket(it) }
                LazyRow(contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(filters) { f ->
                        ChoiceChip(
                            when (f) {
                                QueueFilter.All -> "All"
                                QueueFilter.Actionable -> "Open/Soon only"
                                is QueueFilter.Bucket -> StatusChoice.of(f.status).label
                            },
                            selected = filter == f,
                            onClick = { vm.filter.value = f },
                        )
                    }
                }
                if (state.rows.isEmpty()) {
                    EmptyState("Nothing in the queue", if (state.total == 0) "Add people with death dates to see what work is ready." else "No rows match these filters.")
                } else {
                    LazyColumn(contentPadding = PaddingValues(bottom = 16.dp)) {
                        items(state.rows, key = { "${it.personId}-${it.kind}-${it.spouseLinkId}" }) { row ->
                            SwipeRow(
                                row,
                                selected = twoPane && selected == row.personId,
                                onComplete = { markComplete(row) },
                                onStatusSheet = { sheetFor = row },
                                onOpen = { if (twoPane) selected = row.personId else actions.openPerson(row.personId) },
                            )
                        }
                    }
                }
            }
            if (twoPane) {
                VerticalDivider()
                Box(Modifier.weight(1f).fillMaxHeight()) {
                    selected?.let { PersonScreen(personId = it, embedded = true) }
                        ?: EmptyState("No person selected", "Tap a card to see the person beside the queue.")
                }
            }
        }
    }

    sheetFor?.let { row ->
        StatusSheet(row.triggerLabel, row.displayName, vm.recorded(row), onPick = { vm.setStatus(row, it) }, onDismiss = { sheetFor = null })
    }
}

/** Swipe right: mark Complete. Swipe left: status sheet. Both are also TalkBack actions. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SwipeRow(row: WorkQueueRow, selected: Boolean, onComplete: () -> Unit, onStatusSheet: () -> Unit, onOpen: () -> Unit) {
    val dark = LocalDarkTheme.current
    val swipe = rememberSwipeToDismissBoxState()
    val scope = rememberCoroutineScope()
    SwipeToDismissBox(
        state = swipe,
        onDismiss = { value ->
            when (value) {
                SwipeToDismissBoxValue.StartToEnd -> onComplete()
                SwipeToDismissBoxValue.EndToStart -> onStatusSheet()
                SwipeToDismissBoxValue.Settled -> Unit
            }
            // The card springs back; the list updates from the data.
            scope.launch { swipe.reset() }
        },
        modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp).semantics {
            customActions = listOf(
                CustomAccessibilityAction("Mark complete") { onComplete(); true },
                CustomAccessibilityAction("Set status") { onStatusSheet(); true },
            )
        },
        backgroundContent = {
            val toRight = swipe.dismissDirection == SwipeToDismissBoxValue.StartToEnd
            Box(
                Modifier.fillMaxSize().background(
                    if (toRight) statusColor(StatusChoice.COMPLETE, dark).copy(alpha = 0.3f) else MaterialTheme.colorScheme.secondaryContainer,
                    MaterialTheme.shapes.medium,
                ).padding(horizontal = 20.dp),
                contentAlignment = if (toRight) Alignment.CenterStart else Alignment.CenterEnd,
            ) { Text(if (toRight) "Complete" else "Set status", style = MaterialTheme.typography.labelLarge) }
        },
    ) {
        Card(onClick = onOpen, colors = if (selected) androidx.compose.material3.CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)
        else androidx.compose.material3.CardDefaults.cardColors()) {
            Column(Modifier.fillMaxWidth().padding(16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    StatusChip(row.bucket)
                    Spacer(Modifier.width(8.dp))
                    Text(row.displayName, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f), maxLines = 1)
                    // Same rule as the People list: the Open bucket is work that is ready.
                    if (row.bucket == OrdinanceStatus.OPEN) ReadyBadge()
                }
                Spacer(Modifier.size(4.dp))
                Text(listOfNotNull(row.triggerLabel, row.fsPid).joinToString(" · "), style = MaterialTheme.typography.bodyMedium)
                Text(row.reason, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(
                    "${row.parentCount} parents · ${row.spouseCount} spouses · ${row.childCount} children",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}
