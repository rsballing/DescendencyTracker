package balling.family.descendancytracker.ui.people

import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ModalBottomSheet
import balling.family.descendancytracker.ui.components.ChoiceChip
import balling.family.descendancytracker.core.rules.WorkFactor
import balling.family.descendancytracker.core.rules.WorkScores
import balling.family.descendancytracker.core.rules.WorkScore
import kotlinx.coroutines.delay
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.semantics.role
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.material3.rememberTooltipState
import androidx.compose.material3.PlainTooltip
import androidx.compose.material3.TooltipDefaults
import androidx.compose.material3.TooltipBox
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material.icons.filled.Pending
import androidx.compose.material.icons.filled.Bloodtype
import androidx.compose.material.icons.filled.ChildCare
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.material.icons.filled.PendingActions
import androidx.compose.material.icons.filled.HourglassBottom
import androidx.compose.material.icons.filled.Elderly
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Edit
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.material3.TextButton
import androidx.compose.material.icons.filled.Diversity3
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.LocalIndication
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalViewConfiguration
import androidx.compose.ui.platform.ViewConfiguration
import balling.family.descendancytracker.data.FamilyRepository
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.material3.Switch
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.Canvas
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import balling.family.descendancytracker.core.model.FamilyGraph
import balling.family.descendancytracker.core.model.OrdinanceStatus
import balling.family.descendancytracker.core.model.Person
import balling.family.descendancytracker.core.rules.PeopleFilter
import balling.family.descendancytracker.core.rules.PeopleFilters
import balling.family.descendancytracker.data.DerivedViews
import balling.family.descendancytracker.data.UserPrefs
import balling.family.descendancytracker.ui.LocalAppActions
import balling.family.descendancytracker.ui.LocalTwoPane
import balling.family.descendancytracker.ui.Routes
import balling.family.descendancytracker.ui.components.EmptyState
import balling.family.descendancytracker.ui.person.PersonScreen
import balling.family.descendancytracker.ui.theme.AppTheme
import balling.family.descendancytracker.ui.components.ReadyBadge
import balling.family.descendancytracker.ui.editor.DraftStore
import balling.family.descendancytracker.ui.editor.PersonRef
import androidx.compose.material.icons.filled.EditNote
import balling.family.descendancytracker.ui.components.DescendancyGlyph
import balling.family.descendancytracker.ui.components.ReadyCountPill
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class PeopleUiState(
    val graph: FamilyGraph = FamilyGraph.EMPTY,
    val people: List<Person> = emptyList(),
    val pinned: List<Person> = emptyList(),
    val recent: List<Person> = emptyList(),
    val attention: Map<Long, OrdinanceStatus> = emptyMap(),
    val query: String = "",
    /** The filters that are on; none means everyone. */
    val filters: Set<PeopleFilter> = emptySet(),
    /** Unfinished entries, newest first. */
    val drafts: List<DraftSummary> = emptyList(),
    /** Ranked by the work left to do instead of by name; [scores] then holds each person's score. */
    val byWork: Boolean = false,
    val scores: Map<Long, WorkScore> = emptyMap(),
    /** Scores are scaled by closeness to the root person. */
    val byCloseness: Boolean = true,
) {
    /** Work is ready for [personId] when the work queue puts them in the Open bucket. */
    fun isReady(personId: Long): Boolean = attention[personId] == OrdinanceStatus.OPEN

    val readyCount: Int get() = attention.values.count { it == OrdinanceStatus.OPEN }
}

/** An unfinished entry for the Resume draft card. */
data class DraftSummary(val key: String, val name: String, val detail: String)

