package balling.family.descendancytracker.ui.components

import androidx.compose.ui.platform.LocalDensity
import androidx.compose.foundation.gestures.snapping.SnapLayoutInfoProvider
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.snapping.SnapPosition
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusManager
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.platform.testTag
import androidx.compose.material3.TextButton
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import balling.family.descendancytracker.core.rules.DateMode
import balling.family.descendancytracker.core.rules.DateOrder
import balling.family.descendancytracker.core.rules.DateParts
import balling.family.descendancytracker.core.rules.DateText
import kotlinx.coroutines.launch
import java.time.Year
import kotlin.math.abs

private val QUALIFIER_DESCRIPTIONS = mapOf("abt" to "About", "bef" to "Before", "aft" to "After")

/** The wheels start here when nothing about the person or their relatives gives a better year. */
private const val FALLBACK_YEAR = 1900
private const val EARLIEST_YEAR = 1000

/** "Reads as: 14 Jun 1904 · Exact" for [text]; null when it is blank; [DateHint.error] when it cannot be read. */
data class DateHint(val message: String, val error: Boolean)

fun dateHint(text: String, order: DateOrder): DateHint? {
    if (text.isBlank()) return null
    val reading = DateText.read(text, order) ?: return DateHint("Can't read this date", error = true)
    return DateHint("Reads as: ${reading.text} · ${reading.precision.label}", error = false)
}

/**
 * Moves focus through a screen's date fields in order: Next goes to the following date field,
 * Done on the last one closes the keyboard.
 */
class DateFocusChain<K>(private val keys: List<K>, private val focusManager: FocusManager) {
    private val requesters = HashMap<K, FocusRequester>()

    fun requester(key: K): FocusRequester = requesters.getOrPut(key) { FocusRequester() }
    fun imeAction(key: K): ImeAction = if (keys.indexOf(key) in 0 until keys.lastIndex) ImeAction.Next else ImeAction.Done

    fun advanceFrom(key: K) {
        val index = keys.indexOf(key)
        if (index in 0 until keys.lastIndex) requester(keys[index + 1]).requestFocus() else focusManager.clearFocus()
    }
}

@Composable
fun <K> rememberDateFocusChain(keys: List<K>): DateFocusChain<K> {
    val focusManager = LocalFocusManager.current
    return remember(keys, focusManager) { DateFocusChain(keys, focusManager) }
}

