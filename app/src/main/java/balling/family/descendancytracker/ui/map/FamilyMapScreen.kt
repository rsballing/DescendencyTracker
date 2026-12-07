package balling.family.descendancytracker.ui.map

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Cake
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import balling.family.descendancytracker.core.model.FamilyGraph
import balling.family.descendancytracker.core.model.OrdinanceStatus
import balling.family.descendancytracker.core.model.Person
import balling.family.descendancytracker.core.rules.ChildrenState
import balling.family.descendancytracker.core.rules.FamilyMap
import balling.family.descendancytracker.core.rules.MapFamily
import balling.family.descendancytracker.core.rules.MapGap
import balling.family.descendancytracker.core.model.ReviewedStatus
import androidx.compose.material.icons.filled.Check
import balling.family.descendancytracker.data.DerivedViews
import balling.family.descendancytracker.data.FamilyRepository
import balling.family.descendancytracker.data.Relation
import balling.family.descendancytracker.ui.LocalAppActions
import balling.family.descendancytracker.ui.Routes
import balling.family.descendancytracker.ui.components.ChoiceChip
import balling.family.descendancytracker.ui.components.ReadyBadge
import balling.family.descendancytracker.ui.theme.AppTheme
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

/** How many children a family shows before "Show all". */
private const val CHILDREN_SHOWN = 6

/**
 * The Family Map's own state: who is in the middle, who was before (for going back), and which branches are open.
 * It lives in the saved state, so leaving to edit someone and coming back finds the map exactly as it was.
 */
@HiltViewModel
class FamilyMapViewModel @Inject constructor(
    private val savedState: SavedStateHandle,
    derived: DerivedViews,
    private val repository: FamilyRepository,
    private val drafts: balling.family.descendancytracker.ui.editor.DraftStore,
) : ViewModel() {
    val graph: StateFlow<FamilyGraph> = derived.graph
    val attention: StateFlow<Map<Long, OrdinanceStatus>> = derived.attention

    val focus: StateFlow<Long> = savedState.getStateFlow("focus", savedState.get<Long>("id") ?: 0L)
    val history: StateFlow<LongArray> = savedState.getStateFlow("history", LongArray(0))
    val grandparents: StateFlow<Boolean> = savedState.getStateFlow("grandparents", false)
    val grandchildren: StateFlow<Boolean> = savedState.getStateFlow("grandchildren", false)
    val siblings: StateFlow<Boolean> = savedState.getStateFlow("siblings", false)
    val gaps: StateFlow<Boolean> = savedState.getStateFlow("gaps", false)
    val openFamilies: StateFlow<ArrayList<String>> = savedState.getStateFlow("families", arrayListOf())
    val allChildren: StateFlow<ArrayList<String>> = savedState.getStateFlow("allChildren", arrayListOf())

    /** Puts [id] in the middle; the person who was there can be returned to. Family groups start closed again. */
    fun center(id: Long) {
        val current = focus.value
        if (id == current) return
        savedState["history"] = (history.value + current).takeLast(30).toLongArray()
        savedState["focus"] = id
        savedState["siblings"] = false
        savedState["families"] = arrayListOf<String>()
        savedState["allChildren"] = arrayListOf<String>()
    }

    /** Back to the person viewed before; false when there is none. */
    fun previous(): Boolean {
        val h = history.value
        if (h.isEmpty()) return false
        savedState["focus"] = h.last()
        savedState["history"] = h.copyOf(h.size - 1)
        return true
    }

    fun toggle(key: String) { savedState[key] = !(savedState.get<Boolean>(key) ?: false) }

    fun toggleIn(key: String, item: String) {
        val now = ArrayList(savedState.get<ArrayList<String>>(key) ?: arrayListOf())
        if (!now.remove(item)) now.add(item)
        savedState[key] = now
    }

    /**
     * Marks [person]'s review Done today; [onDone] gets what it was, for Undo, or null when the person has unsaved edits
     * in an editor (which would put the old status back), so nothing was changed.
     */
    fun markDone(person: Person, onDone: (ReviewedStatus?) -> Unit) = viewModelScope.launch {
        if (drafts.draftFor(person.id) != null) return@launch onDone(null)
        repository.savePerson(person.copy(reviewedStatus = ReviewedStatus.REVIEWED, lastReviewedOn = java.time.LocalDate.now().toString()))
        onDone(person.reviewedStatus)
    }

    fun undoDone(personId: Long, previous: ReviewedStatus, previousOn: String?) = viewModelScope.launch {
        repository.currentGraph().person(personId)?.let { repository.savePerson(it.copy(reviewedStatus = previous, lastReviewedOn = previousOn)) }
    }

    /** Links a parent the record points to (see [FamilyMap.expectedParent]). */
    fun linkParent(childId: Long, parentId: Long, onResult: (String?) -> Unit) = viewModelScope.launch {
        onResult(runCatching { repository.addParentChild(parentId, childId) }.exceptionOrNull()?.message)
    }
}


