package balling.family.descendancytracker.ui.person

import balling.family.descendancytracker.core.model.ChildrenListed
import balling.family.descendancytracker.core.rules.ReviewDue
import balling.family.descendancytracker.ui.components.openFamilySearch
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.layout.offset
import androidx.compose.material.icons.filled.AddCircle
import androidx.compose.material3.rememberTooltipState
import androidx.compose.material3.PlainTooltip
import androidx.compose.material3.TooltipAnchorPosition
import androidx.compose.material3.TooltipDefaults
import androidx.compose.material3.TooltipBox
import balling.family.descendancytracker.ui.components.reviewText
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.foundation.background
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ChildCare
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Elderly
import kotlinx.coroutines.launch
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.foundation.lazy.rememberLazyListState
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.ui.platform.testTag
import androidx.compose.material.icons.filled.Diversity3
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.BottomAppBar
import androidx.compose.material3.Card
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.key.utf16CodePoint
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import balling.family.descendancytracker.core.model.OrdinanceKind
import balling.family.descendancytracker.core.model.Person
import balling.family.descendancytracker.core.model.SpouseLink
import balling.family.descendancytracker.core.model.StatusChoice
import balling.family.descendancytracker.core.rules.DateOrder
import balling.family.descendancytracker.core.rules.DateSuggestions
import balling.family.descendancytracker.core.rules.DateText
import java.time.Year
import balling.family.descendancytracker.core.rules.Pids
import balling.family.descendancytracker.data.Relation
import balling.family.descendancytracker.ui.LocalAppActions
import balling.family.descendancytracker.ui.Routes
import balling.family.descendancytracker.ui.components.DateInputField
import balling.family.descendancytracker.ui.components.rememberDateFocusChain
import balling.family.descendancytracker.ui.components.EmptyState
import balling.family.descendancytracker.ui.components.SectionHeader
import balling.family.descendancytracker.ui.components.StatusChip
import balling.family.descendancytracker.ui.components.OrdinanceTiles
import balling.family.descendancytracker.ui.components.SpouseSealingSheet
import balling.family.descendancytracker.core.rules.SpouseSealings
import androidx.compose.ui.platform.LocalConfiguration
import balling.family.descendancytracker.ui.components.StatusSheet