/**
 * Date entry in three modes, picked with a segmented button:
 * - **Exact**: day, month and year wheels. The year starts at [suggestedYear] (worked out from relatives);
 *   day and month may stay blank for "Jun 1904" or "1904".
 * - **About**: just the year, saved as "abt 1904".
 * - **Other**: free text for anything else (bef, aft, between…), read as it is typed.
 *
 * While [highlighted] (waiting for a copied date), and after it arrives, a plain text field stands in for the modes.
 *
 * The mode follows the value: a value set from outside (Capture, a paste, a saved person) picks the mode that
 * shows it. Every change is passed to [onValueChange]; [onCommit] gets the settled value (a wheel coming to rest,
 * Next/Done, or focus leaving a text box).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun <K> DateInputField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    order: DateOrder,
    chain: DateFocusChain<K>,
    key: K,
    modifier: Modifier = Modifier,
    onCommit: (String) -> Unit = onValueChange,
    suggestedYear: Int? = null,
    highlighted: Boolean = false,
    supportingOverride: String? = null,
    trailingIcon: (@Composable () -> Unit)? = null,
) {
    var mode by remember { mutableStateOf(DateMode.of(value, order)) }
    var editing by remember { mutableStateOf(TextFieldValue(value, TextRange(value.length))) }
    // What this field last reported. A value from outside that differs from it (Capture, a reset form) re-derives the
    // mode; a value that merely lags behind what was just reported (a state flow a frame behind) is ignored.
    val reported = remember { arrayOf(value) }
    if (value != reported[0]) {
        reported[0] = value
        if (value != editing.text) {
            editing = TextFieldValue(value, TextRange(value.length))
            mode = DateMode.of(value, order) ?: mode
        }
    }

    fun report(text: String, commit: Boolean) {
        reported[0] = text
        if (text != editing.text) editing = TextFieldValue(text, TextRange(text.length))
        onValueChange(text)
        if (commit) onCommit(text)
    }

    fun switchTo(newMode: DateMode) {
        if (newMode == mode) return
        val text = editing.text
        val year = DateText.extractYear(text)
        mode = newMode
        when (newMode) {
            DateMode.EXACT -> {
                val parts = DateText.normalizeOrNull(text, order)?.let(DateParts::parse)
                    ?: year?.let { DateParts(null, null, it) }
                report(parts?.text.orEmpty(), commit = true)
            }
            DateMode.ABOUT -> report(year?.let { "abt $it" }.orEmpty(), commit = true)
            DateMode.OTHER -> Unit
        }
    }

    // A date being copied in goes into a plain field, with no wheels to deal with; they are one tap away.
    var plain by rememberSaveable { mutableStateOf(highlighted) }
    LaunchedEffect(highlighted) { if (highlighted) plain = true }

    val shape = RoundedCornerShape(6.dp)
    Column(
        modifier.fillMaxWidth()
            .then(if (highlighted) Modifier.border(3.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.6f), shape).padding(4.dp) else Modifier),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(label, style = MaterialTheme.typography.labelLarge, modifier = Modifier.weight(1f))
            if (editing.text.isNotEmpty()) {
                IconButton(onClick = { report("", commit = true) }) { Icon(Icons.Filled.Clear, contentDescription = "Clear ${label.lowercase()}") }
            }
            trailingIcon?.invoke()
        }
        if (!plain) {
            val modeRowRequester = if (mode == null || mode == DateMode.EXACT) Modifier.focusRequester(chain.requester(key)) else Modifier
            SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth().then(modeRowRequester)) {
                DateMode.entries.forEachIndexed { index, option ->
                    SegmentedButton(
                        selected = mode == option,
                        onClick = { switchTo(option) },
                        shape = SegmentedButtonDefaults.itemShape(index, DateMode.entries.size),
                        // The chosen mode carries the theme colour (and the segment's check), the others stay quiet.
                        colors = SegmentedButtonDefaults.colors(
                            activeContainerColor = MaterialTheme.colorScheme.primary,
                            activeContentColor = MaterialTheme.colorScheme.onPrimary,
                            activeBorderColor = MaterialTheme.colorScheme.primary,
                        ),
                        label = { Text(option.label, maxLines = 1, softWrap = false, overflow = TextOverflow.Visible) },
                    )
                }
            }
        }
        val hint = dateHint(editing.text, order)
        if (plain) {
            FreeTextField(
                editing = editing,
                onEditing = { changed ->
                    val textChanged = changed.text != editing.text
                    editing = changed
                    if (textChanged) { reported[0] = changed.text; onValueChange(changed.text) }
                },
                isError = supportingOverride == null && hint?.error == true,
                imeAction = chain.imeAction(key),
                requester = chain.requester(key),
                onCommit = {
                    val normalized = DateText.normalize(editing.text, order).orEmpty()
                    report(normalized, commit = true)
                },
                onAdvance = { chain.advanceFrom(key) },
                onQualifier = { report(DateText.withQualifier(editing.text, it), commit = false) },
                keyboardType = KeyboardType.Text,
            )
        } else when (mode) {
            DateMode.EXACT -> ExactWheels(
                value = editing.text,
                order = order,
                startYear = suggestedYear ?: FALLBACK_YEAR,
                onPick = { report(it.text, commit = true) },
            )
            DateMode.ABOUT -> AboutYearField(
                value = editing.text,
                order = order,
                suggestedYear = suggestedYear,
                imeAction = chain.imeAction(key),
                requester = chain.requester(key),
                onChange = { report(it, commit = false) },
                onCommit = { onCommit(editing.text) },
                onAdvance = { onCommit(editing.text); chain.advanceFrom(key) },
            )
            DateMode.OTHER -> FreeTextField(
                editing = editing,
                onEditing = { changed ->
                    val textChanged = changed.text != editing.text
                    editing = changed
                    if (textChanged) { reported[0] = changed.text; onValueChange(changed.text) }
                },
                isError = supportingOverride == null && hint?.error == true,
                imeAction = chain.imeAction(key),
                requester = chain.requester(key),
                onCommit = {
                    val normalized = DateText.normalize(editing.text, order).orEmpty()
                    report(normalized, commit = true)
                },
                onAdvance = { chain.advanceFrom(key) },
                onQualifier = { report(DateText.withQualifier(editing.text, it), commit = false) },
            )
            null -> Unit
        }

        val supporting = supportingOverride
            ?: hint?.message
            ?: if (!plain && mode == DateMode.EXACT) "Turn the wheels to set the date" else null
        supporting?.let {
            Text(
                it,
                style = MaterialTheme.typography.bodySmall,
                color = if (supportingOverride == null && hint?.error == true) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(start = 16.dp, top = 4.dp),
            )
        }
        if (plain) {
            TextButton(
                onClick = { mode = DateMode.of(editing.text, order) ?: DateMode.EXACT; plain = false },
                modifier = Modifier.testTag("useDateWheels"),
            ) { Text("Use the date wheels") }
        }
    }
}

/** Day, month and year wheels. Nothing is reported until a wheel is turned, so an untouched blank date stays blank. */
@Composable
private fun ExactWheels(value: String, order: DateOrder, startYear: Int, onPick: (DateParts) -> Unit) {
    val parsed = DateText.normalizeOrNull(value, order)?.let(DateParts::parse)
    // The wheels keep their own parts so a day turned before the month ("14 — 1884" reads as "1884") is not lost.
    var parts by remember { mutableStateOf(parsed ?: DateParts(null, null, startYear)) }
    val shown = when {
        value.isEmpty() -> DateParts(null, null, startYear)
        parsed != null && parsed.text != parts.text -> parsed
        else -> parts
    }
    if (shown != parts) parts = shown
    val current = parts
    val thisYear = Year.now().value
    val firstYear = minOf(EARLIEST_YEAR, current.year)
    val lastYear = maxOf(thisYear, current.year)
    val years = remember(firstYear, lastYear) { (firstYear..lastYear).toList() }
    val days = remember(current.month, current.year) { listOf<Int?>(null) + (1..DateParts.daysIn(current.month, current.year)) }
    val months = remember { listOf<Int?>(null) + (1..12) }

    fun pick(changed: DateParts) {
        parts = changed.clamped()
        onPick(parts)
    }

    Row(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Wheel(
            items = days, selected = days.indexOf(current.day).coerceAtLeast(0), description = "Day",
            text = { it?.toString() ?: "—" }, modifier = Modifier.weight(1f), wrap = true, maxFlingRows = 2,
        ) { pick(current.copy(day = days[it])) }
        Wheel(
            items = months, selected = months.indexOf(current.month).coerceAtLeast(0), description = "Month",
            text = { m -> m?.let { DateText.MONTHS[it - 1] } ?: "—" }, modifier = Modifier.weight(1.2f), wrap = true, maxFlingRows = 2,
        ) { pick(current.copy(month = months[it])) }
        Wheel(
            items = years, selected = (current.year - firstYear).coerceIn(0, years.lastIndex), description = "Year",
            text = { it.toString() }, modifier = Modifier.weight(1.4f), maxFlingRows = 8,
        ) { pick(current.copy(year = years[it])) }
    }
}

