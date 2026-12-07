package balling.family.descendancytracker.ui.settings

import android.content.Context
import android.content.Intent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import balling.family.descendancytracker.data.FeedbackEntry
import balling.family.descendancytracker.data.FeedbackKind
import balling.family.descendancytracker.data.FeedbackLog
import balling.family.descendancytracker.ui.LocalAppActions
import balling.family.descendancytracker.ui.components.ChoiceChip
import balling.family.descendancytracker.ui.components.SectionHeader
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import javax.inject.Inject

@HiltViewModel
class FeedbackViewModel @Inject constructor(
    private val log: FeedbackLog,
    @param:ApplicationContext private val context: Context,
) : ViewModel() {
    val entries = log.entries

    fun save(editing: FeedbackEntry?, kind: FeedbackKind, text: String) = viewModelScope.launch {
        val version = runCatching { context.packageManager.getPackageInfo(context.packageName, 0).versionName }.getOrNull().orEmpty()
        log.put(editing?.copy(kind = kind, text = text.trim()) ?: FeedbackEntry(kind = kind, text = text.trim(), appVersion = version))
    }

    fun setDone(entry: FeedbackEntry, done: Boolean) = viewModelScope.launch { log.setDone(entry.id, done) }
    fun remove(entry: FeedbackEntry) = viewModelScope.launch { log.remove(entry.id) }
    fun restore(entry: FeedbackEntry) = viewModelScope.launch { log.put(entry) }
}

private val FeedbackEntry.date: String
    get() = Instant.ofEpochMilli(createdAt).atZone(ZoneId.systemDefault()).format(DateTimeFormatter.ofPattern("d MMM yyyy, HH:mm"))

/** The open entries as text to send, bugs first. */
internal fun feedbackText(entries: List<FeedbackEntry>): String = FeedbackKind.entries.mapNotNull { kind ->
    val open = entries.filter { it.kind == kind && !it.done }
    if (open.isEmpty()) null
    else kind.plural + "\n" + open.mapIndexed { i, e ->
        val version = if (e.appVersion.isBlank()) "" else ", version ${e.appVersion}"
        "${i + 1}. ${e.text}\n   (${e.date}$version)"
    }.joinToString("\n")
}.joinToString("\n\n")

/** Settings → Help → Bug reports and feature requests: note one as it comes up, tick it off, or share the open ones. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FeedbackScreen(vm: FeedbackViewModel = hiltViewModel()) {
    val entries by vm.entries.collectAsStateWithLifecycle()
    val actions = LocalAppActions.current
    val context = LocalContext.current
    val focus = LocalFocusManager.current
    val scope = rememberCoroutineScope()
    val scroll = rememberScrollState()
    var kind by rememberSaveable { mutableStateOf(FeedbackKind.BUG) }
    var text by rememberSaveable { mutableStateOf("") }
    var editingId by rememberSaveable { mutableStateOf<String?>(null) }
    val editing = entries.firstOrNull { it.id == editingId }
    val open = entries.filterNot { it.done }

    fun reset() { text = ""; editingId = null; focus.clearFocus() }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Bugs and requests") },
                navigationIcon = { IconButton(onClick = { actions.back() }) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back") } },
                actions = {
                    IconButton(
                        enabled = open.isNotEmpty(),
                        onClick = {
                            val send = Intent(Intent.ACTION_SEND).setType("text/plain")
                                .putExtra(Intent.EXTRA_SUBJECT, "Descendancy Tracker: bugs and requests")
                                .putExtra(Intent.EXTRA_TEXT, feedbackText(entries))
                            context.startActivity(Intent.createChooser(send, null))
                        },
                        modifier = Modifier.testTag("feedbackShare"),
                    ) { Icon(Icons.Filled.Share, contentDescription = "Share open items") }
                },
            )
        },
    ) { padding ->
        Column(
            Modifier.padding(padding).consumeWindowInsets(padding).imePadding().fillMaxSize().verticalScroll(scroll).padding(bottom = 96.dp),
        ) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FeedbackKind.entries.forEach { k ->
                        ChoiceChip(k.label, selected = kind == k, onClick = { kind = k }, modifier = Modifier.testTag("feedbackKind-${k.name}"))
                    }
                }
                OutlinedTextField(
                    text, { text = it },
                    label = { Text(if (kind == FeedbackKind.BUG) "What went wrong, and on which screen?" else "What would you like the app to do?") },
                    minLines = 3,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                    modifier = Modifier.fillMaxWidth().testTag("feedbackText"),
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = { vm.save(editing, kind, text); reset() },
                        enabled = text.isNotBlank(),
                        modifier = Modifier.heightIn(min = 48.dp).testTag("feedbackSave"),
                    ) { Text(if (editing != null) "Save changes" else "Save") }
                    if (editing != null) TextButton(onClick = { reset() }, modifier = Modifier.heightIn(min = 48.dp)) { Text("Cancel") }
                }
                Text(
                    "Kept on this device, apart from your family data. Share sends the open items as text.",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            val groups = FeedbackKind.entries.map { k -> k.plural to open.filter { it.kind == k } } +
                ("Done" to entries.filter { it.done })
            groups.filter { it.second.isNotEmpty() }.forEach { (title, items) ->
                SectionHeader(title)
                Column(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    items.forEach { entry ->
                        FeedbackCard(
                            entry,
                            onDone = { vm.setDone(entry, it) },
                            onEdit = {
                                editingId = entry.id; kind = entry.kind; text = entry.text
                                scope.launch { scroll.animateScrollTo(0) }
                            },
                            onDelete = {
                                if (editingId == entry.id) reset()
                                vm.remove(entry)
                                actions.message("Deleted", "Undo") { vm.restore(entry) }
                            },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun FeedbackCard(entry: FeedbackEntry, onDone: (Boolean) -> Unit, onEdit: () -> Unit, onDelete: () -> Unit) {
    Surface(
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Checkbox(entry.done, onDone, Modifier.semantics { contentDescription = "Done: ${entry.text}" }.testTag("feedbackDone"))
            Column(Modifier.weight(1f).clickable(onClickLabel = "Edit", onClick = onEdit).padding(vertical = 10.dp)) {
                Text(
                    entry.text,
                    textDecoration = if (entry.done) TextDecoration.LineThrough else null,
                    color = if (entry.done) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    listOfNotNull(entry.kind.label.takeIf { entry.done }, entry.date).joinToString(" · "),
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            IconButton(onClick = onDelete) { Icon(Icons.Filled.Delete, contentDescription = "Delete: ${entry.text}") }
        }
    }
}