private sealed interface StatusTarget {
    data class Personal(val kind: OrdinanceKind) : StatusTarget
    data class Sealing(val linkId: Long, val spouseName: String) : StatusTarget
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PersonScreen(
    personId: Long,
    embedded: Boolean = false,
    onOpenRelative: ((Long) -> Unit)? = null,
    vm: PersonViewModel = hiltViewModel(),
) {
    LaunchedEffect(personId) { vm.setPerson(personId) }
    val state by vm.state.collectAsStateWithLifecycle()
    val actions = LocalAppActions.current
    val context = LocalContext.current
    val openRelative = onOpenRelative ?: actions::openPerson
    var statusTarget by remember { mutableStateOf<StatusTarget?>(null) }
    var focusedKind by rememberSaveable { mutableStateOf(OrdinanceKind.BAPTISM) }
    var showDetails by remember { mutableStateOf(false) }
    var showSealings by remember { mutableStateOf(false) }
    var editingDatesOf by rememberSaveable { mutableStateOf<Long?>(null) }
    var menuOpen by remember { mutableStateOf(false) }
    val focus = remember { FocusRequester() }

    val person = state.person
    if (person == null) {
        if (state.loaded) EmptyState("Person not found", "This person may have been deleted.")
        return
    }
    LaunchedEffect(person.id) { runCatching { focus.requestFocus() } }

    Scaffold(
        modifier = Modifier
            .focusRequester(focus)
            .focusable()
            .onKeyEvent { event ->
                // Hardware-keyboard status shortcuts (C, O, R, B, 1, 2, 5, 0, N, U) act on the focused ordinance.
                if (event.type != KeyEventType.KeyDown) return@onKeyEvent false
                when (event.key) {
                    Key.DirectionRight -> { focusedKind = OrdinanceKind.personal[(OrdinanceKind.personal.indexOf(focusedKind) + 1) % 5]; true }
                    Key.DirectionLeft -> { focusedKind = OrdinanceKind.personal[(OrdinanceKind.personal.indexOf(focusedKind) + 4) % 5]; true }
                    else -> StatusChoice.forShortcut(event.utf16CodePoint.toChar())?.let { vm.setOrdinance(focusedKind, it); true } ?: false
                }
            },
        topBar = {
            TopAppBar(
                title = { Text(person.displayName, maxLines = 1) },
                actions = {
                    if (!embedded) {
                        IconButton(onClick = { actions.home() }, modifier = Modifier.testTag("homeToPeople")) {
                            Icon(Icons.Filled.Home, contentDescription = "Back to People")
                        }
                    }
                    IconButton(onClick = { actions.nav.navigate(Routes.familyMap(person.id)) }, modifier = Modifier.testTag("viewFamilyMap")) {
                        Icon(Icons.Filled.Diversity3, contentDescription = "View family map")
                    }
                },
                navigationIcon = {
                    if (!embedded) IconButton(onClick = { actions.back() }) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back") }
                },
            )
        },
        bottomBar = {
            BottomAppBar {
                // Pictures, the same ones the header counts use; a small plus marks the add buttons.
                ActionButton("Edit", Icons.Filled.Edit, plus = false) { actions.nav.navigate(Routes.editor(personId = person.id)) }
                ActionButton("Add parent", Icons.Filled.Elderly) { actions.nav.navigate(Routes.addRelative(person.id, Relation.PARENT.name)) }
                ActionButton("Add child", Icons.Filled.ChildCare, blocked = barredReason(person, Relation.CHILD)) { actions.nav.navigate(Routes.addRelative(person.id, Relation.CHILD.name)) }
                ActionButton("Add spouse", Icons.Filled.Favorite, blocked = barredReason(person, Relation.SPOUSE)) { actions.nav.navigate(Routes.addRelative(person.id, Relation.SPOUSE.name)) }
                IconButton(onClick = { menuOpen = true }) { Icon(Icons.Filled.MoreVert, contentDescription = "More") }
                DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                    DropdownMenuItem(text = { Text("Set as root") }, enabled = !person.isRoot, onClick = { menuOpen = false; vm.setRoot() })
                    DropdownMenuItem(text = { Text(if (state.pinned) "Unpin" else "Pin") }, onClick = { menuOpen = false; vm.togglePin() })
                    DropdownMenuItem(text = { Text("View family map") }, onClick = { menuOpen = false; actions.nav.navigate(Routes.familyMap(person.id)) })
                    DropdownMenuItem(text = { Text("Trees") }, onClick = { menuOpen = false; actions.nav.navigate(Routes.tree(person.id)) })
                    DropdownMenuItem(text = { Text("Details") }, onClick = { menuOpen = false; showDetails = true })
                    DropdownMenuItem(text = { Text("Delete") }, onClick = {
                        menuOpen = false
                        val id = person.id
                        vm.delete {
                            actions.message("Deleted ${person.displayName}", "Undo") { vm.restore(id) }
                            if (!embedded) actions.back()
                        }
                    })
                }
            }
        },
    ) { padding ->
        val listState = rememberLazyListState()
        val scope = rememberCoroutineScope()
        // Where each relatives section starts in the list, for the count buttons in the header.
        val parentsAt = 2
        val spousesAt = parentsAt + 1 + maxOf(1, state.parents.size)
        val childrenAt = spousesAt + 1 + maxOf(1, state.spouses.size)
        LazyColumn(Modifier.padding(padding).fillMaxSize(), state = listState) {
            item {
                HeaderCard(
                    state,
                    onCopied = { actions.message("Copied $it", null, null) },
                    onJump = { index -> scope.launch { listState.animateScrollToItem(index) } },
                    sections = Triple(parentsAt, spousesAt, childrenAt),
                    onReviewedAgain = { vm.reviewedAgain() },
                )
            }
            item {
                SectionHeader("Ordinances")
                OrdinanceChips(state, focusedKind) { kind ->
                    if (kind == OrdinanceKind.SEALED_TO_SPOUSE) showSealings = true
                    else { focusedKind = kind; statusTarget = StatusTarget.Personal(kind) }
                }
            }
            item { SectionHeader("Parents") }
            if (state.parents.isEmpty()) item { HintRow("No parents recorded") }
            items(state.parents, key = { "p${it.link.id}" }) { card ->
                RelativeCardView(card.person, null, onOpen = { openRelative(card.person.id) }, onRemove = { vm.removeParentLink(card.link.id) })
            }
            item { SectionHeader("Spouses") }
            if (state.spouses.isEmpty()) item { HintRow(if (person.confirmedNoSpouse) "Confirmed no spouse" else "No spouses recorded") }
            items(state.spouses, key = { "s${it.link.id}" }) { card ->
                RelativeCardView(
                    card.spouse,
                    "Married ${card.link.marriageDateText ?: "—"}" + (card.link.sealingStatusDate?.let { " · Sealing status $it" } ?: ""),
                    onOpen = { openRelative(card.spouse.id) },
                    onRemove = { vm.removeSpouseLink(card.link.id) },
                    extra = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            StatusChip(card.link.sealing.choice, label = "Sealed", compact = true, onClick = {
                                statusTarget = StatusTarget.Sealing(card.link.id, card.spouse.displayName)
                            })
                            TextButton(onClick = { editingDatesOf = if (editingDatesOf == card.link.id) null else card.link.id }) { Text("Dates") }
                        }
                        if (editingDatesOf == card.link.id) {
                            SpouseDates(
                                card.link, state.dateOrder,
                                marriageYear = DateSuggestions.marriageYear(
                                    listOf(person, card.spouse).mapNotNull { DateText.extractYear(it.birthDateText) }.minOrNull()
                                ),
                                onMarriage = { vm.setMarriageDate(card.link.id, it) },
                                onSealing = { vm.setSealingStatusDate(card.link.id, it) },
                                onClose = { editingDatesOf = null },
                            )
                        }
                    },
                )
            }
            item { SectionHeader("Children") }
            if (state.children.isEmpty()) item { HintRow(if (person.confirmedNoChildren) "Confirmed no children" else "No children recorded") }
            items(state.children, key = { "c${it.link.id}" }) { card ->
                RelativeCardView(card.person, null, onOpen = { openRelative(card.person.id) }, onRemove = { vm.removeParentLink(card.link.id) })
            }
            if (!person.confirmedNoChildren) when (person.childrenListed) {
                ChildrenListed.MORE -> item { HintRow("More children to find") }
                ChildrenListed.ALL -> if (state.children.isNotEmpty()) item { HintRow("All children listed") }
                ChildrenListed.UNKNOWN -> Unit
            }
            item { LifeDetails(person) }
            if (state.links.isNotEmpty()) {
                item { SectionHeader("Online records") }
                items(state.links, key = { "l${it.id}" }) { link ->
                    Row(
                        Modifier.fillMaxWidth().heightIn(min = 48.dp).padding(horizontal = 16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(link.site.label, style = MaterialTheme.typography.labelMedium)
                            Text(link.value, style = MaterialTheme.typography.bodySmall, maxLines = 1)
                        }
                        if (Pids.isUrl(link.value)) {
                            IconButton(onClick = { openUrl(context, link.value) }) { Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = "Open ${link.site.label} record") }
                        }
                        IconButton(onClick = { vm.removeExternalLink(link.id) }) { Icon(Icons.Filled.Close, contentDescription = "Remove link") }
                    }
                }
            }
            if (!person.notes.isNullOrBlank() || !state.ordinances?.notes.isNullOrBlank()) {
                item {
                    SectionHeader("Notes")
                    person.notes?.let { Text(it, modifier = Modifier.padding(horizontal = 16.dp)) }
                    state.ordinances?.notes?.let { Text("Ordinances: $it", modifier = Modifier.padding(16.dp), style = MaterialTheme.typography.bodySmall) }
                }
            }
            item { Spacer(Modifier.size(24.dp)) }
        }
    }

    when (val target = statusTarget) {
        is StatusTarget.Personal -> StatusSheet(
            title = target.kind.label, subtitle = person.displayName,
            current = state.ordinances?.get(target.kind)?.choice,
            onPick = { vm.setOrdinance(target.kind, it) }, onDismiss = { statusTarget = null },
        )
        is StatusTarget.Sealing -> StatusSheet(
            title = "Sealed to spouse", subtitle = "${person.displayName} and ${target.spouseName}",
            current = state.spouses.firstOrNull { it.link.id == target.linkId }?.link?.sealing?.choice,
            onPick = { vm.setSpouseSealing(target.linkId, it) }, onDismiss = { statusTarget = null },
        )
        null -> Unit
    }
    if (showDetails) EligibilitySheet(state) { showDetails = false }
    if (showSealings) {
        SpouseSealingSheet(
            personName = person.displayName,
            sealings = SpouseSealings.of(state.graph, person.id),
            confirmedNoSpouse = person.confirmedNoSpouse,
            onPick = { sealing -> showSealings = false; statusTarget = StatusTarget.Sealing(sealing.linkId, sealing.spouseName) },
            onAddSpouse = { actions.nav.navigate(Routes.addRelative(person.id, Relation.SPOUSE.name)) },
            onDismiss = { showSealings = false },
        )
    }
}