private val WHEEL_ITEM_HEIGHT = 44.dp

/** How many times a wrapping wheel's values repeat: far more than any fling covers, so it never reaches an end. */
private const val WRAP_REPEATS = 2_000

/**
 * A snapping wheel showing three rows with the chosen one in the middle band. Tapping a row turns the wheel to it.
 * TalkBack treats it as an adjustable control (swipe up/down or volume keys to step).
 *
 * With [wrap], the wheel turns round and round: past the last value comes the first again (December, January…), and
 * a first item of null ("not known") is left out of the turning values; while it is chosen the band shows "—" until
 * the wheel is turned. TalkBack still steps through every item, "not known" included.
 */
@Composable
private fun <T> Wheel(
    items: List<T>,
    selected: Int,
    description: String,
    text: (T) -> String,
    modifier: Modifier = Modifier,
    wrap: Boolean = false,
    maxFlingRows: Int = 2,
    onSelect: (Int) -> Unit,
) {
    // The values the wheel shows, and how a row of the list maps back to an index in [items].
    val skip = if (wrap && items.firstOrNull() == null) 1 else 0
    val cycle = items.size - skip
    val rows = if (wrap) cycle * WRAP_REPEATS else items.size
    fun itemOf(row: Int): Int = if (wrap) row % cycle + skip else row
    fun rowOf(index: Int): Int = if (wrap) (WRAP_REPEATS / 2) * cycle + (index - skip).coerceAtLeast(0) else index
    val unset = wrap && skip == 1 && selected == 0

    val state = rememberLazyListState(initialFirstVisibleItemIndex = rowOf(selected))
    val scope = rememberCoroutineScope()
    val latestSelected by rememberUpdatedState(selected)
    val latestOnSelect by rememberUpdatedState(onSelect)
    val latestItemOf by rememberUpdatedState(::itemOf)

    // A flick carries the wheel at most [maxFlingRows] rows past where the finger let go, so the value lands near
    // where it was aimed instead of coasting a dozen rows on.
    val rowPx = with(LocalDensity.current) { WHEEL_ITEM_HEIGHT.toPx() }
    val snapping = remember(state, rowPx, maxFlingRows) {
        val base = SnapLayoutInfoProvider(state, SnapPosition.Center)
        object : SnapLayoutInfoProvider by base {
            override fun calculateApproachOffset(velocity: Float, decayOffset: Float): Float {
                val limit = maxFlingRows * rowPx
                return base.calculateApproachOffset(velocity, decayOffset.coerceIn(-limit, limit)).coerceIn(-limit, limit)
            }
        }
    }

    val turned = remember { java.util.concurrent.atomic.AtomicBoolean(false) }
    LaunchedEffect(selected, items.size) {
        if (!state.isScrollInProgress && (unset || itemOf(state.centeredIndex()) != selected)) {
            turned.set(false)
            state.scrollToItem(rowOf(selected))
        }
    }
    // Only a turn by the user (a drag or a tap on a row) picks a value: the wheel moving itself to show a value set
    // elsewhere does not, so an unset day or month stays unset until it is turned.
    LaunchedEffect(state) {
        state.interactionSource.interactions.collect { if (it is androidx.compose.foundation.interaction.DragInteraction.Start) turned.set(true) }
    }
    LaunchedEffect(state) {
        snapshotFlow { state.isScrollInProgress }.collect { scrolling ->
            if (scrolling || !turned.get()) return@collect
            val index = latestItemOf(state.centeredIndex()).coerceIn(0, items.lastIndex)
            if (index != latestSelected) latestOnSelect(index)
        }
    }

    Box(
        modifier
            .height(WHEEL_ITEM_HEIGHT * 3)
            .clearAndSetSemantics {
                contentDescription = description
                stateDescription = text(items[selected.coerceIn(0, items.lastIndex)])
                progressBarRangeInfo = ProgressBarRangeInfo(selected.toFloat(), 0f..items.lastIndex.toFloat(), steps = (items.size - 2).coerceAtLeast(0))
                setProgress { target ->
                    val index = target.toInt().coerceIn(0, items.lastIndex)
                    turned.set(false)
                    scope.launch { state.scrollToItem(rowOf(index)) }
                    latestOnSelect(index)
                    true
                }
            },
    ) {
        Box(
            Modifier.align(Alignment.Center).fillMaxWidth().height(WHEEL_ITEM_HEIGHT)
                .background(MaterialTheme.colorScheme.secondaryContainer, RoundedCornerShape(8.dp)),
        )
        LazyColumn(
            state = state,
            flingBehavior = rememberSnapFlingBehavior(snapping),
            contentPadding = PaddingValues(vertical = WHEEL_ITEM_HEIGHT),
            modifier = Modifier.fillMaxWidth().focusProperties { canFocus = false },
        ) {
            items(rows) { row ->
                val index = itemOf(row)
                val isSelected = index == selected
                Box(
                    Modifier.fillMaxWidth().height(WHEEL_ITEM_HEIGHT)
                        .clickable { turned.set(true); scope.launch { state.animateScrollToItem(row) } },
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text(items[index]),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                        color = if (isSelected) MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Visible,
                    )
                }
            }
        }
        if (unset && !state.isScrollInProgress) {
            // Not known yet: the band says so over whatever value sits behind it.
            Box(
                Modifier.align(Alignment.Center).fillMaxWidth().height(WHEEL_ITEM_HEIGHT)
                    .background(MaterialTheme.colorScheme.secondaryContainer, RoundedCornerShape(8.dp)),
                contentAlignment = Alignment.Center,
            ) {
                Text(text(items[0]), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSecondaryContainer)
            }
        }
    }
}

