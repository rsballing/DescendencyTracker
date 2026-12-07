package balling.family.descendancytracker.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.clickable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import balling.family.descendancytracker.core.model.OrdinanceKind
import balling.family.descendancytracker.core.rules.SpouseSealing

/**
 * Every marriage's sealing, one row each: a person can be sealed to more than one spouse, and each sealing has its
 * own status, so each row opens the status picker for that marriage. With no spouse, says so and offers to add one.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SpouseSealingSheet(
    personName: String,
    sealings: List<SpouseSealing>,
    confirmedNoSpouse: Boolean,
    onPick: (SpouseSealing) -> Unit,
    onAddSpouse: (() -> Unit)?,
    onDismiss: () -> Unit,
) {
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(bottom = 24.dp).navigationBarsPadding()) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(48.dp).background(MaterialTheme.colorScheme.surfaceContainerHighest, CircleShape), contentAlignment = Alignment.Center) {
                    Icon(OrdinanceKind.SEALED_TO_SPOUSE.icon(), contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Spacer(Modifier.width(14.dp))
                Column {
                    Text("Sealed to spouse", style = MaterialTheme.typography.titleLarge, modifier = Modifier.semantics { heading() })
                    Text(
                        if (sealings.size > 1) "$personName · ${sealings.size} marriages, each sealed separately" else personName,
                        style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            Spacer(Modifier.size(16.dp))
            if (sealings.isEmpty()) {
                Text(
                    if (confirmedNoSpouse) "Not applicable: $personName is confirmed to have had no spouse."
                    else "Not applicable yet: no spouse is recorded. A sealing to a spouse is kept with each marriage, so add the spouse first.",
                    style = MaterialTheme.typography.bodyLarge,
                )
                if (onAddSpouse != null && !confirmedNoSpouse) {
                    OutlinedButton(onClick = { onDismiss(); onAddSpouse() }, modifier = Modifier.padding(top = 12.dp).fillMaxWidth().heightIn(min = 48.dp)) {
                        Icon(Icons.Filled.Add, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text("Add spouse")
                    }
                }
                return@Column
            }
            Surface(shape = RoundedCornerShape(12.dp), color = MaterialTheme.colorScheme.surfaceContainerLow) {
                Column {
                    sealings.forEachIndexed { i, sealing ->
                        if (i > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        SealingRow(sealing) { onPick(sealing) }
                    }
                }
            }
        }
    }
}

/** One marriage: the spouse, the marriage and status dates, and the sealing's status in its tile colour. */
@Composable
fun SealingRow(sealing: SpouseSealing, onClick: () -> Unit) {
    val colors = groupColors(sealing.choice.group)
    Row(
        Modifier.fillMaxWidth().heightIn(min = 64.dp)
            .clickable(onClickLabel = "Change sealing to ${sealing.spouseName}", role = Role.Button, onClick = onClick)
            .padding(start = 16.dp, end = 8.dp, top = 8.dp, bottom = 8.dp)
            .testTag("sealing-${sealing.linkId}"),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(sealing.spouseName, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
            val dates = listOfNotNull(sealing.marriageDate?.let { "Married $it" }, sealing.statusDate?.let { "Status $it" }).joinToString(" · ")
            if (dates.isNotEmpty()) Text(dates, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Surface(shape = RoundedCornerShape(8.dp), color = colors.container) {
            Text(sealing.choice.label, color = colors.content, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold,
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp))
        }
        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