/**
 * The Family Map: an hourglass for a phone, drawn like a page of a family atlas. Parents above (grandparents on
 * request), joined to the person in focus by the line they descend from; brothers and sisters branch from the same
 * line. The person in focus sits on a nameplate in the middle. Below, each family: the partner joined by a marriage
 * line (dashed when never recorded as a spouse) and the children hanging from the couple, grandchildren on request.
 * Tapping a person centres them; Open profile edits them; Back walks back through the people viewed. "Research gaps"
 * highlights what is missing, and the gaps that can be acted on open the editor already set up. Amber marks people
 * whose work is ready, and nothing else.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FamilyMapScreen(vm: FamilyMapViewModel = hiltViewModel()) {
    val graph by vm.graph.collectAsStateWithLifecycle()
    val attention by vm.attention.collectAsStateWithLifecycle()
    val focusId by vm.focus.collectAsStateWithLifecycle()
    val history by vm.history.collectAsStateWithLifecycle()
    val showGrandparents by vm.grandparents.collectAsStateWithLifecycle()
    val showGrandchildren by vm.grandchildren.collectAsStateWithLifecycle()
    val showSiblings by vm.siblings.collectAsStateWithLifecycle()
    val gapsOn by vm.gaps.collectAsStateWithLifecycle()
    val openFamilies by vm.openFamilies.collectAsStateWithLifecycle()
    val allChildren by vm.allChildren.collectAsStateWithLifecycle()
    val actions = LocalAppActions.current
    val reduced = rememberReducedMotion()
    val map = MapTheme.forTheme()

    BackHandler(enabled = history.isNotEmpty()) { vm.previous() }

    // The map's palette, also handed to the Material parts (chips, buttons) so they belong to the page.
    val scheme = MaterialTheme.colorScheme.copy(
        background = map.background, surface = map.background, onSurface = map.ink, onSurfaceVariant = map.inkMuted,
        primary = map.label, onPrimary = map.background, outline = map.line, outlineVariant = map.line.copy(alpha = 0.35f),
        surfaceContainerLow = map.neutralSurface, surfaceContainer = map.neutralSurface, surfaceContainerHigh = map.neutralSurface,
        secondaryContainer = map.neutralSurface, onSecondaryContainer = map.ink,
    )
    CompositionLocalProvider(LocalMapColors provides map, LocalReducedMotion provides reduced) {
        MaterialTheme(colorScheme = scheme, typography = MaterialTheme.typography) {
            Scaffold(
                containerColor = map.background,
                topBar = {
                    TopAppBar(
                        title = {
                            Column {
                                Text("Family map", maxLines = 1, style = MaterialTheme.typography.titleMedium)
                                graph.person(focusId)?.let {
                                    Text(it.displayName, style = MapType.smallName, color = map.inkMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                            }
                        },
                        navigationIcon = { IconButton(onClick = { actions.back() }) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Close family map") } },
                        colors = TopAppBarDefaults.topAppBarColors(
                            containerColor = map.background, titleContentColor = map.ink, navigationIconContentColor = map.ink,
                        ),
                    )
                },
            ) { padding ->
                // A new person in focus fades and settles in; with reduced motion they are simply there.
                AnimatedContent(
                    targetState = focusId,
                    transitionSpec = {
                        if (reduced) EnterTransition.None togetherWith ExitTransition.None
                        else (fadeIn(tween(300, delayMillis = 60)) + scaleIn(tween(360), initialScale = 0.97f)) togetherWith fadeOut(tween(160))
                    },
                    modifier = Modifier.padding(padding).fillMaxSize(),
                    label = "focus",
                ) { id ->
                    val person = graph.person(id)
                    if (person == null) {
                        Box(Modifier.fillMaxSize().padding(24.dp)) { Text("This person is not in the tree any more.", color = map.ink) }
                        return@AnimatedContent
                    }
                    val ctx = MapContext(graph, attention, gapsOn, onCenter = vm::center, reduced = reduced)
                    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 12.dp).testTag("familyMap")) {
                        // Where you came from, and the research lens.
                        Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                            graph.person(history.lastOrNull())?.let { prev ->
                                AssistChip(
                                    onClick = { vm.previous() },
                                    label = { Text("Back to ${prev.displayName}", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                    leadingIcon = { Icon(Icons.Filled.History, contentDescription = null, modifier = Modifier.size(18.dp)) },
                                    modifier = Modifier.weight(1f, fill = false).heightIn(min = 48.dp).testTag("mapBack"),
                                )
                            }
                            Spacer(Modifier.weight(1f))
                            ChoiceChip("Research gaps", selected = gapsOn, onClick = { vm.toggle("gaps") }, modifier = Modifier.testTag("gapsToggle"))
                        }

                        AncestorsSection(ctx, person, showGrandparents, showSiblings, vm, onAddParent = {
                            actions.nav.navigate(Routes.editor(relation = Relation.PARENT.name, relativeId = person.id, arm = true))
                        })
                        Nameplate(
                            ctx, person,
                            onOpenProfile = { actions.openPerson(person.id) },
                            onAddParent = { actions.nav.navigate(Routes.editor(relation = Relation.PARENT.name, relativeId = person.id, arm = true)) },
                            onAddBirth = { actions.nav.navigate(Routes.editor(personId = person.id, section = "BIRTH")) },
                            onAddOtherParent = { actions.nav.navigate(Routes.addRelative(person.id, Relation.PARENT.name)) },
                            onMarkDone = {
                                vm.markDone(person) { previous ->
                                    if (previous == null) actions.message("${person.displayName} has unsaved edits. Mark them done in the editor.", null, null)
                                    else actions.message(if (previous == ReviewedStatus.REVIEWED) "${person.displayName} checked today" else "${person.displayName} marked done", "Undo") { vm.undoDone(person.id, previous, person.lastReviewedOn) }
                                }
                            },
                        )
                        FamiliesSection(ctx, person, openFamilies, allChildren, showGrandchildren, vm)
                        Legend(Modifier.padding(top = 28.dp, bottom = 32.dp))
                    }
                }
            }
        }
    }
}

/** What every person on the map needs: the data, readiness, whether gaps are highlighted, and how to centre someone. */
private class MapContext(
    val graph: FamilyGraph,
    val attention: Map<Long, OrdinanceStatus>,
    val gapsOn: Boolean,
    val onCenter: (Long) -> Unit,
    val reduced: Boolean,
) {
    fun ready(p: Person) = attention[p.id] == OrdinanceStatus.OPEN
    fun years(p: Person) = p.lifeSpan.ifEmpty { "Dates not recorded" }

    /** The one research status a person has room for: ready work first, then the first gap, then what is confirmed. */
    fun status(p: Person): Pair<String, Boolean>? {
        // "Not marked done" is for nearly everyone at first, so it shows only with the gaps on.
        val gaps = FamilyMap.gaps(graph, p).filter { gapsOn || it != MapGap.NOT_DONE }
        return when {
            ready(p) -> "Ready" to false
            gaps.isNotEmpty() -> gaps.first().label to true
            FamilyMap.childrenState(graph, p) == ChildrenState.CONFIRMED_NONE -> ChildrenState.CONFIRMED_NONE.label to false
            else -> null
        }
    }
}

