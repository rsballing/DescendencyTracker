package balling.family.descendancytracker.ui.components

import android.content.res.Configuration
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import balling.family.descendancytracker.core.model.OrdinanceKind
import balling.family.descendancytracker.core.model.StatusChoice

/** The words each choice shows in the sheet: plain phrases rather than codes. */
private val StatusChoice.sheetLabel: String
    get() = when (this) {
        StatusChoice.COMPLETE -> "Complete"
        StatusChoice.OPEN -> "Open"
        StatusChoice.RESERVED -> "Reserved"
        StatusChoice.BLOCKED_110 -> "Waiting 110 years"
        StatusChoice.SOON_1Y -> "Within 1 year"
        StatusChoice.SOON_2Y -> "Within 2 years"
        StatusChoice.SOON_5Y -> "Within 5 years"
        StatusChoice.SOON_10Y -> "Within 10 years"
        StatusChoice.NOT_APPLICABLE -> "Not applicable"
        StatusChoice.UNKNOWN -> "Unknown"
    }

/**
 * Picking an ordinance status. The two everyday answers, Open and Complete, are large buttons in their tile colours;
 * the in-between states are grouped below as smaller choices. The current one carries a check and an outline, and a
 * tap picks and closes. With a hardware keyboard each choice also shows its shortcut letter.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun StatusSheet(
    title: String,
    subtitle: String?,
    current: StatusChoice?,
    onPick: (StatusChoice) -> Unit,
    onDismiss: () -> Unit,
    kind: OrdinanceKind? = OrdinanceKind.entries.firstOrNull { it.label.equals(title, ignoreCase = true) },
) {
    val keyboard = LocalConfiguration.current.keyboard == Configuration.KEYBOARD_QWERTY
    val pick: (StatusChoice) -> Unit = { onPick(it); onDismiss() }
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(
            Modifier.fillMaxWidth().verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp).padding(bottom = 24.dp).navigationBarsPadding(),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (kind != null) {
                    val colors = groupColors((current ?: StatusChoice.UNKNOWN).group)
                    Box(Modifier.size(48.dp).background(colors.container, CircleShape), contentAlignment = Alignment.Center) {
                        Icon(kind.icon(), contentDescription = null, tint = colors.content)
                    }
                    Spacer(Modifier.width(14.dp))
                }
                Column(Modifier.weight(1f)) {
                    Text(title, style = MaterialTheme.typography.titleLarge, modifier = Modifier.semantics { heading() })
                    val now = current?.let { "Now: ${it.sheetLabel}" }
                    listOfNotNull(subtitle, now).joinToString(" · ").ifEmpty { null }?.let {
                        Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
            Spacer(Modifier.size(20.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                BigChoice(StatusChoice.OPEN, Icons.Filled.LockOpen, current, keyboard, pick, Modifier.weight(1f))
                BigChoice(StatusChoice.COMPLETE, Icons.Filled.CheckCircle, current, keyboard, pick, Modifier.weight(1f))
            }
            GroupTitle("Reserved or not yet available")
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(StatusChoice.RESERVED, StatusChoice.SOON_1Y, StatusChoice.SOON_2Y, StatusChoice.SOON_5Y, StatusChoice.SOON_10Y, StatusChoice.BLOCKED_110)
                    .forEach { SmallChoice(it, current, keyboard, pick) }
            }
            GroupTitle("Other")
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(StatusChoice.NOT_APPLICABLE, StatusChoice.UNKNOWN).forEach { SmallChoice(it, current, keyboard, pick) }
            }
        }
    }
}

@Composable
private fun GroupTitle(text: String) {
    Text(
        text, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(top = 20.dp, bottom = 8.dp).semantics { heading() },
    )
}

/** Every choice reads to TalkBack as its full status name, selected or not, so it can be found by that name. */
private fun Modifier.choiceSemantics(choice: StatusChoice, isCurrent: Boolean, pick: (StatusChoice) -> Unit) =
    clearAndSetSemantics {
        contentDescription = choice.label
        selected = isCurrent
        role = Role.RadioButton
        onClick { pick(choice); true }
    }

@Composable
private fun BigChoice(
    choice: StatusChoice, icon: ImageVector, current: StatusChoice?, keyboard: Boolean,
    pick: (StatusChoice) -> Unit, modifier: Modifier,
) {
    val colors = groupColors(choice.group)
    val isCurrent = choice == current
    Surface(
        onClick = { pick(choice) },
        shape = RoundedCornerShape(16.dp),
        color = colors.container,
        border = if (isCurrent) BorderStroke(3.dp, MaterialTheme.colorScheme.onSurface) else null,
        modifier = modifier.heightIn(min = 72.dp).choiceSemantics(choice, isCurrent, pick),
    ) {
        Row(Modifier.padding(horizontal = 16.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(if (isCurrent) Icons.Filled.Check else icon, contentDescription = null, tint = colors.content)
            Spacer(Modifier.width(10.dp))
            Column {
                Text(choice.sheetLabel, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, color = colors.content)
                if (keyboard) Text("Key ${choice.shortcut}", style = MaterialTheme.typography.labelSmall, color = colors.content)
            }
        }
    }
}

@Composable
private fun SmallChoice(choice: StatusChoice, current: StatusChoice?, keyboard: Boolean, pick: (StatusChoice) -> Unit) {
    val colors = groupColors(choice.group)
    val isCurrent = choice == current
    Surface(
        onClick = { pick(choice) },
        shape = RoundedCornerShape(12.dp),
        color = colors.container,
        border = if (isCurrent) BorderStroke(3.dp, MaterialTheme.colorScheme.onSurface) else colors.border?.let { BorderStroke(1.dp, it) },
        modifier = Modifier.heightIn(min = 48.dp).choiceSemantics(choice, isCurrent, pick),
    ) {
        Row(Modifier.padding(horizontal = 14.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            if (isCurrent) {
                Icon(Icons.Filled.Check, contentDescription = null, tint = colors.content, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
            }
            Text(choice.sheetLabel, style = MaterialTheme.typography.labelLarge, color = colors.content,
                fontWeight = if (isCurrent) FontWeight.SemiBold else FontWeight.Normal)
            if (keyboard) Text("  ${choice.shortcut}", style = MaterialTheme.typography.labelSmall, color = colors.content)
        }
    }
}
