package balling.family.descendancytracker.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import balling.family.descendancytracker.core.model.StatusChoice
import balling.family.descendancytracker.core.rules.LineBadge
import balling.family.descendancytracker.data.ThemePalette

/**
 * Colours the Material scheme has no slot for. The root-person card carries the strongest colour of each theme, with a
 * lighter shade of it for the branching diagram. Readiness is amber in every theme, so "Ready" looks the same whichever
 * preset is chosen.
 */
@Immutable
data class AppColors(
    val rootCard: Color,
    val onRootCard: Color,
    /** Secondary text on the root card ("STARTING PERSON", dates). */
    val onRootCardMuted: Color,
    /** The branching diagram: a lighter shade of the theme colour. */
    val rootBranch: Color,
    val rootInitials: Color,
    val onRootInitials: Color,
    /** The pill behind "Ready" and the text on it. */
    val readyContainer: Color,
    val onReadyContainer: Color,
    /** The amber check disc and the check drawn on it. */
    val readyCheck: Color = Amber,
    val onReadyCheck: Color = OnAmber,
    /** Ordinance tiles: complete is green. Open uses the amber of readiness; everything in between is neutral. */
    val completeTile: Color = Color(0xFF1B5E20),
    val onCompleteTile: Color = Color.White,
)

/** Amber is kept for "work is ready" and nothing else. */
val Amber = Color(0xFFE8A824)
val OnAmber = Color(0xFF241A00)

private val ReadyLight = Color(0xFFFCEBC0) to Color(0xFF4F3A00)
private val ReadyDark = Color(0xFF3D2F06) to Color(0xFFFFDB8A)

/** One preset in one brightness: its Material scheme and its extra colours. */
data class AppPalette(val scheme: ColorScheme, val colors: AppColors)

private fun extras(card: Color, onCard: Color, branch: Color, dark: Boolean) = AppColors(
    rootCard = card,
    onRootCard = onCard,
    onRootCardMuted = lerp(onCard, card, 0.22f),
    rootBranch = branch,
    rootInitials = onCard,
    onRootInitials = card,
    readyContainer = (if (dark) ReadyDark else ReadyLight).first,
    onReadyContainer = (if (dark) ReadyDark else ReadyLight).second,
    completeTile = if (dark) Color(0xFF81C784) else Color(0xFF1B5E20),
    onCompleteTile = if (dark) Color(0xFF0B2A0E) else Color.White,
)

/**
 * Light schemes: the preset's primary and surface, quiet tinted neutrals for lists and forms, and a selected-choice
 * container tinted with the primary. The tertiary slot is a muted amber used only next to readiness.
 */
private fun light(
    primary: Long, primaryContainer: Long, onPrimaryContainer: Long,
    secondary: Long, secondaryContainer: Long, onSecondaryContainer: Long,
    surface: Long, onSurface: Long, surfaceVariant: Long, onSurfaceVariant: Long,
    containers: List<Long>, outline: Long, outlineVariant: Long,
) = lightColorScheme(
    primary = Color(primary), onPrimary = Color.White,
    primaryContainer = Color(primaryContainer), onPrimaryContainer = Color(onPrimaryContainer),
    secondary = Color(secondary), onSecondary = Color.White,
    secondaryContainer = Color(secondaryContainer), onSecondaryContainer = Color(onSecondaryContainer),
    tertiary = Color(0xFF6E5400), onTertiary = Color.White,
    tertiaryContainer = Color(0xFFFCEBC0), onTertiaryContainer = Color(0xFF4F3A00),
    background = Color(surface), onBackground = Color(onSurface),
    surface = Color(surface), onSurface = Color(onSurface),
    surfaceVariant = Color(surfaceVariant), onSurfaceVariant = Color(onSurfaceVariant),
    surfaceContainerLowest = Color(containers[0]), surfaceContainerLow = Color(containers[1]),
    surfaceContainer = Color(containers[2]), surfaceContainerHigh = Color(containers[3]),
    surfaceContainerHighest = Color(containers[4]),
    surfaceBright = Color(surface), surfaceDim = Color(containers[4]),
    outline = Color(outline), outlineVariant = Color(outlineVariant),
    inverseSurface = Color(onSurface), inverseOnSurface = Color(surface),
)

