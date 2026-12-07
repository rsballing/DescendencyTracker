package balling.family.descendancytracker.ui.settings

import balling.family.descendancytracker.data.CloudState
import balling.family.descendancytracker.data.CloudSaver
import balling.family.descendancytracker.ui.Routes

import androidx.compose.ui.platform.testTag

import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight

import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.BugReport
import androidx.compose.material.icons.filled.EmojiEvents

import androidx.compose.foundation.clickable

import android.Manifest
import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import balling.family.descendancytracker.core.capture.CaptureField
import balling.family.descendancytracker.core.rules.DateOrder
import balling.family.descendancytracker.data.BackupException
import balling.family.descendancytracker.data.BackupManager
import balling.family.descendancytracker.data.FamilyRepository
import balling.family.descendancytracker.data.SampleData
import balling.family.descendancytracker.data.ThemeMode
import balling.family.descendancytracker.data.ThemePalette
import balling.family.descendancytracker.ui.components.ChoiceChip
import balling.family.descendancytracker.data.UserPrefs
import balling.family.descendancytracker.ui.LocalAppActions
import balling.family.descendancytracker.ui.components.SectionHeader
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.launch
import java.time.LocalDate
import javax.inject.Inject

@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val prefs: UserPrefs,
    private val backup: BackupManager,
    private val repository: FamilyRepository,
    private val sample: SampleData,
    private val cloud: CloudSaver,
) : ViewModel() {
    val state = prefs.prefs
    val cloudState = cloud.state

    fun chooseCloudFile(uri: Uri) = viewModelScope.launch { cloud.choose(uri) }
    fun stopCloud() = viewModelScope.launch { cloud.stop() }
    fun saveCloudNow() = viewModelScope.launch { cloud.saveNow() }

    fun setTheme(mode: ThemeMode) { viewModelScope.launch { prefs.setTheme(mode) } }
    fun setPalette(palette: ThemePalette) { viewModelScope.launch { prefs.setPalette(palette) } }
    fun setFamilySearchFirst(on: Boolean) = viewModelScope.launch { prefs.setFamilySearchFirst(on) }
    fun setDateOrder(order: DateOrder) = viewModelScope.launch { prefs.setDateOrder(order) }

    fun export(uri: Uri, onResult: (String) -> Unit) = viewModelScope.launch {
        onResult(runCatching { backup.export(uri) }.fold({ "Backup exported" }, { "Export failed: ${it.message}" }))
    }

    fun import(uri: Uri, onResult: (String) -> Unit) = viewModelScope.launch {
        onResult(
            try {
                val safety = backup.import(uri)
                "Backup imported. Safety copy saved as ${safety.name}"
            } catch (e: BackupException) {
                e.message ?: "Import failed."
            } catch (e: Exception) {
                "Import failed: ${e.message}"
            }
        )
    }

    fun loadSample(onDone: () -> Unit) = viewModelScope.launch { sample.load(); onDone() }
    fun clearAll(onDone: () -> Unit) = viewModelScope.launch { repository.clearAll(); onDone() }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(vm: SettingsViewModel = hiltViewModel()) {
    val prefs by vm.state.collectAsStateWithLifecycle()
    val actions = LocalAppActions.current
    val say: (String) -> Unit = { actions.message(it, null, null) }
    var pendingImport by remember { mutableStateOf<Uri?>(null) }
    var confirmReset by remember { mutableStateOf<String?>(null) }

    val exportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/vnd.sqlite3")) { uri ->
        uri?.let { vm.export(it, say) }
    }
    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri -> pendingImport = uri }
    val cloud by vm.cloudState.collectAsStateWithLifecycle()
    var pendingCloud by remember { mutableStateOf<Uri?>(null) }
    val newCloudLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/vnd.sqlite3")) { uri ->
        uri?.let(vm::chooseCloudFile)
    }
    // An existing file is replaced by this device's data, so that is confirmed first.
    val existingCloudLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri -> pendingCloud = uri }
    val notificationLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        say(if (granted) "Capture notifications on" else "Capture still works without notifications")
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Settings") },
                navigationIcon = { IconButton(onClick = { actions.back() }) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back") } },
            )
        },
    ) { padding ->
        Column(Modifier.padding(padding).fillMaxSize().verticalScroll(rememberScrollState())) {
            SectionHeader("Progress")
            Row(
                Modifier.fillMaxWidth().heightIn(min = 56.dp)
                    .clickable(onClickLabel = "Open stats and achievements") { actions.nav.navigate(Routes.STATS) }
                    .padding(horizontal = 16.dp).testTag("openStats"),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Filled.EmojiEvents, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Column(Modifier.weight(1f).padding(start = 16.dp)) {
                    Text("Stats and achievements")
                    Text(
                        "People entered and done, streaks and levels",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null)
            }

            SectionHeader("Appearance")
            Row(
                Modifier.fillMaxWidth().heightIn(min = 56.dp)
                    .clickable(onClickLabel = "Open appearance") { actions.nav.navigate(Routes.APPEARANCE) }
                    .padding(horizontal = 16.dp).testTag("openAppearance"),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Filled.Palette, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Column(Modifier.weight(1f).padding(start = 16.dp)) {
                    Text("Theme and colours")
                    Text(
                        "${prefs.palette.label} · ${prefs.theme.label}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null)
            }

            SectionHeader("Dates")
            Column(Modifier.padding(horizontal = 16.dp)) {
                Text("Date order when ambiguous", style = MaterialTheme.typography.labelLarge)
                Text(
                    "How dates typed as numbers are read when both could be the month, such as 3 4 1904.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    DateOrder.entries.forEach { order ->
                        ChoiceChip(order.label, selected = prefs.dateOrder == order, onClick = { vm.setDateOrder(order) })
                    }
                }
            }

            SectionHeader("Backup")
            Text(
                "The same SQLite file the desktop app reads and writes. Import replaces everything on this device; a safety copy is made first.",
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.padding(horizontal = 16.dp),
            )
            Row(Modifier.padding(16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = { exportLauncher.launch("descendency-tracker-${LocalDate.now()}.db") }, modifier = Modifier.heightIn(min = 48.dp)) { Text("Export backup") }
                OutlinedButton(onClick = { importLauncher.launch(arrayOf("*/*")) }, modifier = Modifier.heightIn(min = 48.dp)) { Text("Import backup") }
            }
            pendingImport?.let { uri ->
                ConfirmCard(
                    "Replace all data on this device with the selected backup?",
                    confirmLabel = "Import and replace",
                    onConfirm = { pendingImport = null; vm.import(uri, say) },
                    onCancel = { pendingImport = null },
                )
            }

            SectionHeader("Cloud auto-save")
            CloudSection(
                prefs.cloudUri != null, cloud, prefs.cloudSavedAt,
                onNew = { newCloudLauncher.launch("descendency-tracker.db") },
                onExisting = { existingCloudLauncher.launch(arrayOf("*/*")) },
                onSaveNow = vm::saveCloudNow,
                onStop = vm::stopCloud,
            )
            pendingCloud?.let { uri ->
                ConfirmCard(
                    "Replace the chosen file with the data on this device, and keep replacing it after every change?",
                    confirmLabel = "Replace and auto-save",
                    onConfirm = { pendingCloud = null; vm.chooseCloudFile(uri) },
                    onCancel = { pendingCloud = null },
                )
            }

            SectionHeader("FamilySearch")
            SwitchRow("First tap on a PID, or on a name with a PID, opens FamilySearch", prefs.familySearchFirst, vm::setFamilySearchFirst)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                TextButton(onClick = { notificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS) }, modifier = Modifier.padding(horizontal = 8.dp)) {
                    Text("Allow the Capturing notification")
                }
            }

            SectionHeader("Help")
            Row(
                Modifier.fillMaxWidth().heightIn(min = 56.dp)
                    .clickable(onClickLabel = "Open bug reports and feature requests") { actions.nav.navigate(Routes.FEEDBACK) }
                    .padding(horizontal = 16.dp).testTag("openFeedback"),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Filled.BugReport, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Column(Modifier.weight(1f).padding(start = 16.dp)) {
                    Text("Bug reports and feature requests")
                    Text(
                        "Note an issue or an idea as it comes up",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null)
            }

            SectionHeader("Test data")
            Row(Modifier.padding(16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = { confirmReset = "sample" }, modifier = Modifier.heightIn(min = 48.dp)) { Text("Load sample family") }
                OutlinedButton(onClick = { confirmReset = "clear" }, modifier = Modifier.heightIn(min = 48.dp)) { Text("Delete all data") }
            }
            confirmReset?.let { kind ->
                ConfirmCard(
                    if (kind == "sample") "Replace all data with the sample family?" else "Permanently delete every person and relationship on this device?",
                    confirmLabel = if (kind == "sample") "Load sample" else "Delete all",
                    onConfirm = {
                        confirmReset = null
                        if (kind == "sample") vm.loadSample { say("Sample family loaded") } else vm.clearAll { say("All data deleted") }
                    },
                    onCancel = { confirmReset = null },
                )
            }
            Text(
                "The app has no network permission. Backups, and the cloud auto-save file, go only where you choose; the storage app you pick does any uploading.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(16.dp),
            )
        }
    }
}

