package balling.family.descendancytracker.ui.map

import android.provider.Settings
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import balling.family.descendancytracker.core.model.Person
import balling.family.descendancytracker.ui.theme.LocalDarkTheme

/**
 * The Family Map's own look: an atlas palette, parchment and navy ink by day, parchment on midnight navy by night.
 * Sage draws relationships (a cooler blue-green for ancestors), amber is kept for work that is ready, and a muted
 * terracotta marks research gaps when they are turned on. Everything else stays quiet, so colour always means
 * something.
 */
@Immutable
data class MapColors(
    val background: Color,
    /** The faint wash behind the person in focus. */
    val halo: Color,
    val ink: Color,
    val inkMuted: Color,
    /** People: ancestors a little cooler, descendants a little warmer, partners and siblings neutral. */
    val ancestorSurface: Color,
    val descendantSurface: Color,
    val neutralSurface: Color,
    val nameplate: Color,
    /** Parent and child lines, spouse lines and junctions. */
    val line: Color,
    /** Lines above the person in focus. */
    val ancestorLine: Color,
    /** Labels for a generation ("PARENTS") and buttons. */
    val label: Color,
    /** Work ready: the ring, the badge and its text. */
    val ready: Color,
    val onReady: Color,
    val readyInk: Color,
    /** A research gap, shown only with Research gaps on. */
    val gap: Color,
    val monogramFill: Color,
) {
    companion object {
        val Light = MapColors(
            background = Color(0xFFF5EFE2),
            halo = Color(0x55E3D3A8),
            ink = Color(0xFF1D2838),
            inkMuted = Color(0xFF59616D),
            ancestorSurface = Color(0xFFE9EFEA),
            descendantSurface = Color(0xFFFAF3E4),
            neutralSurface = Color(0xFFF0EADC),
            nameplate = Color(0xFFFFFCF4),
            line = Color(0xFF7D9C90),
            ancestorLine = Color(0xFF6E90A0),
            label = Color(0xFF3E6A5F),
            ready = Color(0xFFE2A632),
            onReady = Color(0xFF231800),
            readyInk = Color(0xFF7A5200),
            gap = Color(0xFFA6452B),
            monogramFill = Color(0xFFE2E9E1),
        )
        val Dark = MapColors(
            background = Color(0xFF0E1726),
            halo = Color(0x33E8D9B0),
            ink = Color(0xFFF2E8D2),
            inkMuted = Color(0xFFB6AE9B),
            ancestorSurface = Color(0xFF152A33),
            descendantSurface = Color(0xFF1F293A),
            neutralSurface = Color(0xFF1A2436),
            nameplate = Color(0xFF17243A),
            line = Color(0xFF7FA79B),
            ancestorLine = Color(0xFF86ADBB),
            label = Color(0xFF9CC5B9),
            ready = Color(0xFFE8B04A),
            onReady = Color(0xFF2A1D00),
            readyInk = Color(0xFFF3C977),
            gap = Color(0xFFE49B83),
            monogramFill = Color(0xFF243447),
        )
    }
}

val LocalMapColors = staticCompositionLocalOf { MapColors.Light }

object MapTheme {
    val colors: MapColors
        @Composable @ReadOnlyComposable get() = LocalMapColors.current

    /** The map's palette for the app's current brightness. */
    @Composable
    @ReadOnlyComposable
    fun forTheme(): MapColors = if (LocalDarkTheme.current) MapColors.Dark else MapColors.Light
}

/** Names are set in a serif, like an atlas or a family register; everything else stays in the app's sans. */
object MapType {
    val focusName = TextStyle(fontFamily = FontFamily.Serif, fontWeight = FontWeight.SemiBold, fontSize = 26.sp, lineHeight = 32.sp)
    val name = TextStyle(fontFamily = FontFamily.Serif, fontWeight = FontWeight.SemiBold, fontSize = 16.sp, lineHeight = 20.sp)
    val smallName = TextStyle(fontFamily = FontFamily.Serif, fontWeight = FontWeight.Medium, fontSize = 14.sp, lineHeight = 18.sp)
    /** "PARENTS", "STARTING PERSON": small capitals, widely spaced. */
    val generation = TextStyle(fontWeight = FontWeight.SemiBold, fontSize = 11.sp, lineHeight = 16.sp, letterSpacing = 1.6.sp)
}

/**
 * Where the lines run down the left of the families: the line from the person in focus, the line their children hang
 * from, and the line grandchildren hang from. People sit just right of the line they hang from.
 */
object Rail {
    val focus = 14.dp
    val children = 38.dp
    val grandchildren = 66.dp
    val partnerStart = 56.dp
    val childStart = 56.dp
    val grandchildStart = 82.dp
    /** How far a branch curves as it leaves a line. */
    val bend = 10.dp
}

/** How a line looks: one line for parent and child, two for a marriage, dashed where a link is partial or unrecorded. */
enum class LineStyle { SOLID, DOUBLE, DASHED }

/** Part of a row's height a vertical line covers: all of it, down to the branch, or from the branch down. */
enum class Span { FULL, TOP, BOTTOM }

data class VLine(val x: Dp, val span: Span, val style: LineStyle = LineStyle.SOLID)

/** A branch leaving a vertical line at [fromX] with a rounded bend and running across to [toX], at mid-height. */
data class Branch(val fromX: Dp, val toX: Dp, val style: LineStyle = LineStyle.SOLID, val junctionAt: Dp? = null)

/**
 * True when the system asks for less motion (Settings → Accessibility → Remove animations, or animator scale 0): then
 * nothing slides or draws in, it is simply there.
 */