private fun dark(
    primary: Long, onPrimary: Long, primaryContainer: Long, onPrimaryContainer: Long,
    secondary: Long, onSecondary: Long, secondaryContainer: Long, onSecondaryContainer: Long,
    surface: Long, onSurface: Long, surfaceVariant: Long, onSurfaceVariant: Long,
    containers: List<Long>, outline: Long, outlineVariant: Long,
) = darkColorScheme(
    primary = Color(primary), onPrimary = Color(onPrimary),
    primaryContainer = Color(primaryContainer), onPrimaryContainer = Color(onPrimaryContainer),
    secondary = Color(secondary), onSecondary = Color(onSecondary),
    secondaryContainer = Color(secondaryContainer), onSecondaryContainer = Color(onSecondaryContainer),
    tertiary = Color(0xFFF2C25B), onTertiary = Color(0xFF3D2E00),
    tertiaryContainer = Color(0xFF3D2F06), onTertiaryContainer = Color(0xFFFFDB8A),
    background = Color(surface), onBackground = Color(onSurface),
    surface = Color(surface), onSurface = Color(onSurface),
    surfaceVariant = Color(surfaceVariant), onSurfaceVariant = Color(onSurfaceVariant),
    surfaceContainerLowest = Color(containers[0]), surfaceContainerLow = Color(containers[1]),
    surfaceContainer = Color(containers[2]), surfaceContainerHigh = Color(containers[3]),
    surfaceContainerHighest = Color(containers[4]),
    surfaceBright = Color(containers[4]), surfaceDim = Color(surface),
    outline = Color(outline), outlineVariant = Color(outlineVariant),
    inverseSurface = Color(onSurface), inverseOnSurface = Color(surface),
)