/** The cloud file auto-save writes to, when it was last saved, and the buttons to set it up, save or stop. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CloudSection(
    on: Boolean,
    cloud: CloudState,
    savedAt: Long?,
    onNew: () -> Unit,
    onExisting: () -> Unit,
    onSaveNow: () -> Unit,
    onStop: () -> Unit,
) {
    Column(Modifier.padding(horizontal = 16.dp).testTag("cloudSection"), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        if (!on) {
            Text(
                "Choose a file in Google Drive, OneDrive, Dropbox or any storage app. Every change is then saved to it a few " +
                    "seconds later, replacing the file, in the same format as Export backup.",
                style = MaterialTheme.typography.bodySmall,
            )
        } else {
            Text(
                listOfNotNull(cloud.fileName, cloud.provider?.let { "in $it" }).joinToString(" ").ifBlank { "Chosen file" },
                style = MaterialTheme.typography.titleSmall,
            )
            val status = when {
                cloud.saving -> "Saving…"
                cloud.error != null -> cloud.error
                savedAt != null -> "Last saved " + java.time.Instant.ofEpochMilli(savedAt).atZone(java.time.ZoneId.systemDefault())
                    .format(java.time.format.DateTimeFormatter.ofPattern("d MMM yyyy, HH:mm"))
                else -> "Not saved yet"
            }
            Text(
                status,
                style = MaterialTheme.typography.bodySmall,
                color = if (cloud.error != null) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.testTag("cloudStatus"),
            )
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(vertical = 8.dp)) {
            if (!on) {
                Button(onClick = onNew, modifier = Modifier.heightIn(min = 48.dp).testTag("cloudNew")) { Text("Create file") }
                OutlinedButton(onClick = onExisting, modifier = Modifier.heightIn(min = 48.dp)) { Text("Use existing file") }
            } else {
                Button(onClick = onSaveNow, enabled = !cloud.saving, modifier = Modifier.heightIn(min = 48.dp)) { Text("Save now") }
                OutlinedButton(onClick = onExisting, modifier = Modifier.heightIn(min = 48.dp)) { Text("Change file") }
                TextButton(onClick = onStop, modifier = Modifier.heightIn(min = 48.dp).testTag("cloudStop")) { Text("Stop") }
            }
        }
    }
}

/** Confirmation built into the page rather than a dialog. */
@Composable
private fun ConfirmCard(text: String, confirmLabel: String, onConfirm: () -> Unit, onCancel: () -> Unit) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer),
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
    ) {
        Column(Modifier.padding(16.dp)) {
            Text(text)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                TextButton(onClick = onCancel) { Text("Cancel") }
                Button(onClick = onConfirm, colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)) { Text(confirmLabel) }
            }
        }
    }
}

@Composable
private fun SwitchRow(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 48.dp).toggleable(checked, role = Role.Switch, onValueChange = onChange).padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, modifier = Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = null)
    }
}