/** Which side of the family a person is on, for their colouring. */
private enum class NodeRole { ANCESTOR, PARTNER, SIBLING, DESCENDANT }

/** "PARENTS": a generation's name in small spaced capitals. */
@Composable
private fun GenerationLabel(text: String, modifier: Modifier = Modifier, center: Boolean = true) {
    Text(
        text.uppercase(), style = MapType.generation, color = MapTheme.colors.label,
        textAlign = if (center) TextAlign.Center else TextAlign.Start,
        modifier = modifier.fillMaxWidth().padding(top = 10.dp, bottom = 6.dp).semantics { heading() },
    )
}

/**
 * A person on the map: monogram, name, life years and one research status. Ancestors are a little cooler, descendants a
 * little warmer; amber rings the monogram when their work is ready. Tapping centres the map on them.
 */
@Composable
private fun PersonNode(ctx: MapContext, person: Person, role: NodeRole, modifier: Modifier = Modifier, caption: String? = null, compact: Boolean = false) {
    val c = MapTheme.colors
    val status = ctx.status(person)
    val ready = ctx.ready(person)
    val gap = status?.second == true && ctx.gapsOn
    val surface = when (role) {
        NodeRole.ANCESTOR -> c.ancestorSurface
        NodeRole.DESCENDANT -> c.descendantSurface
        NodeRole.PARTNER, NodeRole.SIBLING -> c.neutralSurface
    }
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed && !ctx.reduced) 0.97f else 1f, label = "press")
    Surface(
        onClick = { ctx.onCenter(person.id) },
        shape = RoundedCornerShape(if (compact) 14.dp else 18.dp),
        color = surface,
        contentColor = c.ink,
        border = if (gap) BorderStroke(1.5.dp, c.gap) else null,
        interactionSource = interaction,
        modifier = modifier
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .heightIn(min = if (compact) 52.dp else 60.dp)
            .testTag("map-${person.id}"),
    ) {
        Row(Modifier.padding(horizontal = 10.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Monogram(person, if (compact) 30.dp else 38.dp, ancestor = role == NodeRole.ANCESTOR, ready = ready)
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                caption?.let {
                    Text(it.uppercase(), style = MapType.generation.copy(fontSize = 10.sp, letterSpacing = 1.2.sp), color = c.label,
                        maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                Text(person.displayName, style = if (compact) MapType.smallName else MapType.name, color = c.ink, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Text(ctx.years(person), style = MaterialTheme.typography.bodySmall, color = c.inkMuted, maxLines = 1)
                when {
                    status == null -> Unit
                    ready -> ReadyMark(Modifier.padding(top = 3.dp))
                    else -> Row(Modifier.padding(top = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                        if (gap) {
                            Box(Modifier.size(6.dp).background(c.gap, CircleShape))
                            Spacer(Modifier.width(5.dp))
                        }
                        Text(status.first, style = MaterialTheme.typography.labelSmall, maxLines = 1, overflow = TextOverflow.Ellipsis,
                            color = if (gap) c.gap else c.inkMuted, fontWeight = if (gap) FontWeight.SemiBold else FontWeight.Normal)
                    }
                }
            }
        }
    }
}

/** "Ready" beside an amber check: the one place amber is used, for work that can be done now. */
@Composable
private fun ReadyMark(modifier: Modifier = Modifier, large: Boolean = false) {
    val c = MapTheme.colors
    Row(
        modifier
            .then(if (large) Modifier.background(c.ready.copy(alpha = 0.16f), RoundedCornerShape(50)).padding(start = 4.dp, end = 12.dp, top = 4.dp, bottom = 4.dp) else Modifier)
            .semantics(mergeDescendants = true) { contentDescription = "Work ready" },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(if (large) 22.dp else 16.dp).background(c.ready, CircleShape), contentAlignment = Alignment.Center) {
            Icon(Icons.Filled.Check, contentDescription = null, tint = c.onReady, modifier = Modifier.size(if (large) 15.dp else 11.dp))
        }
        Spacer(Modifier.width(5.dp))
        Text(if (large) "Work ready" else "Ready", style = if (large) MaterialTheme.typography.labelLarge else MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold, color = c.readyInk)
    }
}

/**
 * An empty or missing branch: says what is recorded or reviewed, and offers the action that fills it when there is
 * one. A dashed outline, as a place still to be filled in; terracotta when gaps are on and it is a gap.
 */
@Composable
private fun EmptyBranch(text: String, isGap: Boolean, gapsOn: Boolean, modifier: Modifier = Modifier, action: Pair<String, () -> Unit>? = null, tag: String? = null) {
    val c = MapTheme.colors
    val highlight = isGap && gapsOn
    val line = if (highlight) c.gap else c.line.copy(alpha = 0.7f)
    Column(
        modifier.fillMaxWidth()
            .drawBehind {
                drawRoundRect(line, style = Stroke(width = (if (highlight) 1.5f else 1f).dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f))),
                    cornerRadius = CornerRadius(16.dp.toPx()))
            }
            .padding(horizontal = 12.dp, vertical = 10.dp)
            .then(if (tag != null) Modifier.testTag(tag) else Modifier),
    ) {
        Text(text, style = MaterialTheme.typography.bodyMedium, color = if (highlight) c.gap else c.inkMuted,
            fontWeight = if (highlight) FontWeight.SemiBold else FontWeight.Normal)
        action?.let { (label, onClick) ->
            TextButton(onClick = onClick, modifier = Modifier.heightIn(min = 48.dp).testTag("action-$label")) {
                Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text(label)
            }
        }
    }
}

