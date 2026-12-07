package balling.family.descendancytracker.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import balling.family.descendancytracker.core.model.StatusChoice
import balling.family.descendancytracker.data.ThemePalette
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * WCAG contrast for every preset in every brightness it offers: 4.5:1 for text, 3:1 for large text, icons, borders
 * and selected-state fills against what they sit on.
 */
class PaletteContrastTest {
    private val variants: List<Triple<String, ThemePalette, Boolean>> = ThemePalette.entries.flatMap { p ->
        if (p.alwaysDark) listOf(Triple("${p.label} dark", p, true))
        else listOf(Triple("${p.label} light", p, false), Triple("${p.label} dark", p, true))
    }

    private val failures = ArrayList<String>()

    private fun need(name: String, fg: Color, bg: Color, min: Float) {
        val ratio = contrast(fg, bg)
        if (ratio < min) failures += "%s: %.2f < %.1f".format(name, ratio, min)
    }

    @Test
    fun presetsMatchTheBrief() {
        fun hex(c: Color) = "#%06X".format(c.value.shr(32).toLong() and 0xFFFFFF)
        val expected = mapOf(
            ThemePalette.ULTRAMARINE to ("#3425CF" to "#F6F5FF"),
            ThemePalette.BLACKBERRY to ("#921F62" to "#FFF5FA"),
            ThemePalette.CANYON to ("#A63D16" to "#FFF6EB"),
            ThemePalette.MIDNIGHT to ("#A9ACFF" to "#14172A"),
        )
        expected.forEach { (palette, colors) ->
            val scheme = Palettes.of(palette, dark = palette.alwaysDark).scheme
            assertEquals(palette.label, colors, hex(scheme.primary) to hex(scheme.surface))
        }
        assertTrue(Palettes.isDark(ThemePalette.MIDNIGHT, darkSetting = false))
        assertTrue(!Palettes.isDark(ThemePalette.CANYON, darkSetting = false))
    }

    @Test
    fun textButtonsAndSelectedStatesAreReadable() {
        for ((name, palette, dark) in variants) {
            val (s, app) = Palettes.of(palette, dark)
            // Body text and quiet labels on every surface lists and forms use.
            listOf(s.surface, s.surfaceContainerLowest, s.surfaceContainerLow, s.surfaceContainer, s.surfaceContainerHigh, s.surfaceContainerHighest).forEach { bg ->
                need("$name onSurface", s.onSurface, bg, 4.5f)
                need("$name onSurfaceVariant", s.onSurfaceVariant, bg, 4.5f)
                need("$name primary text", s.primary, bg, 4.5f)
            }
            // Primary buttons, selected chips, segments and the selected tab: label on the filled colour, fill against the page.
            need("$name onPrimary", s.onPrimary, s.primary, 4.5f)
            need("$name primary fill vs surface", s.primary, s.surface, 3f)
            need("$name primary fill vs nav bar", s.primary, s.surfaceContainer, 3f)
            need("$name onPrimaryContainer", s.onPrimaryContainer, s.primaryContainer, 4.5f)
            need("$name onSecondaryContainer", s.onSecondaryContainer, s.secondaryContainer, 4.5f)
            need("$name Resume draft link", s.primary, s.secondaryContainer, 4.5f)
            need("$name onErrorContainer", s.onErrorContainer, s.errorContainer, 4.5f)
            need("$name error text", s.error, s.surface, 4.5f)
            need("$name outline (field borders)", s.outline, s.surface, 3f)
            // Root-person card.
            need("$name root card text", app.onRootCard, app.rootCard, 4.5f)
            need("$name root card muted text", app.onRootCardMuted, app.rootCard, 4.5f)
            need("$name root initials", app.onRootInitials, app.rootInitials, 4.5f)
            need("$name root branches", app.rootBranch, app.rootCard, 3f)
            // Readiness: the same amber everywhere, readable in each theme.
            need("$name Ready label", app.onReadyContainer, app.readyContainer, 4.5f)
            need("$name Ready check", app.onReadyCheck, app.readyCheck, 4.5f)
            need("$name Ready count on card", app.onReadyCheck, app.readyCheck, 4.5f)
            // Ordinance tiles and the status sheet's three kinds of choice.
            need("$name complete tile", app.onCompleteTile, app.completeTile, 4.5f)
            need("$name open tile", app.onReadyCheck, app.readyCheck, 4.5f)
            need("$name waiting tile", s.onSurfaceVariant, s.surfaceContainerHighest, 4.5f)
            need("$name complete tile vs page", app.completeTile, s.surface, 3f)
            // Status chips: coloured word on a 12% tint, and the inverted selected chip.
            StatusChoice.entries.forEach { choice ->
                val c = statusColor(choice, dark)
                need("$name status ${choice.label}", c, c.copy(alpha = 0.12f).compositeOver(s.surface), 4.5f)
                need("$name selected status ${choice.label}", onStatusColor(c), c, 4.5f)
            }
        }
        assertTrue(failures.joinToString("\n"), failures.isEmpty())
    }
}
