package balling.family.descendancytracker.ui.editor

import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import balling.family.descendancytracker.data.Relation
import balling.family.descendancytracker.ui.components.ChoiceChip

/**
 * Parent, Spouse or Child from the edited person's side, then an existing person to link or a new one to create. A new
 * relative opens in its own editor; Back from it returns here with the link in place. The New person screen and the
 * person screen's Add parent, Add child and Add spouse all use this, so adding a relative looks the same everywhere.
 * [options] adds choices that depend on the relationship, such as also making a new child the spouse's child.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun RelativePicker(
    personName: String,
    candidates: (Relation, String) -> List<Candidate>,
    onLink: (Relation, Long) -> String?,
    onCreate: (Relation, String) -> Unit,
    initialRelation: Relation? = null,
    /** Why no one may be added as this relation (confirmed to have none), or null. */
    barred: (Relation) -> String? = { null },
    /** People most likely to be this relation, offered first: for a parent, the spouses of the parent already linked. */
    suggestions: (Relation) -> List<Candidate> = { emptyList() },
    options: @Composable (Relation) -> Unit = {},
) {
    var relation by rememberSaveable { mutableStateOf(initialRelation) }
    var query by rememberSaveable { mutableStateOf("") }
    var problem by remember { mutableStateOf<String?>(null) }
    Text("Who is being added to $personName?", style = MaterialTheme.typography.titleMedium)
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Relation.entries.forEach { r ->
            ChoiceChip(r.label, selected = relation == r, onClick = { relation = r; problem = null }, modifier = Modifier.testTag("relation-${r.name}"))
        }
    }
    val chosen = relation
    if (chosen == null) {
        Text(
            "Choose whether the other person is $personName’s parent, spouse or child.",
            style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        return
    }
    barred(chosen)?.let { why ->
        Text(why, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.error,
            modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite }.testTag("relationshipBarred"))
        return
    }
    val noun = chosen.label.lowercase()
    options(chosen)
    val suggested = remember(chosen) { suggestions(chosen) }
    if (suggested.isNotEmpty()) {
        Text("Suggested", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = MaterialTheme.colorScheme.secondaryContainer,
            modifier = Modifier.testTag("suggestedRelatives"),
        ) {
            Column {
                suggested.forEachIndexed { i, c ->
                    if (i > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    Row(
                        Modifier.fillMaxWidth().heightIn(min = 56.dp)
                            .clickable(onClickLabel = "Link as $noun", role = Role.Button) { problem = onLink(chosen, c.id) }
                            .padding(horizontal = 16.dp, vertical = 6.dp)
                            .testTag("suggested-${c.id}"),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(c.name, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSecondaryContainer)
                            if (c.details.isNotEmpty()) Text(c.details, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSecondaryContainer)
                        }
                        Icon(Icons.Filled.Link, contentDescription = null, tint = MaterialTheme.colorScheme.onSecondaryContainer)
                    }
                }
            }
        }
    }
    OutlinedTextField(
        query, { query = it; problem = null },
        label = { Text("Find $personName’s $noun") },
        leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words, imeAction = ImeAction.Search),
        modifier = Modifier.fillMaxWidth().testTag("relationshipSearch"),
    )
    problem?.let {
        Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.semantics { liveRegion = LiveRegionMode.Assertive }.testTag("relationshipError"))
    }
    OutlinedButton(
        onClick = { onCreate(chosen, query) },
        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("createRelative"),
    ) {
        Icon(Icons.Filled.PersonAdd, contentDescription = null, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(8.dp))
        Text(if (query.isBlank()) "Create a new $noun" else "Create “${query.trim()}” as new $noun", maxLines = 2, overflow = TextOverflow.Ellipsis)
    }
    val matches = remember(chosen, query) { candidates(chosen, query) }
    Text(
        if (matches.isEmpty()) "No one in your tree matches." else "Or link someone already in your tree",
        style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier.border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(12.dp)),
    ) {
        Column {
            matches.forEachIndexed { i, c ->
                if (i > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Row(
                    Modifier.fillMaxWidth().heightIn(min = 56.dp)
                        .clickable(onClickLabel = "Link as $noun", role = Role.Button) { problem = onLink(chosen, c.id) }
                        .padding(horizontal = 16.dp, vertical = 6.dp)
                        .testTag("candidate-${c.id}"),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(c.name, style = MaterialTheme.typography.bodyLarge)
                        if (c.details.isNotEmpty()) Text(c.details, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Icon(Icons.Filled.Link, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}
