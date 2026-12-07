package balling.family.descendancytracker.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import balling.family.descendancytracker.ui.theme.AppTheme

/** An amber check with the word "Ready". It looks the same in every theme; amber is used for nothing else. */
@Composable
fun ReadyBadge(modifier: Modifier = Modifier) {
    val app = AppTheme.colors
    Row(
        modifier.background(app.readyContainer, RoundedCornerShape(50))
            .padding(start = 3.dp, end = 10.dp, top = 3.dp, bottom = 3.dp)
            .semantics(mergeDescendants = true) { contentDescription = "Work ready" },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(20.dp).background(app.readyCheck, CircleShape), contentAlignment = Alignment.Center) {
            Icon(Icons.Filled.Check, contentDescription = null, tint = app.onReadyCheck, modifier = Modifier.size(14.dp))
        }
        Spacer(Modifier.width(5.dp))
        Text("Ready", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold, color = app.onReadyContainer)
    }
}

/** "3 people ready" on the root card: the amber disc colour, so it reads on any theme's card. */
@Composable
fun ReadyCountPill(count: Int, modifier: Modifier = Modifier) {
    val app = AppTheme.colors
    Row(
        modifier.background(app.readyCheck, RoundedCornerShape(50)).padding(start = 4.dp, end = 10.dp, top = 2.dp, bottom = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Filled.Check, contentDescription = null, tint = app.onReadyCheck, modifier = Modifier.size(16.dp))
        Spacer(Modifier.width(4.dp))
        Text(
            if (count == 1) "1 person ready" else "$count people ready",
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
            color = app.onReadyCheck,
        )
    }
}
