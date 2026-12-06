package app.miqat.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * ONE STROKE FAMILY — v4: a single 2dp rounded outline on a 24-unit grid.
 * No fills, no duotone, no two weights. Selection changes COLOUR only.
 */
enum class Glyph { HORIZON, TICKS, DATES, CELL, SAJDA, GRID }

@Composable
fun BrandGlyph(
    kind: Glyph,
    active: Boolean,
    modifier: Modifier = Modifier,
    size: Dp = 22.dp,
) {
    val color = if (active) MaterialTheme.colorScheme.primary
    else MaterialTheme.colorScheme.onSurfaceVariant
    Canvas(modifier.size(size)) {
        val s = this.size.width / 24f
        fun p(x: Float, y: Float) = Offset(x * s, y * s)
        val w = 2f * s

        when (kind) {
            // HOME — a house with a roof (the ink-filled silhouette behind it)
            Glyph.HORIZON -> {
                val body = Path().apply {
                    moveTo(3f * s, 11f * s)
                    lineTo(12f * s, 3f * s)
                    lineTo(21f * s, 11f * s)
                    lineTo(21f * s, 20f * s)
                    lineTo(3f * s, 20f * s)
                    close()
                }
                drawPath(body, color, style = Stroke(width = w, cap = StrokeCap.Round))
            }

            // TIMES — a clock: the disc, then the two hands
            Glyph.TICKS -> {
                drawCircle(color, 9f * s, p(12f, 12f), style = Stroke(width = w))
                drawLine(color, p(12f, 7f), p(12f, 12f), w, StrokeCap.Round)
                drawLine(color, p(12f, 12f), p(15f, 14f), w, StrokeCap.Round)
            }

            // FASTING — the iftar: a glass of water and a piece of bread.
            // Four strokes, drawn large enough to read at 20dp.
            Glyph.DATES -> {
                val cup = Path().apply {
                    moveTo(4.5f * s, 12.5f * s)
                    lineTo(5f * s, 19f * s)
                    quadraticBezierTo(5.2f * s, 21f * s, 7.5f * s, 21f * s)
                    quadraticBezierTo(9.8f * s, 21f * s, 10f * s, 19f * s)
                    lineTo(10.5f * s, 12.5f * s)
                }
                drawPath(
                    cup, color,
                    style = Stroke(
                        width = w, cap = StrokeCap.Round,
                        join = androidx.compose.ui.graphics.StrokeJoin.Round,
                    ),
                )
                // the water
                drawLine(color, p(5.1f, 16.2f), p(9.9f, 16.2f), w * 0.8f, StrokeCap.Round)
                // the loaf: a domed top, a flat base
                val loaf = Path().apply {
                    moveTo(13f * s, 20.5f * s)
                    lineTo(13f * s, 15f * s)
                    quadraticBezierTo(13f * s, 10.8f * s, 17f * s, 10.8f * s)
                    quadraticBezierTo(21f * s, 10.8f * s, 21f * s, 15f * s)
                    lineTo(21f * s, 20.5f * s)
                    close()
                }
                drawPath(
                    loaf, color,
                    style = Stroke(
                        width = w, cap = StrokeCap.Round,
                        join = androidx.compose.ui.graphics.StrokeJoin.Round,
                    ),
                )
                // one score, so it reads as bread and not a rock
                drawLine(color, p(15.4f, 15.6f), p(16.8f, 14.2f), w * 0.7f, StrokeCap.Round)
                drawLine(color, p(17.9f, 15.6f), p(19.3f, 14.2f), w * 0.7f, StrokeCap.Round)
            }

            // CALENDAR — the page, its header rule, and two binding rings
            Glyph.CELL -> {
                val page = androidx.compose.ui.geometry.Rect(4f * s, 5f * s, 20f * s, 20f * s)
                drawRoundRect(color, page.topLeft, page.size,
                    androidx.compose.ui.geometry.CornerRadius(3f * s, 3f * s),
                    style = Stroke(width = w))
                drawLine(color, p(4f, 10f), p(20f, 10f), w)
                listOf(9f, 15f).forEach { x ->
                    drawLine(color, p(x, 3f), p(x, 7f), w, StrokeCap.Round)
                }
            }

            // ACTS — a mihrab arch on a floor line: the same 2dp geometry as
            // the rest of the family. (The old prostrating figure had cubic
            // curves at 1.8dp and read as a blob at 20dp.)
            Glyph.SAJDA -> {
                val arch = Path().apply {
                    moveTo(6f * s, 20f * s)
                    lineTo(6f * s, 11.5f * s)
                    cubicTo(6f * s, 7.8f * s, 8.8f * s, 5f * s, 12f * s, 5f * s)
                    cubicTo(15.2f * s, 5f * s, 18f * s, 7.8f * s, 18f * s, 11.5f * s)
                    lineTo(18f * s, 20f * s)
                }
                drawPath(
                    arch, color,
                    style = Stroke(
                        width = w,
                        cap = StrokeCap.Round,
                        join = androidx.compose.ui.graphics.StrokeJoin.Round,
                    ),
                )
                drawLine(color, p(3.5f, 20f), p(20.5f, 20f), w, StrokeCap.Round)
                // the lamp hanging in the niche
                drawCircle(
                    color, 1.7f * s, p(12f, 13.5f),
                    style = Stroke(width = w * 0.8f),
                )
            }

            // CONTEXTUAL TOOLS — four squares, as in the HTML header
            Glyph.GRID -> {
                listOf(4f, 14f).forEach { x ->
                    listOf(4f, 14f).forEach { y ->
                        val r = androidx.compose.ui.geometry.Rect(x * s, y * s, (x + 6) * s, (y + 6) * s)
                        drawRoundRect(color, r.topLeft, r.size,
                            androidx.compose.ui.geometry.CornerRadius(1.5f * s, 1.5f * s),
                            style = Stroke(width = w))
                    }
                }
            }
        }
    }
}