@HiltViewModel
class PeopleViewModel @Inject constructor(
    derived: DerivedViews,
    private val prefs: UserPrefs,
    draftStore: DraftStore,
    private val repository: FamilyRepository,
) : ViewModel() {
    private val drafts = combine(draftStore.state, derived.graph) { state, graph ->
        state.drafts.values.sortedByDescending { it.updatedAt }.map { d ->
            val relative = when (val r = d.origin?.relative) {
                is PersonRef.Saved -> graph.person(r.id)?.displayName
                is PersonRef.Draft -> state.drafts[r.key]?.form?.preferredName?.ifBlank { null } ?: "an unnamed person"
                null -> null
            }
            DraftSummary(
                key = d.key,
                name = d.form.preferredName.trim().ifBlank { "Unnamed person" },
                detail = listOfNotNull(
                    if (d.form.personId == 0L) "Not saved yet" else "Unsaved changes",
                    relative?.let { "${d.origin!!.relation.label.lowercase()} of $it" },
                ).joinToString(" · "),
            )
        }
    }

    private val query = MutableStateFlow("")
    private val filters = MutableStateFlow(emptySet<PeopleFilter>())
    private val byWork = MutableStateFlow(false)

    val state: StateFlow<PeopleUiState> = combine(
        combine(derived.graph, derived.attention, prefs.prefs, ::Triple), query, filters, drafts, byWork,
    ) { (graph, attention, p), q, f, d, work ->
        val matching = PeopleFilters.apply(graph, f, q)
        val ranked = if (work) WorkScores.rank(graph, matching, byCloseness = p.scoreByCloseness) else null
        PeopleUiState(
            drafts = d,
            graph = graph,
            people = ranked?.map { it.first } ?: matching,
            byWork = work,
            byCloseness = p.scoreByCloseness,
            scores = ranked?.associate { it.first.id to it.second }.orEmpty(),
            pinned = p.pinned.mapNotNull(graph::person),
            recent = p.recent.mapNotNull(graph::person),
            attention = attention,
            query = q,
            filters = f,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), PeopleUiState())

    fun setQuery(value: String) { query.value = value }
    /** Turns [value] on or off, alongside whichever others are on. */
    fun toggleFilter(value: PeopleFilter) {
        filters.value = if (value in filters.value) filters.value - value else filters.value + value
    }

    fun clearFilters() { filters.value = emptySet() }
    fun setByWork(on: Boolean) { byWork.value = on }
    fun setByCloseness(on: Boolean) = viewModelScope.launch { prefs.setScoreByCloseness(on) }
    fun togglePin(id: Long) = viewModelScope.launch { prefs.togglePinned(id) }

    /** Makes [id] the starting person. Calls [onDone] with whoever was the starting person before, for Undo. */
    fun setRoot(id: Long, onDone: (previous: Long?) -> Unit) {
        val previous = state.value.graph.root?.id
        viewModelScope.launch { repository.setRoot(id); onDone(previous) }
    }
}

@Composable
fun PeopleScreen(vm: PeopleViewModel = hiltViewModel()) {
    val state by vm.state.collectAsStateWithLifecycle()
    val actions = LocalAppActions.current
    val twoPane = LocalTwoPane.current
    // On a tablet the person screen sits beside the list; the back button walks back along the path.
    val path = remember { mutableStateListOf<Long>() }
    val selected = path.lastOrNull() ?: state.graph.root?.id
    BackHandler(enabled = twoPane && path.size > 1) { path.removeAt(path.lastIndex) }
    val open: (Long) -> Unit = { id -> if (twoPane) { if (path.lastOrNull() != id) path.add(id) } else actions.openPerson(id) }

    PeopleContent(
        state = state,
        onOpen = open,
        onSettings = { actions.nav.navigate(Routes.SETTINGS) },
        onAdd = { actions.nav.navigate(Routes.editor()) },
        onResume = { key -> actions.nav.navigate(Routes.draft(key)) },
        onEdit = { id -> actions.nav.navigate(Routes.editor(personId = id)) },
        onFamilyMap = state.graph.root?.let { root -> { actions.nav.navigate(Routes.familyMap(root.id)) } },
        onQuery = vm::setQuery,
        onFilter = vm::toggleFilter,
        onClearFilters = vm::clearFilters,
        onByWork = vm::setByWork,
        onByCloseness = { vm.setByCloseness(it) },
        onSetRoot = { id ->
            val person = state.graph.person(id)
            if (person?.isRoot == true) actions.message("${person.displayName} is already the starting person", null, null)
            else vm.setRoot(id) { previous ->
                actions.message("${person?.displayName ?: "This person"} is now the starting person", previous?.let { "Undo" }) {
                    previous?.let { p -> vm.setRoot(p) {} }
                }
            }
        },
        twoPane = twoPane,
        selected = if (twoPane) selected else null,
        detail = { id ->
            if (id != null) PersonScreen(personId = id, embedded = true, onOpenRelative = open)
            else EmptyState("No person selected", "Pick someone from the list.")
        },
    )
}