/** The gap between the two parents, where a marriage line runs when they are recorded as married. */
private val CoupleGap = 28.dp

/**
 * Parents side by side, joined by a double line only when they are recorded as married; grandparents above them on
 * request. The line the person descends from curves down from each linked parent to a junction, and brothers and
 * sisters branch from it on request, half-siblings with a dashed branch.
 */
@Composable
private fun AncestorsSection(ctx: MapContext, person: Person, showGrandparents: Boolean, showSiblings: Boolean, vm: FamilyMapViewModel, onAddParent: () -> Unit) {
    val graph = ctx.graph
    val c = MapTheme.colors
    val parents = graph.parentsOf(person.id)
    val hasGrandparents = parents.any { graph.parentsOf(it.id).isNotEmpty() }

    if (hasGrandparents) {
        MapToggle(if (showGrandparents) "Hide grandparents" else "Show grandparents", showGrandparents, "showGrandparents") { vm.toggle("grandparents") }
        AnimatedVisibility(showGrandparents, enter = mapEnter(ctx.reduced), exit = mapExit(ctx.reduced)) {
            Column {
                GenerationLabel("Grandparents")
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(CoupleGap)) {
                    parents.forEach { parent ->
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            val gps = graph.parentsOf(parent.id)
                            Text("Parents of ${parent.displayName}", style = MaterialTheme.typography.labelSmall, color = c.inkMuted,
                                maxLines = 1, overflow = TextOverflow.Ellipsis)
                            if (gps.isEmpty()) EmptyBranch(MapGap.NO_PARENT.label, true, ctx.gapsOn)
                            gps.forEach { PersonNode(ctx, it, NodeRole.ANCESTOR, Modifier.fillMaxWidth(), compact = true) }
                        }
                    }
                    if (parents.size == 1) Spacer(Modifier.weight(1f))
                }
            }
        }
    }

    // With grandparents shown, each parent's own line runs up past the label to their parents.
    val gpProgress = rememberDrawIn(ctx.reduced)
    Box(Modifier.fillMaxWidth().drawBehind {
        if (!(hasGrandparents && showGrandparents)) return@drawBehind
        val slot = (size.width - CoupleGap.toPx()) / 2
        parents.forEachIndexed { i, parent ->
            val x = if (i == 0) slot / 2 else slot + CoupleGap.toPx() + slot / 2
            val style = if (graph.parentsOf(parent.id).isEmpty()) LineStyle.DASHED else LineStyle.SOLID
            drawLine(Path().apply { moveTo(x, 0f); lineTo(x, size.height) }, c.ancestorLine, style, gpProgress, c.background)
        }
    }.padding(top = if (hasGrandparents && showGrandparents) 8.dp else 0.dp)) {
        GenerationLabel("Parents")
    }
    if (parents.isEmpty()) {
        EmptyBranch(MapGap.NO_PARENT.label, isGap = true, gapsOn = ctx.gapsOn, action = "Add missing parent" to onAddParent, tag = "noParent")
        DescentLine(ctx, dashed = true, height = 28.dp)
        return
    }
    val married = parents.size == 2 && graph.spouseLinksOf(parents[0].id).any { it.otherId(parents[0].id) == parents[1].id }
    val progress = rememberDrawIn(ctx.reduced)
    Row(
        Modifier.fillMaxWidth().height(IntrinsicSize.Min).drawBehind {
            if (married) {
                // A marriage: two fine lines across the gap, with a small ring at its middle.
                val y = size.height / 2
                val left = (size.width - CoupleGap.toPx()) / 2 - 2.dp.toPx()
                val right = left + CoupleGap.toPx() + 4.dp.toPx()
                drawLine(Path().apply { moveTo(left, y); lineTo(right, y) }, c.ancestorLine, LineStyle.DOUBLE, progress, c.background)
            }
        },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        PersonNode(ctx, parents[0], NodeRole.ANCESTOR, Modifier.weight(1f).fillMaxHeight(), caption = "Parent")
        Spacer(Modifier.width(CoupleGap))
        Box(Modifier.weight(1f).fillMaxHeight()) {
            if (parents.size > 1) {
                PersonNode(ctx, parents[1], NodeRole.ANCESTOR, Modifier.fillMaxSize(), caption = "Parent")
            } else {
                val expected = FamilyMap.expectedParent(graph, person.id)
                if (expected != null) {
                    // Only with evidence: the one linked parent's only spouse.
                    EmptyBranch(
                        "Possibly ${expected.displayName}: spouse of ${parents[0].displayName}, not linked as a parent",
                        isGap = true, gapsOn = ctx.gapsOn,
                        action = "Link as parent" to { vm.linkParent(person.id, expected.id) {} },
                        tag = "expectedParent",
                    )
                } else if (ctx.gapsOn) {
                    EmptyBranch("Other parent not linked", isGap = true, gapsOn = true, action = "Add parent" to onAddParent)
                }
            }
        }
    }

    // The line of descent: from each linked parent down to one junction, then on to the person in focus.
    val junctionAt = 26.dp
    Box(Modifier.fillMaxWidth().height(40.dp).drawBehind {
        val slot = (size.width - CoupleGap.toPx()) / 2
        val mid = size.width / 2
        val jy = junctionAt.toPx()
        val starts = listOf(slot / 2, slot + CoupleGap.toPx() + slot / 2).take(parents.size)
        for (x in starts) {
            val path = Path().apply { moveTo(x, 0f); cubicTo(x, jy * 0.75f, mid, jy * 0.35f, mid, jy) }
            drawLine(path, c.ancestorLine, LineStyle.SOLID, progress, c.background)
        }
        drawLine(Path().apply { moveTo(mid, jy); lineTo(mid, size.height) }, c.line, LineStyle.SOLID, progress, c.background)
        if (progress > 0.5f) junction(Offset(mid, jy), c.line, c.background)
    })

    // Brothers and sisters branch from the same line.
    val siblings = FamilyMap.siblings(graph, person.id)
    if (siblings.isNotEmpty()) {
        Box(Modifier.fillMaxWidth().drawBehind {
            drawLine(Path().apply { moveTo(size.width / 2, 0f); lineTo(size.width / 2, size.height) }, c.line, LineStyle.SOLID, 1f, c.background)
        }) {
            Row(Modifier.fillMaxWidth()) {
                Spacer(Modifier.weight(1f))
                Spacer(Modifier.width(CoupleGap))
                Box(Modifier.weight(1f)) {
                    val label = if (showSiblings) "Hide siblings" else if (siblings.size == 1) "1 sibling" else "${siblings.size} siblings"
                    MapPill(label, showSiblings, "showSiblings") { vm.toggle("siblings") }
                }
            }
        }
        AnimatedVisibility(showSiblings, enter = mapEnter(ctx.reduced), exit = mapExit(ctx.reduced)) {
            SiblingBand(ctx, person, siblings)
        }
    }
    DescentLine(ctx, height = 20.dp)
}