/**
 * A picture-only bottom-bar button, one quarter of the bar each; [label] is what TalkBack reads. A [blocked] button is
 * faded, and tapping it only says why.
 */
@Composable
private fun RowScope.ActionButton(label: String, icon: androidx.compose.ui.graphics.vector.ImageVector, plus: Boolean = true, blocked: String? = null, onClick: () -> Unit) {
    val actions = LocalAppActions.current
    Box(
        Modifier.weight(1f).heightIn(min = 56.dp)
            .clickable(onClickLabel = if (blocked == null) label else "Say why not", role = Role.Button) {
                if (blocked == null) onClick() else actions.message(blocked, null, null)
            }
            .semantics { contentDescription = label; if (blocked != null) stateDescription = "Not available" }.testTag("action-$label"),
        contentAlignment = Alignment.Center,
    ) {
        Box(Modifier.alpha(if (blocked == null) 1f else 0.38f)) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(28.dp))
            if (plus) {
                Icon(
                    Icons.Filled.AddCircle, contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.align(Alignment.BottomEnd).offset(x = 6.dp, y = 4.dp).size(16.dp)
                        .background(MaterialTheme.colorScheme.surfaceContainer, CircleShape),
                )
            }
        }
    }
}

/**
 * The name; years, sex and PID on one line; parents, spouses and children as count buttons that jump to their
 * section; and one line saying how far the research has got.
 */
