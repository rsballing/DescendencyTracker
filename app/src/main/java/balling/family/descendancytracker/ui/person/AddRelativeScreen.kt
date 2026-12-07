package balling.family.descendancytracker.ui.person

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import balling.family.descendancytracker.core.model.FamilyGraph
import balling.family.descendancytracker.core.model.Person
import balling.family.descendancytracker.core.rules.PeopleFilters
import balling.family.descendancytracker.core.rules.RelationshipRules
import balling.family.descendancytracker.core.rules.ValidationException
import balling.family.descendancytracker.data.Relation
import balling.family.descendancytracker.ui.LocalAppActions
import balling.family.descendancytracker.ui.Routes
import balling.family.descendancytracker.ui.editor.Candidate
import balling.family.descendancytracker.ui.editor.RelativePicker

/**
 * Add parent, Add child and Add spouse from the person screen, laid out like the New person screen's Add relationship:
 * the relationship as chips (preset, but changeable), a search, "Create … as new …", and people to link. Linking checks
 * the relationship rules first and says what is wrong in place. Creating opens the New person screen for the relative,
 * already named and linked; Back from it returns to the person.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddRelativeScreen(personId: Long, relation: Relation, vm: PersonViewModel = hiltViewModel()) {
    LaunchedEffect(personId) { vm.setPerson(personId) }
    val state by vm.state.collectAsStateWithLifecycle()
    val actions = LocalAppActions.current
    val person = state.person
    val graph = state.graph
    var copyChildren by rememberSaveable { mutableStateOf(false) }
    // A spouse confirmed to have no children is not offered as the other parent.
    val spouses = remember(graph, personId) { graph.spousesOf(personId).filterNot { it.confirmedNoChildren } }
    val children = remember(graph, personId) { graph.childrenOf(personId) }
    // A new child is also the spouse's child by default when there is exactly one spouse.
    val mirror = remember(spouses) { mutableStateMapOf<Long, Boolean>().apply { spouses.forEach { put(it.id, spouses.size == 1) } } }
    val mirrorIds = { mirror.filterValues { it }.keys.toList() }
    val name = person?.displayName ?: ""

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text("Add relative", maxLines = 1)
                        if (name.isNotEmpty()) Text("to $name", style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                },
                navigationIcon = { IconButton(onClick = { actions.back() }) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back") } },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface),
            )
        },
    ) { padding ->
        if (person == null) return@Scaffold
        Column(
            Modifier.padding(padding).consumeWindowInsets(padding).imePadding().fillMaxSize()
                .verticalScroll(rememberScrollState()).padding(16.dp).testTag("addRelativeScreen"),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            RelativePicker(
                personName = name,
                initialRelation = relation,
                barred = { r -> barredReason(person, r) ?: twoParents(graph, personId, r) },
                suggestions = { r -> if (r == Relation.PARENT) parentSuggestions(graph, listOf(personId), graph.parentsOf(personId).map { it.id }) else emptyList() },
                candidates = { r, query -> candidates(graph, personId, r, query) },
                onLink = { r, otherId ->
                    check(graph, personId, r, otherId) ?: run {
                        vm.linkExisting(r, otherId, if (r == Relation.CHILD) mirrorIds() else emptyList(), r == Relation.SPOUSE && copyChildren) {
                            actions.message(it, null, null)
                        }
                        actions.back()
                        null
                    }
                },
                onCreate = { r, typed ->
                    actions.nav.navigate(
                        Routes.editor(
                            relation = r.name, relativeId = personId,
                            mirror = if (r == Relation.CHILD) mirrorIds() else emptyList(),
                            copyChildren = r == Relation.SPOUSE && copyChildren, arm = true, name = typed,
                        )
                    ) {
                        // Back from the new relative returns to the person, not to this picker.
                        popUpTo(Routes.ADD_RELATIVE_PATTERN) { inclusive = true }
                    }
                },
                options = { r ->
                    if (r == Relation.CHILD) spouses.forEach { spouse ->
                        SwitchRow("Also a child of ${spouse.displayName}", mirror[spouse.id] == true) { mirror[spouse.id] = it }
                    }
                    if (r == Relation.SPOUSE && children.isNotEmpty()) {
                        SwitchRow("Also make the spouse a parent of ${if (children.size == 1) children[0].displayName else "${children.size} children"}", copyChildren) { copyChildren = it }
                    }
                },
            )
        }
    }
}

/** Why no one can be added as [person]'s [relation]: confirmed to have none. Null when someone can. */
internal fun barredReason(person: Person, relation: Relation): String? = when (relation) {
    Relation.PARENT -> null
    Relation.CHILD -> RelationshipRules.noChildrenReason(person)
    Relation.SPOUSE -> RelationshipRules.noSpouseReason(person)
}

/** A third parent cannot be added. */
private fun twoParents(graph: FamilyGraph, personId: Long, relation: Relation): String? =
    if (relation == Relation.PARENT && graph.parentsOf(personId).size >= 2) "${graph.person(personId)?.displayName} already has two parents." else null

/**
 * For a person with one parent linked ([parents]), that parent's spouses: the likely other parent, so they need not be
 * searched for. Leaves out [excluded] people and anyone confirmed to have no children.
 */
internal fun parentSuggestions(graph: FamilyGraph, excluded: List<Long>, parents: List<Long>): List<Candidate> {
    if (parents.size != 1) return emptyList()
    val parent = graph.person(parents[0]) ?: return emptyList()
    return graph.spousesOf(parent.id).filter { it.id !in excluded && it.id !in parents && !it.confirmedNoChildren }
        .map { Candidate(it.id, it.displayName, listOfNotNull("Spouse of ${parent.displayName}", it.lifeSpan.ifEmpty { null }, it.fsPid).joinToString(" · ")) }
}

/** Everyone who could be this [relation], best matches for [query] first: not the person, not already linked so. */
private fun candidates(graph: FamilyGraph, personId: Long, relation: Relation, query: String): List<Candidate> {
    val excluded = setOf(personId) + when (relation) {
        Relation.PARENT -> graph.parentsOf(personId).map { it.id }
        Relation.CHILD -> graph.childrenOf(personId).map { it.id }
        Relation.SPOUSE -> graph.spousesOf(personId).map { it.id }
    }
    return graph.people.asSequence()
        .filter { it.id !in excluded && PeopleFilters.matches(it, query) }
        .take(40)
        .map { Candidate(it.id, it.displayName, listOfNotNull(it.lifeSpan.ifEmpty { null }, it.fsPid).joinToString(" · ")) }
        .toList()
}

/** Why [otherId] cannot be this person's [relation] under the relationship rules, or null. */
private fun check(graph: FamilyGraph, personId: Long, relation: Relation, otherId: Long): String? = try {
    when (relation) {
        Relation.PARENT -> RelationshipRules.validateParentChild(graph, parentId = otherId, childId = personId)
        Relation.CHILD -> RelationshipRules.validateParentChild(graph, parentId = personId, childId = otherId)
        Relation.SPOUSE -> RelationshipRules.validateSpouse(graph, personId, otherId)
    }
    null
} catch (e: ValidationException) {
    e.message
}

@Composable
private fun SwitchRow(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 48.dp).toggleable(checked, role = Role.Switch, onValueChange = onChange),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, modifier = Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = null)
    }
}