/** Siblings two to a row either side of the line they share with the person in focus, each on its own branch. */
@Composable
private fun SiblingBand(ctx: MapContext, person: Person, siblings: List<Person>) {
    val c = MapTheme.colors
    val parentIds = ctx.graph.parentsOf(person.id).map { it.id }.toSet()
    fun half(s: Person) = ctx.graph.parentsOf(s.id).map { it.id }.toSet() != parentIds
    val progress = rememberDrawIn(ctx.reduced)
    Column {
        siblings.chunked(2).forEach { pair ->
            Row(
                Modifier.fillMaxWidth().height(IntrinsicSize.Min).drawBehind {
                    val mid = size.width / 2
                    val y = size.height / 2
                    val slot = (size.width - CoupleGap.toPx()) / 2
                    drawLine(Path().apply { moveTo(mid, 0f); lineTo(mid, size.height) }, c.line, LineStyle.SOLID, 1f, c.background)
                    pair.forEachIndexed { i, s ->
                        val edge = if (i == 0) slot else slot + CoupleGap.toPx()
                        val style = if (half(s)) LineStyle.DASHED else LineStyle.SOLID
                        drawLine(Path().apply { moveTo(mid, y); lineTo(edge, y) }, c.line, style, progress, c.background)
                    }
                }.padding(vertical = 4.dp),
            ) {
                pair.forEachIndexed { i, s ->
                    if (i == 1) Spacer(Modifier.width(CoupleGap))
                    PersonNode(ctx, s, NodeRole.SIBLING, Modifier.weight(1f).fillMaxHeight(), caption = if (half(s)) "Half-sibling" else "Sibling", compact = true)
                }
                if (pair.size == 1) {
                    Spacer(Modifier.width(CoupleGap))
                    Spacer(Modifier.weight(1f))
                }
            }
        }
    }
}

/** The line straight down the middle into the person in focus. */
@Composable
private fun DescentLine(ctx: MapContext, height: Dp, dashed: Boolean = false) {
    val c = MapTheme.colors
    val progress = rememberDrawIn(ctx.reduced)
    Box(Modifier.fillMaxWidth().height(height).drawBehind {
        drawLine(Path().apply { moveTo(size.width / 2, 0f); lineTo(size.width / 2, size.height) }, c.line,
            if (dashed) LineStyle.DASHED else LineStyle.SOLID, progress, c.background)
    })
}