/** Every preset, light and dark. Midnight has only its dark form. */
object Palettes {
    private val ultramarineLight = AppPalette(
        light(
            0xFF3425CF, 0xFFE3DFFF, 0xFF150A72,
            0xFF5B5891, 0xFFE2DEFF, 0xFF191640,
            0xFFF6F5FF, 0xFF1B1A26, 0xFFE5E3F3, 0xFF484659,
            listOf(0xFFFFFFFF, 0xFFF0EFFB, 0xFFEBE9F7, 0xFFE5E3F2, 0xFFDFDDEC), 0xFF787690, 0xFFC9C6DC,
        ),
        extras(Color(0xFF3425CF), Color.White, Color(0xFFA49DF0), dark = false),
    )
    private val ultramarineDark = AppPalette(
        dark(
            0xFFC4BFFF, 0xFF1C0E8F, 0xFF3425CF, 0xFFE3DFFF,
            0xFFC6C3EA, 0xFF2E2B5A, 0xFF444170, 0xFFE4E1FA,
            0xFF121120, 0xFFE5E3F3, 0xFF464458, 0xFFC9C6DC,
            listOf(0xFF0D0C19, 0xFF1A1928, 0xFF1E1D2D, 0xFF292838, 0xFF343243), 0xFF928FA8, 0xFF464458,
        ),
        extras(Color(0xFF3425CF), Color.White, Color(0xFFA49DF0), dark = true),
    )
    private val blackberryLight = AppPalette(
        light(
            0xFF921F62, 0xFFFFD8EA, 0xFF3D0026,
            0xFF74566A, 0xFFFFD8EA, 0xFF2B1424,
            0xFFFFF5FA, 0xFF22191E, 0xFFF2DEE7, 0xFF514349,
            listOf(0xFFFFFFFF, 0xFFFBEEF4, 0xFFF6E8EF, 0xFFF0E2E9, 0xFFEADCE3), 0xFF837379, 0xFFD5C2CA,
        ),
        extras(Color(0xFF921F62), Color.White, Color(0xFFD99CBF), dark = false),
    )
    private val blackberryDark = AppPalette(
        dark(
            0xFFFFAFD6, 0xFF5E0B3D, 0xFF7A1A52, 0xFFFFD8EA,
            0xFFE0BDD2, 0xFF422839, 0xFF5B3F51, 0xFFFCDDEE,
            0xFF1A1116, 0xFFEFDFE6, 0xFF514349, 0xFFD5C2CA,
            listOf(0xFF140C11, 0xFF22191E, 0xFF271D22, 0xFF31272C, 0xFF3C3237), 0xFF9E8C94, 0xFF514349,
        ),
        extras(Color(0xFF921F62), Color.White, Color(0xFFD99CBF), dark = true),
    )
    private val canyonLight = AppPalette(
        light(
            0xFFA63D16, 0xFFFFDBCC, 0xFF3A0B00,
            0xFF77574A, 0xFFFFDBCC, 0xFF2C160C,
            0xFFFFF6EB, 0xFF231A15, 0xFFF2DFD3, 0xFF53443B,
            listOf(0xFFFFFFFF, 0xFFFBEFE4, 0xFFF6E9DE, 0xFFF0E3D8, 0xFFEADDD2), 0xFF85736A, 0xFFD8C2B7,
        ),
        extras(Color(0xFFA63D16), Color.White, Color(0xFFE8A88C), dark = false),
    )
    private val canyonDark = AppPalette(
        dark(
            0xFFFFB59A, 0xFF5C1A00, 0xFF842D0C, 0xFFFFDBCC,
            0xFFE7BEAE, 0xFF442A1F, 0xFF5D4034, 0xFFFFDBCD,
            0xFF1C120D, 0xFFF1DFD6, 0xFF53443B, 0xFFD8C2B7,
            listOf(0xFF160D09, 0xFF251A15, 0xFF2A1E18, 0xFF352822, 0xFF40332C), 0xFFA08D83, 0xFF53443B,
        ),
        extras(Color(0xFFA63D16), Color.White, Color(0xFFE8A88C), dark = true),
    )
    private val forestLight = AppPalette(
        light(
            0xFF2D6A2F, 0xFFC8EFC2, 0xFF002204,
            0xFF53634F, 0xFFD6E8CE, 0xFF111F0F,
            0xFFE9F2E3, 0xFF191D17, 0xFFD9E3D2, 0xFF424940,
            listOf(0xFFF8FBF5, 0xFFEEF5E9, 0xFFE4EDDD, 0xFFDDE7D6, 0xFFD6E1CF), 0xFF72796F, 0xFFBDC7B7,
        ),
        extras(Color(0xFF2D6A2F), Color.White, Color(0xFF97C98F), dark = false),
    )
    private val forestDark = AppPalette(
        dark(
            0xFF9CD69A, 0xFF00390A, 0xFF1A5120, 0xFFC8EFC2,
            0xFFBACCB3, 0xFF253423, 0xFF3B4B38, 0xFFD6E8CE,
            0xFF111410, 0xFFE1E4DC, 0xFF424940, 0xFFC2C9BD,
            listOf(0xFF0C0F0B, 0xFF191D17, 0xFF1D211B, 0xFF282B25, 0xFF33362F), 0xFF8C9388, 0xFF424940,
        ),
        extras(Color(0xFF2D6A2F), Color.White, Color(0xFF97C98F), dark = true),
    )
    private val harborLight = AppPalette(
        light(
            0xFF006878, 0xFFA9EDFF, 0xFF001F26,
            0xFF4B6268, 0xFFCEE7EE, 0xFF061F24,
            0xFFE3F1F4, 0xFF171D1E, 0xFFD3E2E6, 0xFF3F484B,
            listOf(0xFFF6FBFC, 0xFFECF5F7, 0xFFDEECEF, 0xFFD7E6EA, 0xFFD0E0E4), 0xFF6F797B, 0xFFBAC7CB,
        ),
        extras(Color(0xFF006878), Color.White, Color(0xFF7FC8D6), dark = false),
    )
    private val harborDark = AppPalette(
        dark(
            0xFF83D2E4, 0xFF00363F, 0xFF004E5A, 0xFFA9EDFF,
            0xFFB2CBD2, 0xFF1D3439, 0xFF344A50, 0xFFCEE7EE,
            0xFF0F1416, 0xFFDEE3E5, 0xFF3F484B, 0xFFBFC8CB,
            listOf(0xFF0A0F10, 0xFF171D1E, 0xFF1B2122, 0xFF252B2D, 0xFF303638), 0xFF899295, 0xFF3F484B,
        ),
        extras(Color(0xFF006878), Color.White, Color(0xFF7FC8D6), dark = true),
    )
    private val graphiteLight = AppPalette(
        light(
            0xFF303030, 0xFFE0E0E0, 0xFF1B1B1B,
            0xFF5E5E5E, 0xFFE4E4E4, 0xFF1B1B1B,
            0xFFFFFFFF, 0xFF1A1A1A, 0xFFEEEEEE, 0xFF474747,
            listOf(0xFFFFFFFF, 0xFFF7F7F7, 0xFFF2F2F2, 0xFFECECEC, 0xFFE6E6E6), 0xFF7A7A7A, 0xFFD0D0D0,
        ),
        extras(Color(0xFF303030), Color.White, Color(0xFFA8A8A8), dark = false),
    )
    private val graphiteDark = AppPalette(
        dark(
            0xFFE0E0E0, 0xFF1B1B1B, 0xFF474747, 0xFFF0F0F0,
            0xFFC8C8C8, 0xFF2F2F2F, 0xFF464646, 0xFFE4E4E4,
            0xFF121212, 0xFFE6E6E6, 0xFF474747, 0xFFC6C6C6,
            listOf(0xFF0D0D0D, 0xFF1B1B1B, 0xFF1F1F1F, 0xFF2A2A2A, 0xFF353535), 0xFF919191, 0xFF474747,
        ),
        extras(Color(0xFF424242), Color.White, Color(0xFFBDBDBD), dark = true),
    )
    private val slateLight = AppPalette(
        light(
            0xFF2F4A6B, 0xFFD3E2F5, 0xFF0A1D33,
            0xFF55606E, 0xFFD9E3F0, 0xFF121C28,
            0xFFE8EDF2, 0xFF181C21, 0xFFD5DDE6, 0xFF3E4752,
            listOf(0xFFF7F9FC, 0xFFEDF1F5, 0xFFDEE5EC, 0xFFD7DFE7, 0xFFD0D9E2), 0xFF6E7883, 0xFFB8C2CC,
        ),
        extras(Color(0xFF2F4A6B), Color.White, Color(0xFF98B1CF), dark = false),
    )
    private val slateDark = AppPalette(
        dark(
            0xFFA9C7EE, 0xFF0F2E4D, 0xFF2A4566, 0xFFD3E2F5,
            0xFFBCC7D6, 0xFF27313D, 0xFF3D4754, 0xFFD9E3F0,
            0xFF161B21, 0xFFE0E5EB, 0xFF3E4752, 0xFFBCC5CF,
            listOf(0xFF10151A, 0xFF1D232A, 0xFF21272E, 0xFF2B3239, 0xFF363D44), 0xFF88929C, 0xFF3E4752,
        ),
        extras(Color(0xFF2F4A6B), Color.White, Color(0xFF98B1CF), dark = true),
    )
    private val charcoal = AppPalette(
        dark(
            0xFFFFB4A1, 0xFF5C1A0B, 0xFF7A2E1C, 0xFFFFDAD2,
            0xFFD8C2BC, 0xFF3B2D29, 0xFF53433E, 0xFFF5DED8,
            0xFF1C1C1E, 0xFFE8E6E5, 0xFF45423F, 0xFFCAC5C2,
            listOf(0xFF151517, 0xFF222224, 0xFF262628, 0xFF313133, 0xFF3C3C3E), 0xFF948F8C, 0xFF45423F,
        ),
        // A deep coral card on the charcoal; its branches are the preset's light coral.
        extras(Color(0xFFA93A24), Color.White, Color(0xFFFFB4A1), dark = true),
    )
    private val midnight = AppPalette(
        dark(
            0xFFA9ACFF, 0xFF121673, 0xFF2F3590, 0xFFE0E0FF,
            0xFFC3C4E8, 0xFF2C2E4D, 0xFF3D4170, 0xFFE0E0FF,
            0xFF14172A, 0xFFE3E3F5, 0xFF3A3D58, 0xFFC6C6DE,
            listOf(0xFF0E1020, 0xFF1A1D32, 0xFF1F2238, 0xFF292D44, 0xFF34384F), 0xFF8F91AB, 0xFF3A3D58,
        ),
        // A deep indigo card stands out from the navy surface; its branches are the preset's own periwinkle.
        extras(Color(0xFF3B3FC4), Color.White, Color(0xFFA9ACFF), dark = true),
    )