@Composable
fun rememberReducedMotion(): Boolean {
    val context = LocalContext.current
    return remember {
        Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f
    }
}

/** 0 to 1 the first time something appears, so its lines draw in; straight to 1 with reduced motion. */
@Composable
fun rememberDrawIn(reduced: Boolean, delayMillis: Int = 0): Float {
    val progress = remember { Animatable(if (reduced) 1f else 0f) }
    LaunchedEffect(Unit) {
        if (!reduced) progress.animateTo(1f, tween(durationMillis = 520, delayMillis = delayMillis, easing = FastOutSlowInEasing))
    }
    return progress.value
}

/** Generations open downwards and fade in; closed the same way back. Nothing moves with reduced motion. */
fun mapEnter(reduced: Boolean): EnterTransition =
    if (reduced) EnterTransition.None else expandVertically(tween(320, easing = FastOutSlowInEasing)) + fadeIn(tween(260, delayMillis = 60))

fun mapExit(reduced: Boolean): ExitTransition =
    if (reduced) ExitTransition.None else shrinkVertically(tween(260, easing = FastOutSlowInEasing)) + fadeOut(tween(160))

/** Draws [path] in [style], up to [progress] of its length. */
fun DrawScope.drawLine(path: Path, color: Color, style: LineStyle, progress: Float = 1f, background: Color = Color.Transparent, width: Dp = 2.dp) {
    val partial = if (progress >= 1f) path else Path().also { out ->
        val measure = PathMeasure().apply { setPath(path, false) }
        measure.getSegment(0f, measure.length * progress.coerceIn(0f, 1f), out, true)
    }
    val px = width.toPx()
    when (style) {
        LineStyle.SOLID -> drawPath(partial, color, style = Stroke(px, cap = StrokeCap.Round))
        LineStyle.DASHED -> drawPath(partial, color, style = Stroke(px, cap = StrokeCap.Round, pathEffect = PathEffect.dashPathEffect(floatArrayOf(px * 3, px * 2.5f))))
        LineStyle.DOUBLE -> {
            // Two fine lines, the convention for a marriage.
            drawPath(partial, color, style = Stroke(px * 2.4f, cap = StrokeCap.Butt))
            drawPath(partial, background, style = Stroke(px * 0.8f, cap = StrokeCap.Butt))
        }
    }
}

/** A small filled node where lines meet: the place children descend from. */
fun DrawScope.junction(at: Offset, color: Color, background: Color, radius: Dp = 4.dp) {
    drawCircle(background, radius.toPx() + 2.dp.toPx(), at)
    drawCircle(color, radius.toPx(), at)
}

/**
 * The lines a row of the families carries: vertical [lines] passing through or ending at its middle, and an optional
 * [branch] at mid-height out to a person.
 */
fun Modifier.rails(lines: List<VLine>, branch: Branch?, color: Color, background: Color, progress: Float): Modifier =
    drawBehind {
        val mid = size.height / 2
        for (line in lines) {
            val x = line.x.toPx()
            val (top, bottom) = when (line.span) {
                Span.FULL -> 0f to size.height
                Span.TOP -> 0f to mid - (if (branch != null && branch.fromX == line.x) Rail.bend.toPx() else 0f)
                Span.BOTTOM -> mid to size.height
            }
            val path = Path().apply { moveTo(x, top); lineTo(x, top + (bottom - top) * progress) }
            drawLine(path, color, line.style, background = background)
        }
        if (branch != null) {
            val from = branch.fromX.toPx()
            val bend = Rail.bend.toPx()
            val path = Path().apply {
                moveTo(from, mid - bend)
                quadraticTo(from, mid, from + bend, mid)
                lineTo(branch.toX.toPx(), mid)
            }
            drawLine(path, color, branch.style, progress, background)
            branch.junctionAt?.let { if (progress > 0.6f) junction(Offset(it.toPx(), mid), color, background) }
        }
    }

/** Initials for a monogram: first and last word of the name, or "?" when there is no name. */
fun initials(person: Person): String {
    val words = person.displayName.split(' ', '-').filter { it.firstOrNull()?.isLetter() == true }
    return when {
        words.isEmpty() -> "?"
        words.size == 1 -> words[0].take(1).uppercase()
        else -> (words.first().take(1) + words.last().take(1)).uppercase()
    }
}

/**
 * A round monogram standing in for a portrait. Ancestors get an outline, descendants and partners a soft fill; work
 * ready puts an amber ring round it. The person's name is read out by the card, so the letters are hidden from
 * TalkBack.
 */
@Composable
fun Monogram(person: Person, size: Dp, ancestor: Boolean, ready: Boolean, modifier: Modifier = Modifier) {
    val c = MapTheme.colors
    val ring = if (ready) c.ready else if (ancestor) c.ancestorLine else c.line
    Box(
        modifier
            .size(size)
            .then(if (ready) Modifier.border(2.5.dp, c.ready, CircleShape).padding(3.dp) else Modifier)
            .background(if (ancestor) Color.Transparent else c.monogramFill, CircleShape)
            .border(if (ancestor) 1.5.dp else 1.dp, ring.copy(alpha = if (ready) 1f else 0.85f), CircleShape)
            .clearAndSetSemantics {},
        contentAlignment = Alignment.Center,
    ) {
        Text(
            initials(person),
            style = MaterialTheme.typography.labelLarge.copy(
                fontFamily = FontFamily.Serif,
                // Sized to the circle, not the text setting: the name beside it carries the reading size.
                fontSize = (size.value * 0.36f / LocalDensity.current.fontScale).sp,
                letterSpacing = 0.5.sp,
            ),
            color = if (ancestor) c.ancestorLine else c.ink,
            maxLines = 1,
        )
    }
}