/** The item whose middle is nearest the middle of the wheel. */
private fun LazyListState.centeredIndex(): Int {
    val info = layoutInfo
    if (info.visibleItemsInfo.isEmpty()) return firstVisibleItemIndex
    val center = (info.viewportStartOffset + info.viewportEndOffset) / 2
    return info.visibleItemsInfo.minBy { abs(it.offset + it.size / 2 - center) }.index
}

/** Year-only entry for an approximate date: the digits typed become "abt 1904". */
@Composable
private fun AboutYearField(
    value: String,
    order: DateOrder,
    suggestedYear: Int?,
    imeAction: ImeAction,
    requester: FocusRequester,
    onChange: (String) -> Unit,
    onCommit: () -> Unit,
    onAdvance: () -> Unit,
) {
    var digits by remember { mutableStateOf(DateMode.aboutYear(value, order)?.toString().orEmpty()) }
    // Follow a value set from outside (Clear, Capture) unless it is what the digits already say.
    // A blank value with a whole year typed means it was cleared; a blank value with "18" typed is still being typed.
    val fromValue = DateMode.aboutYear(value, order)?.toString().orEmpty()
    if (fromValue.isNotEmpty() && fromValue != digits) digits = fromValue
    else if (value.isEmpty() && digits.length >= 3) digits = ""
    var focused by remember { mutableStateOf(false) }

    OutlinedTextField(
        value = digits,
        onValueChange = { typed ->
            val clean = typed.filter(Char::isDigit).take(4)
            digits = clean
            onChange(if (clean.length >= 3) "abt $clean" else "")
        },
        label = { Text("Year") },
        prefix = { Text("abt ") },
        placeholder = suggestedYear?.let { { Text("e.g. $it") } },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = imeAction, autoCorrectEnabled = false),
        keyboardActions = KeyboardActions(onNext = { onAdvance() }, onDone = { onAdvance() }),
        modifier = Modifier.fillMaxWidth().padding(top = 8.dp)
            .focusRequester(requester)
            .onFocusChanged { state ->
                if (focused && !state.isFocused) onCommit()
                focused = state.isFocused
            },
    )
}