/**
 * The person in focus: a large monogram resting on a nameplate, their name in the register's serif, life years, work
 * ready, their research gaps when gaps are on, and Open profile.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Nameplate(
    ctx: MapContext,
    person: Person,
    onOpenProfile: () -> Unit,
    onAddParent: () -> Unit,
    onAddBirth: () -> Unit,
    onAddOtherParent: () -> Unit,
    onMarkDone: () -> Unit,
) {
    val c = MapTheme.colors
    val gaps = FamilyMap.gaps(ctx.graph, person)
    val ready = ctx.ready(person)
    val monogram = 84.dp
    Box(Modifier.fillMaxWidth().testTag("mapFocus")) {
        Surface(
            shape = RoundedCornerShape(28.dp),
            color = c.nameplate,
            border = BorderStroke(1.dp, (if (ready) c.ready else c.line).copy(alpha = 0.45f)),
            modifier = Modifier.fillMaxWidth().padding(top = monogram / 2),
        ) {
            Column(
                Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, top = monogram / 2 + 10.dp, bottom = 16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                // A fine rule either side of what this page is about.
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.width(24.dp).height(1.dp).background(c.line.copy(alpha = 0.6f)))
                    Text(if (person.isRoot) "STARTING PERSON" else "IN FOCUS", style = MapType.generation, color = c.label,
                        modifier = Modifier.padding(horizontal = 10.dp))
                    Box(Modifier.width(24.dp).height(1.dp).background(c.line.copy(alpha = 0.6f)))
                }
                Spacer(Modifier.size(6.dp))
                Text(person.displayName, style = MapType.focusName, color = c.ink, textAlign = TextAlign.Center,
                    modifier = Modifier.semantics { heading() })
                Text(ctx.years(person), style = MaterialTheme.typography.bodyMedium, color = c.inkMuted, textAlign = TextAlign.Center)
                if (ready) ReadyMark(Modifier.padding(top = 10.dp), large = true)
                AnimatedVisibility(ctx.gapsOn && gaps.isNotEmpty(), enter = mapEnter(ctx.reduced), exit = mapExit(ctx.reduced)) {
                    FlowRow(
                        Modifier.padding(top = 12.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        gaps.forEach { gap ->
                            val action: (() -> Unit)? = when (gap) {
                                MapGap.NO_PARENT -> onAddParent
                                MapGap.ONE_PARENT -> onAddOtherParent
                                MapGap.BIRTH_MISSING -> onAddBirth
                                MapGap.CHILDREN_NOT_REVIEWED -> null
                                MapGap.NOT_DONE -> onMarkDone
                                MapGap.REVIEW_DUE -> onMarkDone
                            }
                            Surface(
                                onClick = { action?.invoke() }, enabled = action != null,
                                shape = RoundedCornerShape(50), color = Color.Transparent,
                                border = BorderStroke(1.dp, c.gap.copy(alpha = 0.8f)),
                                modifier = Modifier.heightIn(min = 40.dp).testTag("gap-${gap.name}"),
                            ) {
                                Row(Modifier.padding(horizontal = 12.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                                    if (action != null) {
                                        Icon(when (gap) { MapGap.BIRTH_MISSING -> Icons.Filled.Cake; MapGap.NOT_DONE, MapGap.REVIEW_DUE -> Icons.Filled.Check; else -> Icons.Filled.Add },
                                            contentDescription = null, tint = c.gap, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(6.dp))
                                    }
                                    Text(
                                        when (gap) {
                                            MapGap.NO_PARENT -> "Add missing parent"
                                            MapGap.ONE_PARENT -> "One parent linked · add the other"
                                            MapGap.BIRTH_MISSING -> "Birth date missing · add"
                                            MapGap.CHILDREN_NOT_REVIEWED -> gap.label
                                            MapGap.NOT_DONE -> "Not marked done · mark done"
                                            MapGap.REVIEW_DUE -> "Yearly review due · checked today"
                                        },
                                        style = MaterialTheme.typography.labelLarge, color = c.gap,
                                    )
                                }
                            }
                        }
                    }
                }
                Button(
                    onClick = onOpenProfile,
                    shape = RoundedCornerShape(50),
                    colors = ButtonDefaults.buttonColors(containerColor = c.ink, contentColor = c.nameplate),
                    modifier = Modifier.padding(top = 14.dp).heightIn(min = 48.dp).testTag("openProfile"),
                ) {
                    Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Open profile")
                }
            }
        }
        // The monogram sits on the plate's top edge, where the line of descent arrives, in a soft halo.
        Box(
            Modifier.align(Alignment.TopCenter).size(monogram + 28.dp).drawBehind {
                drawCircle(Brush.radialGradient(listOf(c.halo, Color.Transparent)), radius = size.minDimension / 2)
            },
            contentAlignment = Alignment.Center,
        ) {
            Box(Modifier.size(monogram).background(c.nameplate, CircleShape)) {
                Monogram(person, monogram, ancestor = false, ready = ready)
            }
        }
    }
}

/**
 * The person's families, each a partner joined by a marriage line (dashed when never recorded as a spouse) and the
 * children hanging from the couple. The first family is open; the rest open on request. Large families show six
 * children until "Show all".
 */