@OptIn(ExperimentalFoundationApi::class, ExperimentalLayoutApi::class)
@Composable
private fun HeaderCard(
    state: PersonUiState,
    onCopied: (String) -> Unit,
    onJump: (Int) -> Unit,
    sections: Triple<Int, Int, Int>,
    onReviewedAgain: () -> Unit = {},
) {
    val person = state.person ?: return
    val context = LocalContext.current
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    Card(Modifier.fillMaxWidth().padding(16.dp)) {
        Column(Modifier.padding(16.dp)) {
            Text(person.displayName, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold)
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                itemVerticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.testTag("headerFacts"),
            ) {
                val facts = listOfNotNull(person.lifeSpan.ifEmpty { null }, person.sex.label.takeIf { person.sex.name != "UNKNOWN" })
                if (facts.isNotEmpty()) Text(facts.joinToString(" · "), style = MaterialTheme.typography.bodyMedium)
                person.fsPid?.let { pid ->
                    // Tap opens the person in FamilySearch (the app when installed); long-press copies the PID.
                    Text(
                        pid,
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier
                            .heightIn(min = 32.dp)
                            .background(MaterialTheme.colorScheme.primaryContainer, RoundedCornerShape(8.dp))
                            .semantics { contentDescription = "PID $pid. Tap to open in FamilySearch, long-press to copy" }
                            .combinedClickable(
                                onClickLabel = "Open in FamilySearch",
                                onClick = { openFamilySearch(context, pid) },
                                onLongClickLabel = "Copy PID",
                                onLongClick = {
                                    context.getSystemService(ClipboardManager::class.java)?.setPrimaryClip(ClipData.newPlainText("PID", pid))
                                    onCopied(pid)
                                },
                            )
                            .testTag("headerPid")
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                    )
                }
            }
            state.kinship?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.primary) }
            Spacer(Modifier.size(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                RelativeCount(Icons.Filled.Elderly, state.parents.size, "parent", "parents", confirmedNone = false, tag = "countParents") { onJump(sections.first) }
                RelativeCount(Icons.Filled.Favorite, state.spouses.size, "spouse", "spouses", person.confirmedNoSpouse, "countSpouses") { onJump(sections.second) }
                RelativeCount(Icons.Filled.ChildCare, state.children.size, "child", "children", person.confirmedNoChildren, "countChildren") { onJump(sections.third) }
            }
            Text(
                listOf(
                    reviewText(person.reviewedStatus, person.lastReviewedOn),
                    if (person.noMoreFindable) "Complete, no more findable" else "More may be findable",
                ).joinToString(" · "),
                style = MaterialTheme.typography.bodySmall,
                color = muted,
                modifier = Modifier.padding(top = 8.dp).testTag("headerResearch"),
            )
            if (ReviewDue.isDue(person)) {
                // Living and marked done over a year ago.
                Row(Modifier.fillMaxWidth().testTag("headerReviewDue"), verticalAlignment = Alignment.CenterVertically) {
                    Text("Yearly review due: check for new marriages, children or a death.", style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error, modifier = Modifier.weight(1f))
                    TextButton(onClick = onReviewedAgain, modifier = Modifier.testTag("headerReviewedAgain")) { Text("Checked today") }
                }
            }
        }
    }
}

