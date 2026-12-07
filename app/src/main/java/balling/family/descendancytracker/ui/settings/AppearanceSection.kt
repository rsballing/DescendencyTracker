package balling.family.descendancytracker.ui.settings

import balling.family.descendancytracker.ui.LocalAppActions

import androidx.lifecycle.compose.collectAsStateWithLifecycle

import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel

import androidx.compose.runtime.getValue

import androidx.compose.foundation.verticalScroll

import androidx.compose.foundation.rememberScrollState

import androidx.compose.foundation.layout.fillMaxSize

import androidx.compose.material.icons.automirrored.filled.ArrowBack

import androidx.compose.material3.IconButton

import androidx.compose.material3.TopAppBar

import androidx.compose.material3.Scaffold

import androidx.compose.material3.ExperimentalMaterial3Api

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import balling.family.descendancytracker.data.ThemeMode
import balling.family.descendancytracker.data.ThemePalette
import balling.family.descendancytracker.ui.components.ChoiceChip
import balling.family.descendancytracker.ui.components.DescendancyGlyph
import balling.family.descendancytracker.ui.components.ReadyBadge
import balling.family.descendancytracker.ui.components.SectionHeader
import balling.family.descendancytracker.ui.theme.AppTheme
import balling.family.descendancytracker.ui.theme.DescendancyTrackerTheme

private fun ThemePalette.description(): String = when (this) {
    ThemePalette.ULTRAMARINE -> "Deep blue-violet on a cool white"
    ThemePalette.BLACKBERRY -> "Rich berry on a blush white"
    ThemePalette.CANYON -> "Burnt orange on a warm sand"
    ThemePalette.FOREST -> "Pine green on a sage green"
    ThemePalette.HARBOR -> "Deep teal on a sea mist"
    ThemePalette.GRAPHITE -> "Near-black on crisp white"
    ThemePalette.SLATE -> "Navy on a cool blue-grey"
    ThemePalette.CHARCOAL -> "Coral on charcoal · always dark"
    ThemePalette.MIDNIGHT -> "Periwinkle on navy · always dark"
}

/**
 * Settings → Appearance: light, dark or system, then the four colour presets. Each preset shows a live miniature of the
 * root-person card, a primary button and a Ready badge in its own colours. A choice applies at once.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AppearanceSection(mode: ThemeMode, palette: ThemePalette, onMode: (ThemeMode) -> Unit, onPalette: (ThemePalette) -> Unit) {
    val systemDark = isSystemInDarkTheme()
    val dark = when (mode) {
        ThemeMode.SYSTEM -> systemDark
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }
    Column(Modifier.padding(16.dp)) {
        Text("Light or dark", style = MaterialTheme.typography.labelLarge)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ThemeMode.entries.forEach { m -> ChoiceChip(m.label, selected = mode == m, onClick = { onMode(m) }) }
        }
        if (palette.alwaysDark && !dark) {
            Text(
                "${palette.label} is always dark.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Spacer(Modifier.size(12.dp))
        Text("Colours", style = MaterialTheme.typography.labelLarge)
        Spacer(Modifier.size(4.dp))
        Column(Modifier.selectableGroup(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            ThemePalette.entries.forEach { option ->
                PaletteOption(option, selected = option == palette, dark = dark, onClick = { onPalette(option) })
            }
        }
    }
}

@Composable
private fun PaletteOption(option: ThemePalette, selected: Boolean, dark: Boolean, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(16.dp)
    Column(
        Modifier.fillMaxWidth()
            .clip(shape)
            .border(if (selected) 3.dp else 1.dp, if (selected) colors.primary else colors.outlineVariant, shape)
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
            .padding(start = 4.dp, end = 12.dp, top = 4.dp, bottom = 12.dp)
            .testTag("palette-${option.name}"),
    ) {
        Row(Modifier.heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically) {
            RadioButton(selected = selected, onClick = null, modifier = Modifier.padding(horizontal = 8.dp))
            Column(Modifier.weight(1f)) {
                Text(option.label, style = MaterialTheme.typography.titleMedium, fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal)
                Text(option.description(), style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
            }
            if (selected) {
                Icon(Icons.Filled.CheckCircle, contentDescription = null, tint = colors.primary)
                Spacer(Modifier.width(4.dp))
                Text("In use", style = MaterialTheme.typography.labelMedium, color = colors.onSurfaceVariant)
            }
        }
        // The miniature is drawn in the option's own theme, whatever theme the app is in now.
        Box(Modifier.padding(start = 8.dp).clearAndSetSemantics { }) {
            DescendancyTrackerTheme(darkTheme = dark, palette = option) { PaletteMiniature() }
        }
    }
}

/** A tiny People screen: the root-person card, a primary button and a Ready badge. */
@Composable
private fun PaletteMiniature() {
    val app = AppTheme.colors
    Surface(color = MaterialTheme.colorScheme.surface, shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                Modifier.fillMaxWidth().background(app.rootCard, RoundedCornerShape(10.dp)).padding(horizontal = 10.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(Modifier.size(28.dp).background(app.rootInitials, CircleShape), contentAlignment = Alignment.Center) {
                    Text("RB", color = app.onRootInitials, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                }
                Column(Modifier.weight(1f).padding(start = 8.dp)) {
                    Text("STARTING PERSON", color = app.onRootCardMuted, fontSize = 9.sp, letterSpacing = 1.sp, maxLines = 1)
                    Text("Riley Balling", color = app.onRootCard, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                DescendancyGlyph(app.rootBranch, Modifier.size(width = 40.dp, height = 32.dp))
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Button(onClick = {}, modifier = Modifier.heightIn(min = 36.dp)) { Text("Add person") }
                Spacer(Modifier.weight(1f))
                ReadyBadge()
            }
        }
    }
}

/** Settings → Appearance, a page of its own: light or dark, then the colour presets. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppearanceScreen(vm: SettingsViewModel = hiltViewModel()) {
    val prefs by vm.state.collectAsStateWithLifecycle()
    val actions = LocalAppActions.current
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Appearance") },
                navigationIcon = { IconButton(onClick = { actions.back() }) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back") } },
            )
        },
    ) { padding ->
        Column(Modifier.padding(padding).fillMaxSize().verticalScroll(rememberScrollState())) {
            AppearanceSection(prefs.theme, prefs.palette, onMode = vm::setTheme, onPalette = vm::setPalette)
        }
    }
}