@Composable
private fun FamiliesSection(ctx: MapContext, person: Person, open: List<String>, allChildren: List<String>, showGrandchildren: Boolean, vm: FamilyMapViewModel) {
    val graph = ctx.graph
    val c = MapTheme.colors
    val families = FamilyMap.families(graph, person.id)
    val progress = rememberDrawIn(ctx.reduced)
    // From the middle of the nameplate, a curve across to the line the families hang from.
    Box(Modifier.fillMaxWidth().height(30.dp).drawBehind {
        val path = Path().apply {
            moveTo(size.width / 2, 0f)
            cubicTo(size.width / 2, size.height * 0.7f, Rail.focus.toPx(), size.height * 0.3f, Rail.focus.toPx(), size.height)
        }
        drawLine(path, c.line, if (families.isEmpty()) LineStyle.DASHED else LineStyle.SOLID, progress, c.background)
    })
    if (families.isEmpty()) {
        val state = FamilyMap.childrenState(graph, person)
        RailRow(listOf(VLine(Rail.focus, Span.TOP, LineStyle.DASHED)), Branch(Rail.focus, Rail.partnerStart, LineStyle.DASHED), start = Rail.partnerStart) {
            Column {
                Text("CHILDREN", style = MapType.generation, color = c.label, modifier = Modifier.padding(bottom = 4.dp).semantics { heading() })
                EmptyBranch(state.label, isGap = state == ChildrenState.NOT_REVIEWED || state == ChildrenState.MORE, gapsOn = ctx.gapsOn, tag = "childrenState")
            }
        }
        return
    }
    val anyGrandchildren = families.any { f -> f.children.any { graph.childrenOf(it.id).isNotEmpty() } }
    RailRow(listOf(VLine(Rail.focus, Span.FULL)), null, start = Rail.partnerStart) {
        Text(if (families.size == 1) "FAMILY" else "FAMILIES", style = MapType.generation, color = c.label, modifier = Modifier.semantics { heading() })
    }
    if (anyGrandchildren) {
        RailRow(listOf(VLine(Rail.focus, Span.FULL)), null, start = Rail.partnerStart - 8.dp) {
            MapPill(if (showGrandchildren) "Hide grandchildren" else "Show grandchildren", showGrandchildren, "showGrandchildren") { vm.toggle("grandchildren") }
        }
    }
    families.forEachIndexed { index, family ->
        val isOpen = index == 0 || family.key in open
        FamilyBlock(
            ctx, person, family, isOpen, family.key in allChildren, showGrandchildren, last = index == families.lastIndex,
            onToggle = { vm.toggleIn("families", family.key) }, onAll = { vm.toggleIn("allChildren", family.key) }, canClose = index > 0,
        )
    }
}

/** One row of the families with the lines it carries; the lines run edge to edge so rows join without gaps. */
@Composable
private fun RailRow(lines: List<VLine>, branch: Branch?, start: Dp, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    val c = MapTheme.colors
    val progress = rememberDrawIn(LocalReducedMotion.current)
    Box(modifier.fillMaxWidth().rails(lines, branch, c.line, c.background, progress).padding(start = start, top = 4.dp, bottom = 4.dp)) {
        content()
    }
}

/** Reduced motion, for rows deep in the families that are not handed the map's context. */
private val LocalReducedMotion = staticCompositionLocalOf { false }

@Composable
private fun FamilyBlock(
    ctx: MapContext, person: Person, family: MapFamily, open: Boolean, all: Boolean, showGrandchildren: Boolean, last: Boolean,
    onToggle: () -> Unit, onAll: () -> Unit, canClose: Boolean,
) {
    val c = MapTheme.colors
    val partner = family.partner
    val title = when {
        partner == null -> "Children with no other parent linked"
        family.spouseLink != null -> "Family with ${partner.displayName}" + (family.spouseLink?.marriageDateText?.let { " · married $it" } ?: "")
        else -> "Children with ${partner.displayName} · not recorded as a spouse"
    }
    val count = family.children.size
    val partnerLine = when {
        partner == null -> LineStyle.SOLID
        family.spouseLink != null -> LineStyle.DOUBLE
        else -> LineStyle.DASHED
    }
    // The line from the person in focus runs on past this family unless it is the last.
    val focusPast = if (last) emptyList() else listOf(VLine(Rail.focus, Span.FULL))
    val shown = if (all || count <= CHILDREN_SHOWN) family.children else family.children.take(CHILDREN_SHOWN)
    val truncated = count > shown.size || (all && count > CHILDREN_SHOWN)

    Column(Modifier.testTag("family-${family.key}")) {
        // The heading. Closed, or with no partner, it is also where the family leaves the line.
        val headingIsUnion = !open || partner == null
        RailRow(
            lines = when {
                !headingIsUnion -> listOf(VLine(Rail.focus, Span.FULL))
                last -> listOf(VLine(Rail.focus, Span.TOP))
                else -> listOf(VLine(Rail.focus, Span.FULL))
            } + (if (open && partner == null && count > 0) listOf(VLine(Rail.children, Span.BOTTOM)) else emptyList()),
            branch = if (headingIsUnion) Branch(Rail.focus, Rail.partnerStart - 6.dp, if (open) LineStyle.SOLID else partnerLine,
                junctionAt = if (open && partner == null && count > 0) Rail.children else null) else null,
            start = Rail.partnerStart,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(title, style = MaterialTheme.typography.labelLarge, color = c.inkMuted,
                    modifier = Modifier.weight(1f).semantics { heading() }, maxLines = 2, overflow = TextOverflow.Ellipsis)
                if (canClose || !open) {
                    TextButton(onClick = onToggle, modifier = Modifier.heightIn(min = 48.dp).testTag("toggle-${family.key}")) {
                        Text(if (open) "Hide" else if (count == 0) "Show family" else if (count == 1) "Show 1 child" else "Show $count children")
                        Icon(if (open) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore, contentDescription = null)
                    }
                }
            }
        }
        AnimatedVisibility(open, enter = mapEnter(ctx.reduced), exit = mapExit(ctx.reduced)) {
            Column {
                if (partner != null) {
                    // The partner on the marriage line; the children descend from the junction on it.
                    RailRow(
                        lines = (if (last) listOf(VLine(Rail.focus, Span.TOP)) else focusPast) +
                            (if (count > 0) listOf(VLine(Rail.children, Span.BOTTOM)) else emptyList()),
                        branch = Branch(Rail.focus, Rail.partnerStart, partnerLine, junctionAt = if (count > 0) Rail.children else null),
                        start = Rail.partnerStart,
                    ) {
                        PersonNode(ctx, partner, NodeRole.PARTNER, Modifier.fillMaxWidth(), caption = if (family.spouseLink != null) "Spouse" else "Other parent")
                    }
                }
                if (count == 0) {
                    val state = FamilyMap.childrenState(ctx.graph, person)
                    RailRow(focusPast, null, start = Rail.childStart) {
                        EmptyBranch(
                            if (state == ChildrenState.RECORDED) "No children recorded with ${partner?.displayName ?: "this partner"}" else state.label,
                            isGap = state == ChildrenState.NOT_REVIEWED || state == ChildrenState.MORE, gapsOn = ctx.gapsOn,
                        )
                    }
                } else {
                    shown.forEachIndexed { i, child ->
                        val lastChild = i == shown.lastIndex && !truncated
                        val kids = ctx.graph.childrenOf(child.id)
                        val childLine = VLine(Rail.children, if (lastChild) Span.TOP else Span.FULL)
                        RailRow(
                            lines = focusPast + childLine + (if (showGrandchildren && kids.isNotEmpty()) listOf(VLine(Rail.grandchildren, Span.BOTTOM)) else emptyList()),
                            branch = Branch(Rail.children, Rail.childStart),
                            start = Rail.childStart,
                        ) {
                            PersonNode(ctx, child, NodeRole.DESCENDANT, Modifier.fillMaxWidth())
                        }
                        if (kids.isNotEmpty()) {
                            AnimatedVisibility(showGrandchildren, enter = mapEnter(ctx.reduced), exit = mapExit(ctx.reduced)) {
                                Column {
                                    kids.forEachIndexed { k, kid ->
                                        RailRow(
                                            lines = focusPast + (if (lastChild) emptyList() else listOf(VLine(Rail.children, Span.FULL))) +
                                                VLine(Rail.grandchildren, if (k == kids.lastIndex) Span.TOP else Span.FULL),
                                            branch = Branch(Rail.grandchildren, Rail.grandchildStart),
                                            start = Rail.grandchildStart,
                                        ) {
                                            PersonNode(ctx, kid, NodeRole.DESCENDANT, Modifier.fillMaxWidth(), compact = true)
                                        }
                                    }
                                }
                            }
                        }
                    }
                    if (count > CHILDREN_SHOWN) {
                        // More children than shown: the line runs on, dashed, to the button that shows them.
                        RailRow(
                            lines = focusPast + VLine(Rail.children, Span.TOP, if (all) LineStyle.SOLID else LineStyle.DASHED),
                            branch = Branch(Rail.children, Rail.childStart - 4.dp, if (all) LineStyle.SOLID else LineStyle.DASHED),
                            start = Rail.childStart - 8.dp,
                        ) {
                            TextButton(onClick = onAll, modifier = Modifier.heightIn(min = 48.dp).testTag("all-${family.key}")) {
                                Text(if (all) "Show fewer" else "Show all $count children")
                            }
                        }
                    }
                }
            }
        }
        if (!last) RailRow(focusPast, null, start = 0.dp) { Spacer(Modifier.height(6.dp)) }
    }
}

