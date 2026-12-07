package balling.family.descendancytracker.ui.stats

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import balling.family.descendancytracker.core.rules.Achievement
import balling.family.descendancytracker.core.rules.FamilyStats
import balling.family.descendancytracker.core.rules.MonthCount
import balling.family.descendancytracker.core.rules.StreakHold
import balling.family.descendancytracker.core.rules.Streaks
import balling.family.descendancytracker.data.FamilyRepository
import balling.family.descendancytracker.ui.LocalAppActions
import balling.family.descendancytracker.ui.components.SectionHeader
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import java.time.format.DateTimeFormatter
import javax.inject.Inject

@HiltViewModel
class StatsViewModel @Inject constructor(repository: FamilyRepository) : ViewModel() {
    /** Null while being worked out. */
    val stats: StateFlow<FamilyStats?> = repository.graph.filterNotNull().map { FamilyStats.of(it) }.flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)
}

private val MONTH_YEAR = DateTimeFormatter.ofPattern("MMMM yyyy")
private val SHORT_MONTH_YEAR = DateTimeFormatter.ofPattern("MMM yyyy")
private val DAY = DateTimeFormatter.ofPattern("EEEE d MMMM")
private val MONTH_LETTER = DateTimeFormatter.ofPattern("MMMMM")

/** What has been entered and finished, this month, this year and in all, and the achievements reached. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StatsScreen(vm: StatsViewModel = hiltViewModel()) {
    val loaded by vm.stats.collectAsStateWithLifecycle()
    val actions = LocalAppActions.current
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Stats and achievements") },
                navigationIcon = { IconButton(onClick = { actions.back() }) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back") } },
            )
        },
    ) { padding ->
        val s = loaded ?: return@Scaffold
        Column(Modifier.padding(padding).fillMaxSize().verticalScroll(rememberScrollState()).testTag("statsScreen")) {
            SectionHeader("People entered")
            Block {
                Tiles("This month" to s.entered.month.grouped, "This year" to s.entered.year.grouped, "All time" to s.entered.all.grouped)
                Tiles("Today" to s.entered.today.grouped, "This week" to s.entered.week.grouped, "Last month" to s.lastMonth.grouped)
                MonthChart(s.months)
                Facts(
                    "Busiest month" to (s.bestMonth?.let { "${it.count.grouped} in ${it.month.format(SHORT_MONTH_YEAR)}" } ?: "—"),
                    "Days in a row now" to s.streak.current.grouped + if (s.streak.hold != null) " · on hold" else "",
                    "Longest run of days" to s.streak.longest.grouped,
                )
                s.streak.hold?.let { HoldCard(s.streak.current, it) }
                Text(
                    "A missed day does not end a run: enter ${Streaks.PER_MISSED_DAY} people for each day missed, within " +
                        "${Streaks.DAYS_TO_CATCH_UP} days of coming back.",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            SectionHeader("People done")
            Block {
                Tiles("This month" to s.done.month.grouped, "This year" to s.done.year.grouped, "All time" to s.done.all.grouped)
                Text(
                    "People whose review is marked Done, by the day it was marked.",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Facts("In progress" to s.inProgress.grouped)
            }
            SectionHeader("Ordinances")
            Block {
                Tiles(
                    "Ordinances complete" to s.ordinancesComplete.grouped,
                    "People all complete" to s.peopleOrdinancesComplete.grouped,
                    "People still to do" to s.peopleOrdinancesToDo.grouped,
                )
            }
            SectionHeader("Your tree")
            Block {
                Facts(
                    "Generations back" to s.generations.grouped,
                    "Direct ancestors" to s.ancestors.grouped,
                    "Marriages" to s.marriages.grouped,
                    "With a FamilySearch PID" to ofAll(s.withPid, s.entered.all),
                    "With both parents" to ofAll(s.withBothParents, s.entered.all),
                    "Earliest birth year" to (s.earliestBirthYear?.toString() ?: "—"),
                )
            }
            SectionHeader("Achievements")
            val achievements = s.achievements
            Block {
                Text(
                    "${achievements.sumOf { it.earned }} of ${achievements.sumOf { it.kind.tiers.size }} earned",
                    style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.testTag("achievementsEarned"),
                )
                achievements.filterNot { it.kind.years }.forEach { AchievementCard(it) }
                Text("Over the years", style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(top = 8.dp))
                achievements.filter { it.kind.years }.sortedBy { it.kind.ordinal }.forEach { AchievementCard(it) }
            }
            Spacer(Modifier.size(32.dp))
        }
    }
}

private val Int.grouped: String get() = "%,d".format(this)

private fun ofAll(part: Int, all: Int) = if (all == 0) "0" else "${part.grouped} (${part * 100L / all}%)"

@Composable
private fun Block(content: @Composable ColumnScope.() -> Unit) =
    Column(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(8.dp), content = content)

/** Numbers side by side, each with its label, read out together. */
@Composable
private fun Tiles(vararg tiles: Pair<String, String>) {
    Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        tiles.forEach { (label, value) ->
            Surface(
                shape = RoundedCornerShape(12.dp), color = MaterialTheme.colorScheme.surfaceContainerLow,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.weight(1f).fillMaxHeight().semantics(mergeDescendants = true) {},
            ) {
                Column(Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
                    Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    // Keeps the numbers level when one label takes two lines.
                    Spacer(Modifier.weight(1f))
                    Text(value, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}

@Composable
private fun Facts(vararg facts: Pair<String, String>) {
    Column {
        facts.forEachIndexed { i, (label, value) ->
            if (i > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Row(Modifier.fillMaxWidth().padding(vertical = 10.dp).semantics(mergeDescendants = true) {}) {
                Text(label, modifier = Modifier.weight(1f))
                Spacer(Modifier.width(12.dp))
                Text(value, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

/** A run of days that can still be kept, and what keeping it takes. */
@Composable
private fun HoldCard(days: Int, hold: StreakHold) {
    val missed = if (hold.missed == 1) "1 day missed" else "${hold.missed} days missed"
    Surface(
        shape = RoundedCornerShape(12.dp), color = MaterialTheme.colorScheme.secondaryContainer,
        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
        modifier = Modifier.fillMaxWidth().testTag("streakHold"),
    ) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Keep your run of $days ${if (days == 1) "day" else "days"}", style = MaterialTheme.typography.titleSmall)
            Text(
                hold.deadline?.let { "$missed. ${(hold.needed - hold.entered).grouped} more to enter by the end of ${it.format(DAY)}." }
                    ?: "$missed. Enter ${hold.needed.grouped} people within ${Streaks.DAYS_TO_CATCH_UP} days, starting with the day you enter the first.",
                style = MaterialTheme.typography.bodyMedium,
            )
            LinearProgressIndicator(
                progress = { hold.entered.toFloat() / hold.needed }, gapSize = 0.dp, drawStopIndicator = {},
                trackColor = MaterialTheme.colorScheme.surface,
                modifier = Modifier.fillMaxWidth().height(8.dp).clearAndSetSemantics {},
            )
        }
    }
}

/** The last twelve months as bars; the tapped month (this one at first) is named with its number above. */
@Composable
private fun MonthChart(months: List<MonthCount>) {
    var selected by rememberSaveable { mutableIntStateOf(months.lastIndex) }
    val colors = MaterialTheme.colorScheme
    val top = months.maxOf { it.count }.coerceAtLeast(1)
    Column(Modifier.padding(top = 8.dp)) {
        Text("Last 12 months", style = MaterialTheme.typography.labelLarge)
        months[selected].let {
            Text(
                "${it.month.format(MONTH_YEAR)}: ${it.count.grouped} ${if (it.count == 1) "person" else "people"}",
                style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant, modifier = Modifier.testTag("monthSelected"),
            )
        }
        Row(Modifier.fillMaxWidth().height(120.dp).padding(top = 8.dp)) {
            months.forEachIndexed { i, m ->
                // The whole column is the tap target, however short its bar.
                Box(
                    Modifier.weight(1f).fillMaxHeight()
                        .clickable { selected = i }
                        .semantics { contentDescription = "${m.month.format(MONTH_YEAR)}: ${m.count}" }
                        .testTag("month-$i"),
                    contentAlignment = Alignment.BottomCenter,
                ) {
                    if (m.count > 0) {
                        Box(
                            Modifier.padding(horizontal = 3.dp).widthIn(max = 24.dp).fillMaxWidth().fillMaxHeight((m.count.toFloat() / top).coerceAtLeast(0.03f))
                                .background(
                                    if (i == selected) colors.primary else colors.primary.copy(alpha = 0.55f),
                                    RoundedCornerShape(topStart = 4.dp, topEnd = 4.dp),
                                ),
                        )
                    }
                }
            }
        }
        HorizontalDivider(color = colors.outlineVariant)
        Row(Modifier.fillMaxWidth().clearAndSetSemantics {}) {
            months.forEachIndexed { i, m ->
                Text(
                    m.month.format(MONTH_LETTER), textAlign = TextAlign.Center, style = MaterialTheme.typography.labelSmall,
                    color = if (i == selected) colors.onSurface else colors.onSurfaceVariant,
                    fontWeight = if (i == selected) FontWeight.Bold else FontWeight.Normal,
                    modifier = Modifier.weight(1f).padding(top = 4.dp),
                )
            }
        }
    }
}

/** One achievement: how far it has got, progress to the next level, and every level with a check on those reached. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AchievementCard(a: Achievement) {
    val colors = MaterialTheme.colorScheme
    Surface(
        shape = RoundedCornerShape(12.dp), color = colors.surfaceContainerLow, border = BorderStroke(1.dp, colors.outlineVariant),
        modifier = Modifier.fillMaxWidth().testTag("achievement-${a.kind.name}"),
    ) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.EmojiEvents, contentDescription = null, tint = if (a.earned > 0) colors.primary else colors.outline)
                Column(Modifier.weight(1f).padding(start = 12.dp)) {
                    Text(a.kind.label, style = MaterialTheme.typography.titleSmall)
                    Text(
                        a.next?.let { "${a.value.grouped} of ${it.grouped} ${if (it == 1) a.kind.one else a.kind.many}" }
                            ?: "${a.value.grouped} ${if (a.value == 1) a.kind.one else a.kind.many} · every level reached",
                        style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant,
                    )
                }
            }
            LinearProgressIndicator(
                progress = { a.progress }, gapSize = 0.dp, drawStopIndicator = {},
                modifier = Modifier.fillMaxWidth().height(8.dp).clearAndSetSemantics {},
            )
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                a.kind.tiers.forEach { tier ->
                    val reached = a.value >= tier
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = if (reached) colors.primary else colors.surface,
                        contentColor = if (reached) colors.onPrimary else colors.onSurfaceVariant,
                        border = if (reached) null else BorderStroke(1.dp, colors.outlineVariant),
                        modifier = Modifier.clearAndSetSemantics { contentDescription = "${tier.grouped}, ${if (reached) "reached" else "not reached"}" },
                    ) {
                        Row(Modifier.padding(horizontal = 8.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                            if (reached) Icon(Icons.Filled.Check, contentDescription = null, modifier = Modifier.padding(end = 4.dp).size(14.dp))
                            Text(tier.grouped, style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }
            }
        }
    }
}