/** A picture of the relative with "×N"; a confirmed none shows a tick. Tapping jumps to that section. */
@Composable
private fun RelativeCount(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    count: Int,
    one: String,
    many: String,
    confirmedNone: Boolean,
    tag: String,
    onClick: () -> Unit,
) {
    val spoken = when {
        count == 0 && confirmedNone -> "No $many, confirmed"
        count == 1 -> "1 $one"
        else -> "$count $many"
    }
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(8.dp),
        color = MaterialTheme.colorScheme.surfaceVariant,
        modifier = Modifier.heightIn(min = 48.dp).testTag(tag).clearAndSetSemantics {
            contentDescription = spoken
            role = Role.Button
            onClick(label = "Show $many") { onClick(); true }
        },
    ) {
        Row(Modifier.padding(horizontal = 12.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(4.dp))
            Text("×$count", style = MaterialTheme.typography.labelLarge)
            if (count == 0 && confirmedNone) {
                Spacer(Modifier.width(2.dp))
                Icon(Icons.Filled.Check, contentDescription = null, modifier = Modifier.size(16.dp))
            }
        }
    }
}

/** The five personal ordinances as one row of same-size tiles; tap one to set its status. */
@Composable
private fun OrdinanceChips(state: PersonUiState, focused: OrdinanceKind, onTap: (OrdinanceKind) -> Unit) {
    val ordinances = state.ordinances ?: return
    val person = state.person ?: return
    OrdinanceTiles(
        ordinances, onTap, Modifier.padding(horizontal = 16.dp),
        focused = focused.takeIf { LocalConfiguration.current.keyboard == android.content.res.Configuration.KEYBOARD_QWERTY },
        spouseSealings = SpouseSealings.of(state.graph, person.id),
        confirmedNoSpouse = person.confirmedNoSpouse,
    )
}