/** Reveal or hide a part of the map: a quiet pill that says what it does. */
@Composable
private fun MapToggle(label: String, open: Boolean, tag: String, onClick: () -> Unit) {
    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) { MapPill(label, open, tag, onClick) }
}

@Composable
private fun MapPill(label: String, open: Boolean, tag: String, onClick: () -> Unit) {
    val c = MapTheme.colors
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(50),
        color = c.background,
        contentColor = c.label,
        border = BorderStroke(1.dp, c.line.copy(alpha = 0.6f)),
        modifier = Modifier.padding(vertical = 4.dp).heightIn(min = 48.dp).testTag(tag),
    ) {
        Row(Modifier.padding(horizontal = 14.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(if (open) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text(label, style = MaterialTheme.typography.labelLarge)
        }
    }
}

/** What the marks on the map mean. */
@Composable
private fun Legend(modifier: Modifier = Modifier) {
    val c = MapTheme.colors
    @Composable
    fun Sample(style: LineStyle, color: Color, text: String) {
        Row(Modifier.fillMaxWidth().padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.width(32.dp).height(12.dp).drawBehind {
                drawLine(Path().apply { moveTo(0f, size.height / 2); lineTo(size.width, size.height / 2) }, color, style, 1f, c.nameplate)
            })
            Spacer(Modifier.width(12.dp))
            Text(text, style = MaterialTheme.typography.bodySmall, color = c.inkMuted)
        }
    }
    Surface(shape = RoundedCornerShape(20.dp), color = c.nameplate, modifier = modifier.fillMaxWidth().testTag("mapLegend")) {
        Column(Modifier.padding(16.dp)) {
            Text("KEY", style = MapType.generation, color = c.label, modifier = Modifier.padding(bottom = 6.dp).semantics { heading() })
            Row(Modifier.fillMaxWidth().padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.width(32.dp), contentAlignment = Alignment.Center) { Box(Modifier.size(14.dp).border(2.5.dp, c.ready, CircleShape)) }
                Spacer(Modifier.width(12.dp))
                Text("Work ready to do", style = MaterialTheme.typography.bodySmall, color = c.inkMuted)
            }
            Sample(LineStyle.SOLID, c.line, "Parent and child")
            Sample(LineStyle.DOUBLE, c.line, "Married")
            Sample(LineStyle.DASHED, c.line, "Parent not recorded as a spouse, a half-sibling, or more to show")
            Row(Modifier.fillMaxWidth().padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.width(32.dp), contentAlignment = Alignment.Center) { Box(Modifier.size(8.dp).background(c.gap, CircleShape)) }
                Spacer(Modifier.width(12.dp))
                Text("A research gap, with Research gaps on", style = MaterialTheme.typography.bodySmall, color = c.inkMuted)
            }
        }
    }
}
