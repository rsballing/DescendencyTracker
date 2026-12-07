package balling.family.descendancytracker.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.draw.alpha
import balling.family.descendancytracker.core.rules.SpouseSealing
import balling.family.descendancytracker.core.rules.SpouseSealings
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BackHand
import androidx.compose.material.icons.filled.Church
import androidx.compose.material.icons.filled.FamilyRestroom
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Spa
import androidx.compose.material.icons.filled.WaterDrop
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import balling.family.descendancytracker.core.model.OrdinanceKind
import balling.family.descendancytracker.core.model.PersonOrdinances
import balling.family.descendancytracker.core.model.StatusChoice
import balling.family.descendancytracker.ui.theme.AppTheme

/** A picture for each ordinance: water, hands, anointing, the temple, a family; a heart for sealing to a spouse. */
fun OrdinanceKind.icon(): ImageVector = when (this) {
    OrdinanceKind.BAPTISM -> Icons.Filled.WaterDrop
    OrdinanceKind.CONFIRMATION -> Icons.Filled.BackHand
    OrdinanceKind.INITIATORY -> Icons.Filled.Spa
    OrdinanceKind.ENDOWMENT -> Icons.Filled.Church
    OrdinanceKind.SEALED_TO_PARENTS -> Icons.Filled.FamilyRestroom
    OrdinanceKind.SEALED_TO_SPOUSE -> Icons.Filled.Favorite
}

/** The three colours a status shows in: open and available, complete, or anything in between. */
enum class StatusGroup { OPEN, COMPLETE, OTHER }

val StatusChoice.group: StatusGroup
    get() = when (this) {
        StatusChoice.OPEN -> StatusGroup.OPEN
        StatusChoice.COMPLETE -> StatusGroup.COMPLETE
        else -> StatusGroup.OTHER
    }

/** Short status words that fit a tile: the full word stays in what TalkBack reads. */
val StatusChoice.shortLabel: String
    get() = when (this) {
        StatusChoice.COMPLETE -> "Done"
        StatusChoice.OPEN -> "Open"
        StatusChoice.RESERVED -> "Reserved"
        StatusChoice.BLOCKED_110 -> "110 yr"
        StatusChoice.SOON_1Y -> "1 yr"
        StatusChoice.SOON_2Y -> "2 yr"
        StatusChoice.SOON_5Y -> "5 yr"
        StatusChoice.SOON_10Y -> "10 yr"
        StatusChoice.NOT_APPLICABLE -> "N/A"
        StatusChoice.UNKNOWN -> "Unknown"
    }

data class GroupColors(val container: Color, val content: Color, val border: Color?)

/** Amber for open (the colour of "Ready"), green for complete, a quiet neutral with an outline for the rest. */
@Composable
fun groupColors(group: StatusGroup): GroupColors {
    val app = AppTheme.colors
    val scheme = MaterialTheme.colorScheme
    return when (group) {
        StatusGroup.OPEN -> GroupColors(app.readyCheck, app.onReadyCheck, null)
        StatusGroup.COMPLETE -> GroupColors(app.completeTile, app.onCompleteTile, null)
        StatusGroup.OTHER -> GroupColors(scheme.surfaceContainerHighest, scheme.onSurfaceVariant, scheme.outlineVariant)
    }
}

/** Text that shrinks to fit a narrow tile rather than being cut off. */
@Composable
fun FitText(text: String, color: Color, maxSize: Int, modifier: Modifier = Modifier, weight: FontWeight = FontWeight.Normal) {
    BasicText(
        text,
        style = TextStyle(color = color, textAlign = TextAlign.Center, fontWeight = weight),
        maxLines = 1,
        autoSize = TextAutoSize.StepBased(minFontSize = 8.sp, maxFontSize = maxSize.sp, stepSize = 0.5.sp),
        modifier = modifier,
    )
}

/**
 * The five personal ordinances as same-size tiles in one row: the ordinance's picture and status word on the status
 * colour, the ordinance's name beneath. Tapping a tile opens the status sheet.
 */
@Composable
fun OrdinanceTiles(
    ordinances: PersonOrdinances,
    onTap: (OrdinanceKind) -> Unit,
    modifier: Modifier = Modifier,
    focused: OrdinanceKind? = null,
    spouseSealings: List<SpouseSealing>? = null,
    confirmedNoSpouse: Boolean = false,
) {
    // With the sixth tile the row is tighter, so the gaps narrow a little.
    Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(if (spouseSealings != null) 6.dp else 8.dp)) {
        OrdinanceKind.personal.forEach { kind ->
            OrdinanceTile(kind, ordinances[kind].choice, focused = kind == focused, onClick = { onTap(kind) }, modifier = Modifier.weight(1f))
        }
        if (spouseSealings != null) {
            SpouseSealingTile(spouseSealings, confirmedNoSpouse, onClick = { onTap(OrdinanceKind.SEALED_TO_SPOUSE) }, modifier = Modifier.weight(1f))
        }
    }
}