@Composable
private fun RelativeCardView(
    person: Person,
    subtitle: String?,
    onOpen: () -> Unit,
    onRemove: () -> Unit,
    extra: (@Composable () -> Unit)? = null,
) {
    var menu by remember { mutableStateOf(false) }
    Card(onClick = onOpen, modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp)) {
        Row(Modifier.padding(start = 16.dp, top = 8.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(person.displayName, style = MaterialTheme.typography.titleMedium)
                Text(
                    listOfNotNull(person.lifeSpan.ifEmpty { null }, person.fsPid, subtitle).joinToString(" · "),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                extra?.invoke()
            }
            IconButton(onClick = { menu = true }) { Icon(Icons.Filled.MoreVert, contentDescription = "Options for ${person.displayName}") }
            DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                DropdownMenuItem(text = { Text("Remove relationship") }, onClick = { menu = false; onRemove() })
            }
        }
    }
}

private enum class SpouseDate { MARRIAGE, SEALING }

/** Marriage and sealing status dates typed in place; each is saved when its field loses focus or on Next/Done. */
@Composable
private fun SpouseDates(link: SpouseLink, order: DateOrder, marriageYear: Int?, onMarriage: (String) -> Unit, onSealing: (String) -> Unit, onClose: () -> Unit) {
    var marriage by remember(link.id) { mutableStateOf(link.marriageDateText.orEmpty()) }
    var sealing by remember(link.id) { mutableStateOf(link.sealingStatusDate.orEmpty()) }
    val chain = rememberDateFocusChain(SpouseDate.entries)
    LaunchedEffect(link.id) { chain.requester(SpouseDate.MARRIAGE).requestFocus() }
    Column(Modifier.padding(end = 16.dp, top = 4.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        DateInputField(
            "Marriage date", marriage, { marriage = it }, order, chain, SpouseDate.MARRIAGE,
            suggestedYear = marriageYear,
            onCommit = { marriage = it; if (it != link.marriageDateText.orEmpty()) onMarriage(it) },
        )
        DateInputField(
            "Sealing status date", sealing, { sealing = it }, order, chain, SpouseDate.SEALING,
            suggestedYear = Year.now().value,
            onCommit = { sealing = it; if (it != link.sealingStatusDate.orEmpty()) onSealing(it) },
        )
        TextButton(onClick = onClose, modifier = Modifier.align(Alignment.End)) { Text("Done") }
    }
}

@Composable
private fun HintRow(text: String) {
    Text(text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp))
}

@Composable
private fun LifeDetails(person: Person) {
    SectionHeader("Life details")
    Column(Modifier.padding(horizontal = 16.dp)) {
        DetailLine("Born", person.birthDateText, person.birthDatePrecision.label, person.birthPlace)
        if (!person.isLiving) DetailLine("Died", person.deathDateText, person.deathDatePrecision.label, person.deathPlace)
    }
}

@Composable
private fun DetailLine(label: String, date: String?, precision: String, place: String?) {
    Row(Modifier.padding(vertical = 4.dp)) {
        Text(label, style = MaterialTheme.typography.labelLarge, modifier = Modifier.width(56.dp))
        Column {
            Text(date?.let { "$it ($precision)" } ?: "—")
            place?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun EligibilitySheet(state: PersonUiState, onDismiss: () -> Unit) {
    ModalBottomSheet(onDismissRequest = onDismiss) {
        LazyColumn(Modifier.padding(horizontal = 16.dp).navigationBarsPadding()) {
            item { Text("Eligibility", style = MaterialTheme.typography.titleLarge) }
            items(state.eligibility) { row ->
                Column(Modifier.padding(vertical = 8.dp)) {
                    Text(
                        if (row.relatedPersonName.isBlank()) row.kind.label else "${row.kind.label} — ${row.relatedPersonName}",
                        style = MaterialTheme.typography.titleSmall,
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text("Recorded", style = MaterialTheme.typography.labelSmall)
                        StatusChip(row.recordedStatus)
                        Text("Suggested", style = MaterialTheme.typography.labelSmall)
                        StatusChip(row.suggestedStatus)
                    }
                    Text(row.reason, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            item { Spacer(Modifier.size(24.dp)) }
        }
    }
}

fun openUrl(context: android.content.Context, url: String) {
    val full = if (url.startsWith("http")) url else "https://$url"
    runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(full)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
}