    fun of(palette: ThemePalette, dark: Boolean): AppPalette = when (palette) {
        ThemePalette.ULTRAMARINE -> if (dark) ultramarineDark else ultramarineLight
        ThemePalette.BLACKBERRY -> if (dark) blackberryDark else blackberryLight
        ThemePalette.CANYON -> if (dark) canyonDark else canyonLight
        ThemePalette.FOREST -> if (dark) forestDark else forestLight
        ThemePalette.HARBOR -> if (dark) harborDark else harborLight
        ThemePalette.GRAPHITE -> if (dark) graphiteDark else graphiteLight
        ThemePalette.SLATE -> if (dark) slateDark else slateLight
        ThemePalette.CHARCOAL -> charcoal
        ThemePalette.MIDNIGHT -> midnight
    }

    /** Whether [palette] shows dark when the appearance setting asks for [darkSetting]. */
    fun isDark(palette: ThemePalette, darkSetting: Boolean) = palette.alwaysDark || darkSetting
}

/** Status colours carried over from desktop touch mode. Chips always show the word too. */
fun statusColor(choice: StatusChoice, dark: Boolean): Color = when (choice) {
    StatusChoice.COMPLETE -> if (dark) Color(0xFF81C784) else Color(0xFF1B5E20)
    StatusChoice.OPEN -> if (dark) Color(0xFF64B5F6) else Color(0xFF0D47A1)
    StatusChoice.RESERVED -> if (dark) Color(0xFFCE93D8) else Color(0xFF6A1B9A)
    StatusChoice.BLOCKED_110 -> if (dark) Color(0xFFEF9A9A) else Color(0xFFB71C1C)
    StatusChoice.SOON_1Y -> if (dark) Color(0xFFFFB74D) else Color(0xFF9C3700)
    StatusChoice.SOON_2Y -> if (dark) Color(0xFFFFD54F) else Color(0xFF774700)
    StatusChoice.SOON_5Y -> if (dark) Color(0xFF4DD0E1) else Color(0xFF005F66)
    StatusChoice.SOON_10Y -> if (dark) Color(0xFF90A4AE) else Color(0xFF455A64)
    StatusChoice.NOT_APPLICABLE -> if (dark) Color(0xFFBDBDBD) else Color(0xFF555555)
    StatusChoice.UNKNOWN -> if (dark) Color(0xFF9E9E9E) else Color(0xFF5C5C5C)
}

/** Text on a filled status colour: near-black on the pale dark-mode colours, white on the deep light-mode ones. */
fun onStatusColor(color: Color): Color = if (color.luminance() > 0.3f) Color(0xFF141414) else Color.White

fun badgeColor(badge: LineBadge, dark: Boolean): Color = when (badge) {
    LineBadge.OPEN_NOW -> statusColor(StatusChoice.OPEN, dark)
    LineBadge.OPENING_SOON -> statusColor(StatusChoice.SOON_1Y, dark)
    LineBadge.WAITING_110 -> statusColor(StatusChoice.BLOCKED_110, dark)
    LineBadge.UNRESOLVED -> statusColor(StatusChoice.UNKNOWN, dark)
    LineBadge.COMPLETE_FOR_NOW -> statusColor(StatusChoice.COMPLETE, dark)
    LineBadge.NOT_REVIEWED -> statusColor(StatusChoice.NOT_APPLICABLE, dark)
}

/** WCAG contrast ratio between two opaque colours. */
fun contrast(a: Color, b: Color): Float {
    val la = a.luminance(); val lb = b.luminance()
    return (maxOf(la, lb) + 0.05f) / (minOf(la, lb) + 0.05f)
}