/** Free-text date with abt/bef/aft chips while it has focus; normalised when focus leaves or on Next/Done. */
@Composable
private fun FreeTextField(
    editing: TextFieldValue,
    onEditing: (TextFieldValue) -> Unit,
    isError: Boolean,
    imeAction: ImeAction,
    requester: FocusRequester,
    onCommit: () -> Unit,
    onAdvance: () -> Unit,
    onQualifier: (String?) -> Unit,
    keyboardType: KeyboardType = KeyboardType.Number,
) {
    var focused by remember { mutableStateOf(false) }
    Column(Modifier.padding(top = 8.dp)) {
        OutlinedTextField(
            value = editing,
            onValueChange = onEditing,
            label = { Text("Date") },
            placeholder = { Text("bef 1900, bet 1850 and 1855…") },
            singleLine = true,
            isError = isError,
            keyboardOptions = KeyboardOptions(keyboardType = keyboardType, imeAction = imeAction, autoCorrectEnabled = false),
            keyboardActions = KeyboardActions(
                onNext = { onCommit(); onAdvance() },
                onDone = { onCommit(); onAdvance() },
            ),
            modifier = Modifier.fillMaxWidth()
                .focusRequester(requester)
                .onFocusChanged { state ->
                    if (focused && !state.isFocused) onCommit()
                    focused = state.isFocused
                },
        )
        if (focused) QualifierChips(DateText.qualifierOf(editing.text), onQualifier)
    }
}

/** abt / bef / aft: one at a time, tapping the lit one clears it. They never take focus from the field. */
@Composable
private fun QualifierChips(active: String?, onChange: (String?) -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        DateText.CHIP_QUALIFIERS.forEach { qualifier ->
            FilterChip(
                selected = active == qualifier,
                onClick = { onChange(if (active == qualifier) null else qualifier) },
                label = { Text(qualifier, maxLines = 1, softWrap = false, overflow = TextOverflow.Visible) },
                modifier = Modifier
                    .focusProperties { canFocus = false }
                    .semantics { contentDescription = QUALIFIER_DESCRIPTIONS.getValue(qualifier) },
            )
        }
    }
}