/**
 * Sealed to spouse. A person may be sealed to more than one spouse, so the tile sums up every marriage: the shared
 * status when they agree, otherwise how many are done, with a count badge when there is more than one. Open is shown
 * when any sealing is open, complete only when all are. Unmarried, the tile is greyed out and says so.
 */
@Composable
fun SpouseSealingTile(sealings: List<SpouseSealing>, confirmedNoSpouse: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val summary = SpouseSealings.summary(sealings.map { it.choice })
    val group = when {
        summary.none -> StatusGroup.OTHER
        summary.open > 0 -> StatusGroup.OPEN
        summary.complete == summary.count -> StatusGroup.COMPLETE
        else -> StatusGroup.OTHER
    }
    val colors = groupColors(group)
    val word = when {
        summary.none -> if (confirmedNoSpouse) "N/A" else "No spouse"
        summary.shared != null -> summary.shared!!.shortLabel
        else -> "${summary.complete}/${summary.count} done"
    }
    val state = when {
        summary.none -> if (confirmedNoSpouse) "Not applicable, confirmed no spouse" else "Not applicable, no spouse recorded"
        else -> sealings.joinToString("; ") { "${it.spouseName}: ${it.choice.label}" }
    }
    val kind = OrdinanceKind.SEALED_TO_SPOUSE
    Column(
        modifier
            .testTag("ordinance-${kind.name}")
            .clearAndSetSemantics {
                contentDescription = kind.label
                stateDescription = state
                role = Role.Button
                onClick(label = if (summary.none) "Show spouse sealings" else "Change spouse sealings") { onClick(); true }
            }
            .alpha(if (summary.none) 0.5f else 1f),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box {
            Surface(
                onClick = onClick,
                shape = RoundedCornerShape(12.dp),
                color = colors.container,
                border = colors.border?.let { BorderStroke(1.dp, it) },
                modifier = Modifier.fillMaxWidth().aspectRatio(0.9f).heightIn(min = 56.dp),
            ) {
                Column(Modifier.padding(4.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                    Icon(kind.icon(), contentDescription = null, tint = colors.content, modifier = Modifier.size(26.dp))
                    Spacer(Modifier.size(4.dp))
                    FitText(word, colors.content, maxSize = 13, weight = FontWeight.SemiBold)
                }
            }
            if (summary.count > 1) {
                Box(
                    Modifier.align(Alignment.TopEnd).padding(3.dp).size(18.dp)
                        .background(MaterialTheme.colorScheme.inverseSurface, CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    BasicText("${summary.count}", style = TextStyle(color = MaterialTheme.colorScheme.inverseOnSurface, fontSize = 11.sp, fontWeight = FontWeight.Bold))
                }
            }
        }
        Spacer(Modifier.size(4.dp))
        FitText(kind.shortName, MaterialTheme.colorScheme.onSurfaceVariant, maxSize = 12)
    }
}

@Composable
fun OrdinanceTile(kind: OrdinanceKind, choice: StatusChoice, focused: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val colors = groupColors(choice.group)
    Column(
        modifier
            .testTag("ordinance-${kind.name}")
            .clearAndSetSemantics {
                contentDescription = kind.label
                stateDescription = choice.label
                role = Role.Button
                onClick(label = "Change status") { onClick(); true }
            },
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Surface(
            onClick = onClick,
            shape = RoundedCornerShape(12.dp),
            color = colors.container,
            border = when {
                focused -> BorderStroke(3.dp, MaterialTheme.colorScheme.primary)
                colors.border != null -> BorderStroke(1.dp, colors.border)
                else -> null
            },
            modifier = Modifier.fillMaxWidth().aspectRatio(0.9f).heightIn(min = 56.dp),
        ) {
            Column(
                Modifier.padding(4.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                Icon(kind.icon(), contentDescription = null, tint = colors.content, modifier = Modifier.size(26.dp))
                Spacer(Modifier.size(4.dp))
                FitText(choice.shortLabel, colors.content, maxSize = 13, weight = FontWeight.SemiBold)
            }
        }
        Spacer(Modifier.size(4.dp))
        FitText(kind.shortName, MaterialTheme.colorScheme.onSurfaceVariant, maxSize = 12)
    }
}

/** Ordinance names short enough for a fifth of a phone's width. */
val OrdinanceKind.shortName: String
    get() = when (this) {
        OrdinanceKind.BAPTISM -> "Baptism"
        OrdinanceKind.CONFIRMATION -> "Confirm"
        OrdinanceKind.INITIATORY -> "Initiatory"
        OrdinanceKind.ENDOWMENT -> "Endow"
        OrdinanceKind.SEALED_TO_PARENTS -> "To parents"
        OrdinanceKind.SEALED_TO_SPOUSE -> "To spouse"
    }
