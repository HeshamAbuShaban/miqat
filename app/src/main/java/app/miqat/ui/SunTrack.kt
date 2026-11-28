package app.miqat.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.absoluteOffset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.miqat.core.SunTrack as Track

/**
 * THE HOME HERO'S COMPANION — a carved trough with a real sun in it.
 *
 * The position is computed from the minutes of Fajr and Isha, NOT from a
 * `padding(end = …)`: in RTL `end` is the left edge, so that idiom would make
 * the sun travel from Isha to Fajr. The tick labels hang below the trough at
 * the SAME computed x (staggered in two rows so the 10%-apart dawn pair never
 * collides) — the mockup's even spacing only lined up at the two ends.
 */
@Composable
fun SunTrack(
    times: app.miqat.core.LocalPrayerTimes,
    nowMinutes: Int,
    fmt: Fmt,
) {
    val paper = isLightTheme()
    val scheme = MaterialTheme.colorScheme
    val dim = if (paper) Neo.paperDim else Neo.dim
    val faint = if (paper) Neo.paperDimSoft else Neo.dimSoft
    val ember = if (paper) Neo.paperEmber else Neo.ember
    val minutes = times.list.map(::minutesOf)
    val fajrMinutes = minutes.first()
    val ishaMinutes = minutes.last()
    val positions = Track.tickPositions(minutes, fajrMinutes, ishaMinutes)
    val night = Track.isNight(nowMinutes, fajrMinutes, ishaMinutes)
    val position = Track.positionFromRight(nowMinutes, fajrMinutes, ishaMinutes)
    val nextIndex = minutes.indexOfFirst { it > nowMinutes }.let { if (it < 0) 0 else it }

    Column(Modifier.fillMaxWidth()) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Bottom) {
            Text(
                "مسار الشمس",
                style = MaterialTheme.typography.labelMedium.copy(fontFamily = Plex),
                color = dim,
                modifier = Modifier.weight(1f),
            )
            Text(
                if (night) "القمر · بين العشاء والفجر" else "بين الفجر والعشاء",
                style = MaterialTheme.typography.labelSmall.copy(fontFamily = Plex),
                color = if (night) scheme.primary else dim,
            )
        }
        // the disc's halo reaches ~22dp above the trough: give it room so it
        // never prints over the header's words
        Spacer(Modifier.height(Space.xxl))

        BoxWithConstraints(
            Modifier
                .fillMaxWidth()
                .height(56.dp)
                .neuSurface(Radius.panel, raised = false, depth = NeuDepth.SHALLOW),
            // RTL: Box's default TopStart anchors children on the RIGHT, so a
            // physical x would run off-screen. TopEnd is the left edge.
            contentAlignment = Alignment.TopEnd,
        ) {
            val w = maxWidth
            // real ticks, at their true computed positions, right = Fajr
            minutes.forEachIndexed { i, minute ->
                val x = (w * (1f - positions[i]) - 1.dp).coerceIn(0.dp, (w - 2.dp).coerceAtLeast(0.dp))
                val loud = i == nextIndex
                Box(
                    Modifier
                        .absoluteOffset(x = x, y = if (loud) 19.dp else 22.dp)
                        .size(width = 2.dp, height = if (loud) 18.dp else 12.dp)
                        .background(
                            if (loud) ember else faint,
                            androidx.compose.foundation.shape.RoundedCornerShape(1.dp),
                        ),
                )
            }
            // the glow is wider than the trough; it must bleed past the disc
            val diameter = 100.dp
            // the disc's CENTRE runs from 22dp inside the right edge (Fajr)
            // to 22dp inside the left edge (Isha); physical x, not RTL `end`.
            val centreX = 22.dp + (w - 44.dp) * (1f - position)
            Box(
                Modifier
                    .absoluteOffset(x = centreX - diameter / 2, y = 28.dp - diameter / 2)
                    .size(diameter),
            ) {
                Canvas(Modifier.matchParentSize()) {
                    val c = Offset(size.width / 2f, size.height / 2f)
                    val r = 22.dp.toPx()
                    val glow = 50.dp.toPx()
                    val brass = Neo.sunMid
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                brass.copy(alpha = if (night) 0.18f else 0.52f),
                                brass.copy(alpha = if (night) 0.06f else 0.16f),
                                Color.Transparent,
                            ),
                            center = c, radius = glow,
                        ),
                        radius = glow, center = c,
                    )
                    if (night) {
                        val pale = Neo.moonPale
                        drawCircle(pale.copy(alpha = 0.95f), r * 0.86f, c)
                        // a second, surface-coloured disc carves the crescent
                        drawCircle(
                            if (paper) Neo.paperBg else Neo.bg,
                            r * 0.78f,
                            c + Offset(r * 0.38f, -r * 0.14f),
                        )
                    } else {
                        drawCircle(
                            brush = Brush.radialGradient(
                                colors = listOf(
                                    Neo.sunCore, Neo.sunMid, Neo.sunDeep,
                                    Neo.sunEdge, Neo.sunRim,
                                ),
                                center = c + Offset(-r * 0.30f, -r * 0.38f),
                                radius = r * 1.25f,
                            ),
                            radius = r, center = c,
                        )
                        val spec = c + Offset(-r * 0.36f, -r * 0.36f)
                        drawCircle(
                            brush = Brush.radialGradient(
                                colors = listOf(Color.White.copy(alpha = 0.72f), Color.Transparent),
                                center = spec, radius = r * 0.55f,
                            ),
                            radius = r * 0.5f, center = spec,
                        )
                    }
                }
            }
        }

        // two staggered rows: the label for tick i sits at the tick's own x.
        BoxWithConstraints(
            Modifier.fillMaxWidth().height(64.dp),
            contentAlignment = Alignment.TopEnd,
        ) {
            val w = maxWidth
            minutes.forEachIndexed { i, minute ->
                val labelW = 52.dp
                val x = (w * (1f - positions[i]) - labelW / 2)
                    .coerceIn(0.dp, (w - labelW).coerceAtLeast(0.dp))
                val y = if (i % 2 == 0) 2.dp else 34.dp
                Column(
                    Modifier
                        .absoluteOffset(x = x, y = y)
                        .width(labelW),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        PRAYER_NAMES[i],
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = Plex, fontSize = 10.sp),
                        color = if (i == nextIndex) ember else dim,
                        textAlign = TextAlign.Center,
                    )
                    Text(
                        fmt.hhmmShort(minute),
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontFamily = Kufi, fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            fontFeatureSettings = TabularFigures,
                        ),
                        color = if (i == nextIndex) ember else faint,
                        textAlign = TextAlign.Center,
                    )
                }
            }
        }
    }
}
