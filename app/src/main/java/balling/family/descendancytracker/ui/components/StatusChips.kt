package balling.family.descendancytracker.ui.components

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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import balling.family.descendancytracker.core.model.OrdinanceStatus
import balling.family.descendancytracker.core.model.StatusChoice
import balling.family.descendancytracker.ui.theme.LocalDarkTheme
import balling.family.descendancytracker.ui.theme.onStatusColor
import balling.family.descendancytracker.ui.theme.statusColor

/** A colour-coded status chip that always carries its word, so colour is never the only signal. */
@Composable
fun StatusChip(
    choice: StatusChoice,
    modifier: Modifier = Modifier,
    label: String? = null,
    selected: Boolean = false,
    compact: Boolean = false,
    onClick: (() -> Unit)? = null,
) {
    val color = statusColor(choice, LocalDarkTheme.current)
    val text = label?.let { "$it: ${choice.label}" } ?: choice.label
    val onColor = onStatusColor(color)
    val content: @Composable () -> Unit = {
        Row(
            Modifier.padding(horizontal = if (compact) 8.dp else 12.dp, vertical = if (compact) 4.dp else 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(Modifier.size(8.dp).background(if (selected) onColor else color, CircleShape))
            Spacer(Modifier.width(6.dp))
            Text(
                text,
                style = if (compact) MaterialTheme.typography.labelSmall else MaterialTheme.typography.labelLarge,
                color = if (selected) onColor else color,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            )
        }
    }
    val shape = RoundedCornerShape(8.dp)
    val container = if (selected) color else color.copy(alpha = 0.12f)
    val border = BorderStroke(1.dp, color.copy(alpha = if (selected) 1f else 0.5f))
    val described = modifier.semantics { contentDescription = text }
    if (onClick != null) {
        Surface(onClick = onClick, shape = shape, color = container, border = border, modifier = described.heightIn(min = if (compact) 32.dp else 48.dp)) {
            Box(contentAlignment = Alignment.Center) { content() }
        }
    } else {
        Surface(shape = shape, color = container, border = border, modifier = described) { content() }
    }
}

@Composable
fun StatusChip(status: OrdinanceStatus, modifier: Modifier = Modifier, compact: Boolean = true) =
    StatusChip(StatusChoice.of(status), modifier, compact = compact)
