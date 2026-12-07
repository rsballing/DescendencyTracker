package balling.family.descendancytracker.ui.capture

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import balling.family.descendancytracker.core.capture.CaptureField
import balling.family.descendancytracker.core.capture.CapturePlan
import balling.family.descendancytracker.core.capture.ReviewItem

/** Lists each recognised fact and its target field; one tap fills every ticked fact. */
@Composable
fun ReviewCard(plan: CapturePlan.Review, onApply: (List<ReviewItem>) -> Unit, onCancel: () -> Unit) {
    val ticked = remember(plan) { mutableStateListOf(*plan.items.map { it.ticked }.toTypedArray()) }
    Column(Modifier.padding(20.dp)) {
        Text("Review captured text", style = MaterialTheme.typography.titleLarge)
        if (plan.items.any { !it.ticked }) {
            Text(
                "Unticked items would replace a value or compete for the same field.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Column(Modifier.heightIn(max = 360.dp).verticalScroll(rememberScrollState()).padding(vertical = 8.dp)) {
            plan.items.forEachIndexed { i, item ->
                Row(
                    Modifier.fillMaxWidth().heightIn(min = 56.dp)
                        .toggleable(value = ticked[i], role = Role.Checkbox, onValueChange = { ticked[i] = it }),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Checkbox(checked = ticked[i], onCheckedChange = null)
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(item.field.label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                        Text(item.value, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
                        item.oldValue?.let {
                            Text("Replaces: $it", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                        }
                    }
                }
            }
        }
        if (plan.links.isNotEmpty()) {
            Text(
                "Also adds ${plan.links.size} record link${if (plan.links.size > 1) "s" else ""}",
                style = MaterialTheme.typography.bodySmall,
            )
        }
        Row(Modifier.fillMaxWidth().padding(top = 12.dp), horizontalArrangement = Arrangement.End) {
            TextButton(onClick = onCancel) { Text("Cancel") }
            Spacer(Modifier.width(8.dp))
            Button(onClick = { onApply(plan.items.filterIndexed { i, _ -> ticked[i] }) }) {
                Text("Fill ${ticked.count { it }}")
            }
        }
    }
}

/** Free text with no notes field armed: the user picks where it goes. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AskWhereCard(text: String, onPick: (CaptureField) -> Unit, onCancel: () -> Unit) {
    Column(Modifier.padding(20.dp)) {
        Text("Where should this go?", style = MaterialTheme.typography.titleLarge)
        Text(
            "“$text”",
            style = MaterialTheme.typography.bodyMedium,
            maxLines = 4,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(vertical = 8.dp),
        )
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            CaptureField.entries.filter { it.armable }.forEach { field ->
                AssistChip(onClick = { onPick(field) }, label = { Text(field.label) }, modifier = Modifier.heightIn(min = 48.dp))
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
            TextButton(onClick = onCancel) { Text("Cancel") }
        }
    }
}

/** Text arrived with nothing armed. */
@Composable
fun NoSessionCard(text: String, onNewPerson: () -> Unit, onOpenApp: () -> Unit, onCancel: () -> Unit) {
    Column(Modifier.padding(20.dp)) {
        Text("No field is waiting for text", style = MaterialTheme.typography.titleLarge)
        Text(
            "Arm a field with its capture icon in DescendancyTracker first, or start a new person from this text.",
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.padding(vertical = 8.dp),
        )
        Text("“$text”", style = MaterialTheme.typography.bodySmall, maxLines = 3, overflow = TextOverflow.Ellipsis)
        Row(Modifier.fillMaxWidth().padding(top = 12.dp), horizontalArrangement = Arrangement.End) {
            TextButton(onClick = onCancel) { Text("Cancel") }
            TextButton(onClick = onOpenApp) { Text("Open app") }
            Button(onClick = onNewPerson) { Text("New person") }
        }
    }
}

@Composable
fun MessageCard(title: String, body: String, onClose: () -> Unit) {
    Column(Modifier.padding(20.dp)) {
        Text(title, style = MaterialTheme.typography.titleLarge)
        Text(body, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(vertical = 8.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
            TextButton(onClick = onClose) { Text("Close") }
        }
    }
}
