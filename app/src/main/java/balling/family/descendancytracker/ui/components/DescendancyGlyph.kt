package balling.family.descendancytracker.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.dp

/** One filled node branching into two and then four outlined nodes, like the app icon. Decorative only. */
@Composable
fun DescendancyGlyph(color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier.clearAndSetSemantics { }) {
        val stroke = 1.5.dp.toPx()
        val r0 = size.height * 0.11f
        val r1 = size.height * 0.085f
        val r2 = size.height * 0.075f
        val top = Offset(size.width / 2, r0 + stroke)
        val y1 = size.height * 0.5f
        val y2 = size.height - r2 - stroke
        val mids = listOf(size.width * 0.27f, size.width * 0.73f)
        val leaves = listOf(0.1f, 0.42f, 0.58f, 0.9f).map { size.width * it }
        val line = Stroke(width = stroke, cap = StrokeCap.Round)
        fun branch(from: Offset, toXs: List<Float>, toY: Float, toR: Float) {
            val barY = (from.y + toY) / 2
            val path = Path().apply {
                moveTo(from.x, from.y); lineTo(from.x, barY)
                moveTo(toXs.first(), toY - toR); lineTo(toXs.first(), barY); lineTo(toXs.last(), barY); lineTo(toXs.last(), toY - toR)
            }
            drawPath(path, color, style = line)
        }
        branch(top.copy(y = top.y + r0), mids, y1, r1)
        branch(Offset(mids[0], y1 + r1), leaves.take(2), y2, r2)
        branch(Offset(mids[1], y1 + r1), leaves.drop(2), y2, r2)
        drawCircle(color, r0, top)
        mids.forEach { drawCircle(color, r1, Offset(it, y1), style = line) }
        leaves.forEach { drawCircle(color, r2, Offset(it, y2), style = line) }
    }
}