/** The People screen without its view model, so previews and tests can show any state. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PeopleContent(
    state: PeopleUiState,
    onOpen: (Long) -> Unit,
    onSettings: () -> Unit,
    onAdd: () -> Unit,
    onQuery: (String) -> Unit,
    onFilter: (PeopleFilter) -> Unit,
    onClearFilters: () -> Unit = {},
    onSetRoot: (Long) -> Unit,
    onByWork: (Boolean) -> Unit = {},
    onByCloseness: (Boolean) -> Unit = {},
    onResume: (String) -> Unit = {},
    onEdit: (Long) -> Unit = {},
    onFamilyMap: (() -> Unit)? = null,
    twoPane: Boolean = false,
    selected: Long? = null,
    detail: @Composable (Long?) -> Unit = {},
) {
    // The list stops above the Add person button (measured, so it holds at any text size): it never covers a row.
    var fabHeight by remember { mutableIntStateOf(0) }
    val fabClearance = with(LocalDensity.current) { fabHeight.toDp() } + 32.dp
    Scaffold(
        containerColor = MaterialTheme.colorScheme.surface,
        topBar = {
            TopAppBar(
                title = { Text("People", modifier = Modifier.semantics { heading() }) },
                actions = {
                    onFamilyMap?.let { open ->
                        TextButton(onClick = open, modifier = Modifier.heightIn(min = 48.dp).testTag("openFamilyMap")) {
                            Icon(Icons.Filled.Diversity3, contentDescription = null, modifier = Modifier.size(20.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Family map")
                        }
                    }
                    IconButton(onClick = onSettings) { Icon(Icons.Filled.Settings, contentDescription = "Settings") }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface),
            )
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = onAdd,
                icon = { Icon(Icons.Filled.Add, contentDescription = null) },
                text = { Text("Add person") },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier.testTag("addPerson").onSizeChanged { fabHeight = it.height },
            )
        },
    ) { padding ->
        Row(Modifier.padding(padding).fillMaxSize()) {
            PeopleList(
                state = state,
                selected = selected,
                onOpen = onOpen,
                onSetRoot = onSetRoot,
                onQuery = onQuery,
                onFilter = onFilter,
                onClearFilters = onClearFilters,
                onByWork = onByWork,
                onByCloseness = onByCloseness,
                onResume = onResume,
                onEdit = onEdit,
                bottomClearance = fabClearance,
                modifier = if (twoPane) Modifier.width(380.dp) else Modifier.weight(1f),
            )
            if (twoPane) {
                VerticalDivider()
                Box(Modifier.weight(1f)) { detail(selected) }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class, ExperimentalLayoutApi::class)
@Composable
private fun PeopleList(
    state: PeopleUiState,
    selected: Long?,
    onOpen: (Long) -> Unit,
    onSetRoot: (Long) -> Unit,
    onQuery: (String) -> Unit,
    onFilter: (PeopleFilter) -> Unit,
    onClearFilters: () -> Unit = {},
    onByWork: (Boolean) -> Unit = {},
    onByCloseness: (Boolean) -> Unit = {},
    onResume: (String) -> Unit,
    onEdit: (Long) -> Unit,
    bottomClearance: Dp,
    modifier: Modifier,
) {
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()
    // Ranked by work, the list is one run in score order, with no letters.
    val grouped = remember(state.people, state.byWork) {
        if (state.byWork) sortedMapOf('#' to state.people) else state.people.groupBy { it.indexLetter }.toSortedMap()
    }
    var explainScores by remember { mutableStateOf(false) }
    if (explainScores) ScoreSheet(state.byCloseness, onByCloseness) { explainScores = false }
    val pinnedIds = remember(state.pinned) { state.pinned.map { it.id }.toSet() }
    val showHeaderRows = state.query.isBlank() && state.filters.isEmpty()
    val root = state.graph.root

    if (state.graph.people.isEmpty()) {
        Column(modifier) {
            if (state.drafts.isNotEmpty()) DraftsCard(state.drafts, onResume, Modifier.padding(16.dp))
            EmptyState(
                "No people yet",
                "Tap Add person to add the first person, or import a desktop backup from Settings.",
            )
        }
        return
    }

    val showPinned = showHeaderRows && state.pinned.isNotEmpty()
    val showRecent = showHeaderRows && state.recent.isNotEmpty()
    // Items before the first letter header: root card, find field, filters, pinned, recent, "no one matches".
    val leadingItems = (if (root != null) 1 else 0) + (if (state.drafts.isNotEmpty()) 1 else 0) + 3 + (if (showPinned) 1 else 0) + (if (showRecent) 1 else 0) +
        (if (state.people.isEmpty()) 1 else 0)

    Row(modifier.fillMaxHeight().padding(bottom = bottomClearance)) {
        LazyColumn(
            state = listState,
            modifier = Modifier.weight(1f).testTag("peopleList"),
            contentPadding = PaddingValues(bottom = 8.dp),
        ) {
            if (root != null) {
                item(key = "root") {
                    RootCard(root, readyCount = state.readyCount, onOpen = { onOpen(root.id) },
                        modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 12.dp))
                }
            }
            if (state.drafts.isNotEmpty()) {
                item(key = "drafts") { DraftsCard(state.drafts, onResume, Modifier.padding(start = 16.dp, end = 16.dp, bottom = 12.dp)) }
            }
            item(key = "find") {
                FindField(state.query, onQuery, Modifier.padding(horizontal = 16.dp))
            }
            item(key = "filters") {
                // Picture buttons on one line; any number can be on together, and none on shows everyone. What is on
                // is spelled out underneath.
                Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp)) {
                    Row(Modifier.fillMaxWidth().testTag("filters"), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        PeopleFilter.entries.forEach { f -> FilterOption(f, selected = f in state.filters, Modifier.weight(1f)) { onFilter(f) } }
                    }
                    if (state.filters.isNotEmpty()) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                PeopleFilter.entries.filter { it in state.filters }.joinToString(" · ") { it.label },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.weight(1f).testTag("filterSummary"),
                            )
                            TextButton(onClick = onClearFilters, modifier = Modifier.testTag("clearFilters")) { Text("Clear") }
                        }
                    }
                }
            }
            item(key = "sort") {
                SortRow(state.byWork, onByWork, onExplain = { explainScores = true })
            }
            if (showPinned) item(key = "pinned") { QuickRow("Pinned", state.pinned, onOpen) }
            if (showRecent) item(key = "recent") { QuickRow("Recent", state.recent, onOpen) }
            if (state.people.isEmpty()) {
                item(key = "none") {
                    Text(
                        if (state.query.isNotBlank()) "No one matches “${state.query.trim()}”." else "No one matches this filter.",
                        modifier = Modifier.padding(16.dp),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            grouped.forEach { (letter, people) ->
                if (!state.byWork) stickyHeader(key = "h$letter") { LetterHeader(letter) }
                items(people, key = { it.id }) { person ->
                    PeopleRow(
                        person = person,
                        score = state.scores[person.id],
                        ready = state.isReady(person.id),
                        pinned = person.id in pinnedIds,
                        selected = person.id == selected,
                        onLongClick = { onSetRoot(person.id) },
                        onEdit = { onEdit(person.id) },
                        onClick = { onOpen(person.id) },
                    )
                    HorizontalDivider(Modifier.padding(start = 72.dp), color = MaterialTheme.colorScheme.outlineVariant)
                }
            }
        }
        if (grouped.size > 1 && !state.byWork) {
            // Alphabet fast-scroll.
            val headerIndex = remember(grouped, leadingItems) {
                var index = leadingItems
                grouped.mapValues { (_, people) -> index.also { index += people.size + 1 } }
            }
            Column(
                Modifier.fillMaxHeight().width(28.dp),
                verticalArrangement = Arrangement.SpaceEvenly,
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                grouped.keys.forEach { letter ->
                    Text(
                        letter.toString(),
                        style = MaterialTheme.typography.labelSmall,
                        textAlign = TextAlign.Center,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.fillMaxWidth()
                            .semantics { contentDescription = "Jump to $letter" }
                            .clickable { scope.launch { listState.scrollToItem(headerIndex.getValue(letter)) } }
                            .padding(vertical = 2.dp),
                    )
                }
            }
        }
    }
}

/** Unfinished entries, each with Resume draft, above everything but the root card so they are easy to find again. */
@Composable
private fun DraftsCard(drafts: List<DraftSummary>, onResume: (String) -> Unit, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    Column(
        modifier.fillMaxWidth()
            .background(colors.secondaryContainer, RoundedCornerShape(12.dp))
            .padding(vertical = 4.dp)
            .testTag("drafts"),
    ) {
        Text(
            if (drafts.size == 1) "1 unfinished entry" else "${drafts.size} unfinished entries",
            style = MaterialTheme.typography.labelLarge,
            color = colors.onSecondaryContainer,
            modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 8.dp).semantics { heading() },
        )
        drafts.forEach { d ->
            Row(
                Modifier.fillMaxWidth().heightIn(min = 56.dp)
                    .clickable(onClickLabel = "Resume draft", role = Role.Button) { onResume(d.key) }
                    .padding(start = 16.dp, end = 8.dp, top = 4.dp, bottom = 4.dp)
                    .testTag("resume-${d.key}"),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Filled.EditNote, contentDescription = null, tint = colors.onSecondaryContainer)
                Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                    Text(d.name, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium, color = colors.onSecondaryContainer,
                        maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(d.detail, style = MaterialTheme.typography.bodySmall, color = colors.onSecondaryContainer, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                Text("Resume draft", style = MaterialTheme.typography.labelLarge, color = colors.primary, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

/** The family line being viewed: the theme's strongest colour, the root's name first, a branching diagram beside it. */
@Composable
private fun RootCard(root: Person, readyCount: Int, onOpen: () -> Unit, modifier: Modifier = Modifier) {
    val shape = RoundedCornerShape(16.dp)
    val details = listOfNotNull(root.lifeSpan.ifEmpty { null }, root.fsPid).joinToString(" · ")
    val app = AppTheme.colors
    Row(
        modifier.fillMaxWidth()
            .clip(shape)
            .background(app.rootCard)
            .clickable(onClickLabel = "Open record", role = Role.Button, onClick = onOpen)
            .semantics(mergeDescendants = true) {}
            .padding(start = 16.dp, top = 14.dp, bottom = 14.dp, end = 8.dp)
            .testTag("rootCard"),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Initials(root, size = 52.dp, background = app.rootInitials, foreground = app.onRootInitials)
        Column(Modifier.weight(1f).padding(start = 14.dp, end = 8.dp)) {
            Text(
                "STARTING PERSON",
                style = MaterialTheme.typography.labelSmall,
                letterSpacing = 1.2.sp,
                color = app.onRootCardMuted,
            )
            Text(
                root.displayName,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold,
                color = app.onRootCard,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            if (details.isNotEmpty()) {
                Text(details, style = MaterialTheme.typography.bodySmall, color = app.onRootCardMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            if (readyCount > 0) ReadyCountPill(readyCount, Modifier.padding(top = 8.dp))
        }
        DescendancyGlyph(app.rootBranch, Modifier.size(width = 72.dp, height = 60.dp))
        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = app.onRootCard)
    }
}

/** A compact one-line search over name, PID, dates, places and notes. */
@Composable
private fun FindField(query: String, onQuery: (String) -> Unit, modifier: Modifier = Modifier) {
    var focused by remember { mutableStateOf(false) }
    val focusManager = LocalFocusManager.current
    val colors = MaterialTheme.colorScheme
    BasicTextField(
        value = query,
        onValueChange = onQuery,
        singleLine = true,
        textStyle = MaterialTheme.typography.bodyLarge.copy(color = colors.onSurface),
        cursorBrush = SolidColor(colors.primary),
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        keyboardActions = KeyboardActions(onSearch = { focusManager.clearFocus() }),
        modifier = modifier.fillMaxWidth()
            .onFocusChanged { focused = it.isFocused }
            .semantics { contentDescription = "Find a person by name, PID, date, place or notes" }
            .testTag("findPerson"),
        decorationBox = { inner ->
            Row(
                Modifier.fillMaxWidth().heightIn(min = 48.dp)
                    .background(colors.surfaceContainerLowest, RoundedCornerShape(12.dp))
                    .border(if (focused) 2.dp else 1.dp, if (focused) colors.primary else colors.outlineVariant, RoundedCornerShape(12.dp))
                    .padding(start = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Filled.Search, contentDescription = null, tint = colors.onSurfaceVariant, modifier = Modifier.size(20.dp))
                Box(Modifier.weight(1f).padding(horizontal = 10.dp, vertical = 8.dp)) {
                    if (query.isEmpty()) {
                        Text(
                            "Find a person · name, PID, date, place",
                            style = MaterialTheme.typography.bodyLarge,
                            color = colors.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    inner()
                }
                if (query.isNotEmpty()) {
                    IconButton(onClick = { onQuery("") }) { Icon(Icons.Filled.Clear, contentDescription = "Clear search") }
                }
            }
        },
    )
}

/** Name order or most work first; "How scores work" explains the points. */
@Composable
private fun SortRow(byWork: Boolean, onByWork: (Boolean) -> Unit, onExplain: () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp).testTag("sortRow"), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        ChoiceChip("A–Z", selected = !byWork, onClick = { onByWork(false) }, modifier = Modifier.testTag("sortByName"))
        ChoiceChip("Most work", selected = byWork, onClick = { onByWork(true) }, modifier = Modifier.testTag("sortByWork"))
        Spacer(Modifier.weight(1f))
        if (byWork) TextButton(onClick = onExplain, modifier = Modifier.testTag("explainScores")) { Text("How scores work") }
    }
}

/** Every factor and its points. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ScoreSheet(byCloseness: Boolean, onByCloseness: (Boolean) -> Unit, onDismiss: () -> Unit) {
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 24.dp).padding(bottom = 24.dp).navigationBarsPadding().testTag("scoreSheet")) {
            Text("How scores work", style = MaterialTheme.typography.titleLarge, modifier = Modifier.semantics { heading() })
            Text(
                "Each thing still to do adds points; the most points come first, and people with nothing to do are left out. " +
                    "For someone marked No more findable, only the review and ordinances count.",
                style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 4.dp, bottom = 8.dp),
            )
            Row(
                Modifier.fillMaxWidth().heightIn(min = 48.dp)
                    .toggleable(byCloseness, role = Role.Switch, onValueChange = onByCloseness).testTag("scoreByCloseness"),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("Weigh by closeness to the root person", style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                Switch(checked = byCloseness, onCheckedChange = null)
            }
            Text(
                "Each step from the root person (to a parent, child or spouse) keeps 90% of the score. A child or spouse keeps " +
                    "90%, a first cousin 66%, a fourth cousin 35%, and someone 70 steps away almost nothing. People not " +
                    "connected to the root person drop to the bottom.",
                style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(bottom = 8.dp),
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            WorkFactor.entries.forEach { f ->
                Row(Modifier.fillMaxWidth().padding(vertical = 8.dp).semantics(mergeDescendants = true) {}) {
                    Text(f.explanation, modifier = Modifier.weight(1f))
                    Spacer(Modifier.width(16.dp))
                    Text("+${f.points}", fontWeight = FontWeight.SemiBold)
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            }
        }
    }
}

/** What each filter keeps, shown when its button is held. */
private val PeopleFilter.meaning: String
    get() = when (this) {
        PeopleFilter.BORN_110 -> "Born 110 or more years ago"
        PeopleFilter.ORDINANCES_TO_DO -> "Ordinances still to do (only the sealing to parents for a child who died before 8)"
        PeopleFilter.IN_PROGRESS -> "Review marked In progress"
        PeopleFilter.NO_PARENTS -> "No parents entered"
        PeopleFilter.NO_CHILDREN -> "No children entered"
        PeopleFilter.BLOOD -> "Blood relatives of the root person: ancestors, descendants, siblings, cousins and so on. Spouses who married in are left out."
    }

/**
 * A filter as a picture button; when on it is filled with the theme colour. "None entered" filters carry a 0. A tap
 * turns it on or off; holding it for half a second shows what it means instead.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun FilterOption(filter: PeopleFilter, selected: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val icon = when (filter) {
        PeopleFilter.BORN_110 -> Icons.Filled.HourglassBottom
        PeopleFilter.ORDINANCES_TO_DO -> Icons.Filled.PendingActions
        PeopleFilter.IN_PROGRESS -> Icons.Filled.Pending
        PeopleFilter.NO_PARENTS -> Icons.Filled.Elderly
        PeopleFilter.NO_CHILDREN -> Icons.Filled.ChildCare
        PeopleFilter.BLOOD -> Icons.Filled.Bloodtype
    }
    val none = filter == PeopleFilter.NO_PARENTS || filter == PeopleFilter.NO_CHILDREN
    val shape = RoundedCornerShape(8.dp)
    val tint = if (selected) colors.onPrimary else colors.onSurface
    val tooltip = rememberTooltipState(isPersistent = false)
    val scope = rememberCoroutineScope()
    val currentOnClick by rememberUpdatedState(onClick)
    // The row's share of the width goes on a plain Box: the tooltip's own wrapper does not pass it on.
    Box(modifier) { TooltipBox(
        positionProvider = TooltipDefaults.rememberTooltipPositionProvider(),
        tooltip = { PlainTooltip { Text(filter.meaning) } },
        state = tooltip,
        enableUserInput = false,
    ) {
        Box(
            Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .clip(shape)
                .background(if (selected) colors.primary else Color.Transparent)
                .border(1.dp, if (selected) colors.primary else colors.outline, shape)
                .pointerInput(Unit) {
                    detectTapGestures(onPress = {
                        // Held for half a second: show the meaning and leave the filter as it is.
                        var held = false
                        val timer = scope.launch {
                            delay(HOLD_FOR_MEANING_MILLIS)
                            held = true
                            tooltip.show()
                        }
                        val released = tryAwaitRelease()
                        if (!held) {
                            timer.cancel()
                            if (released) currentOnClick()
                        }
                    })
                }
                .semantics {
                    contentDescription = filter.label
                    role = Role.Checkbox
                    toggleableState = ToggleableState(selected)
                    onClick { currentOnClick(); true }
                }
                .testTag("filter-${filter.name}"),
            contentAlignment = Alignment.Center,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(22.dp))
                if (none) Text("0", color = tint, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(start = 1.dp))
            }
        }
    }}
}

private const val HOLD_FOR_MEANING_MILLIS = 500L

@Composable
private fun LetterHeader(letter: Char) {
    Text(
        letter.toString(),
        style = MaterialTheme.typography.labelLarge,
        fontWeight = FontWeight.Bold,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.fillMaxWidth()
            .background(MaterialTheme.colorScheme.surface)
            .padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 4.dp)
            .semantics { heading() },
    )
}

/** Pinned or Recent people as small initials-and-name pills. */
@Composable
private fun QuickRow(title: String, people: List<Person>, onOpen: (Long) -> Unit) {
    LazyRow(
        Modifier.padding(top = 6.dp),
        contentPadding = PaddingValues(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
            item(key = "label") {
                Text(
                    title,
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(end = 4.dp).semantics { heading() },
                )
            }
            items(people, key = { it.id }) { person ->
                Row(
                    Modifier.heightIn(min = 48.dp)
                        .clip(RoundedCornerShape(50))
                        .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(50))
                        .clickable(onClickLabel = "Open", onClick = { onOpen(person.id) })
                        .padding(start = 6.dp, end = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Initials(person, size = 30.dp)
                    Spacer(Modifier.width(8.dp))
                    Text(person.displayName, style = MaterialTheme.typography.labelLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
    }
}

/** How long a press must be held to make someone the starting person: over a second, so a slow tap never does. */
const val SET_ROOT_HOLD_MILLIS = 1_100L

/** The device's touch settings with a longer long press, for [SET_ROOT_HOLD_MILLIS]. */
private class HoldConfiguration(base: ViewConfiguration) : ViewConfiguration by base {
    override val longPressTimeoutMillis: Long = SET_ROOT_HOLD_MILLIS
}

/**
 * One person: initials tile, name, a quiet line of life span and PID, and a gold "Ready" when work is ready.
 * Holding the row for over a second makes the person the starting person; while it is held a band fills across the
 * row so the hold can be seen, and a tap still opens the person.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun PeopleRow(
    person: Person,
    score: WorkScore? = null,
    ready: Boolean,
    pinned: Boolean,
    selected: Boolean,
    onLongClick: () -> Unit,
    onEdit: () -> Unit,
    onClick: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val haptics = LocalHapticFeedback.current
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val hold by animateFloatAsState(
        targetValue = if (pressed) 1f else 0f,
        animationSpec = if (pressed) tween(SET_ROOT_HOLD_MILLIS.toInt(), easing = LinearEasing) else tween(150),
        label = "hold",
    )
    val holdColor = colors.primary.copy(alpha = 0.16f)
    val base = LocalViewConfiguration.current
    val longPress = remember(base) { HoldConfiguration(base) }
    CompositionLocalProvider(LocalViewConfiguration provides longPress) { Row(
        Modifier.fillMaxWidth().heightIn(min = 64.dp)
            .background(if (selected) colors.secondaryContainer else colors.surface)
            .drawBehind { if (hold > 0f) drawRect(holdColor, size = size.copy(width = size.width * hold)) }
            .combinedClickable(
                interactionSource = interaction,
                indication = LocalIndication.current,
                onClick = onClick,
                onLongClick = { haptics.performHapticFeedback(HapticFeedbackType.LongPress); onLongClick() },
                onLongClickLabel = "Set as starting person",
            )
            .padding(horizontal = 16.dp, vertical = 8.dp)
            .testTag("person-${person.id}"),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Initials(
            person, size = 40.dp, shape = RoundedCornerShape(10.dp),
            background = if (person.isRoot) AppTheme.colors.rootCard else colors.secondaryContainer,
            foreground = if (person.isRoot) AppTheme.colors.onRootCard else colors.onSecondaryContainer,
        )
        Column(Modifier.weight(1f).padding(start = 16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    person.displayName,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = if (person.isRoot) FontWeight.Bold else FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                if (pinned) {
                    Spacer(Modifier.width(6.dp))
                    Icon(Icons.Filled.PushPin, contentDescription = "Pinned", modifier = Modifier.size(14.dp), tint = colors.primary)
                }
            }
            val details = listOfNotNull(person.lifeSpan.ifEmpty { null }, person.fsPid).joinToString(" · ")
            if (person.isRoot || details.isNotEmpty()) {
                Text(
                    buildAnnotatedString {
                        if (person.isRoot) {
                            withStyle(SpanStyle(color = colors.primary, fontWeight = FontWeight.SemiBold)) { append("Starting person") }
                            if (details.isNotEmpty()) append(" · ")
                        }
                        append(details)
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (score != null && score.total > 0) {
                Text(score.summary(), style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        if (score != null) {
            Spacer(Modifier.width(8.dp))
            Box(
                Modifier.background(if (score.total > 0) colors.primary else colors.surfaceContainerHigh, RoundedCornerShape(8.dp))
                    .padding(horizontal = 8.dp, vertical = 4.dp)
                    .semantics {
                        contentDescription = if (score.closeness == 0.0) "Not connected to the root person, score ${score.total} before weighting"
                        else "Score ${score.shown}"
                    }.testTag("score-${person.id}"),
            ) {
                Text(score.shown, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold,
                    color = if (score.total > 0) colors.onPrimary else colors.onSurfaceVariant)
            }
        }
        if (ready) {
            Spacer(Modifier.width(8.dp))
            ReadyBadge()
        }
        IconButton(onClick = onEdit, modifier = Modifier.testTag("edit-${person.id}")) {
            Icon(Icons.Filled.Edit, contentDescription = "Edit ${person.displayName}", tint = colors.onSurfaceVariant)
        }
    } }
}

/** "RB" for Riley Balling: first letters of the first and last words of the name. */
internal fun initialsOf(name: String): String {
    val words = name.split(Regex("""\s+""")).filter { it.firstOrNull()?.isLetter() == true }
    if (words.isEmpty()) return "?"
    val first = words.first().first().uppercaseChar()
    return if (words.size == 1) "$first" else "$first${words.last().first().uppercaseChar()}"
}

@Composable
private fun Initials(
    person: Person,
    size: Dp,
    shape: androidx.compose.ui.graphics.Shape = CircleShape,
    background: Color = MaterialTheme.colorScheme.primaryContainer,
    foreground: Color = MaterialTheme.colorScheme.onPrimaryContainer,
) {
    Box(
        Modifier.size(size).background(background, shape).clearAndSetSemantics { },
        contentAlignment = Alignment.Center,
    ) {
        Text(
            initialsOf(person.displayName),
            color = foreground,
            fontWeight = FontWeight.SemiBold,
            // Sized to the tile, not the font scale, so large text never overflows it; the name beside it carries the text.
            fontSize = with(LocalDensity.current) { (size * 0.38f).toSp() },
            maxLines = 1,
        )
    }
}
