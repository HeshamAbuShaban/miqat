package app.miqat.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.absoluteOffset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.miqat.core.SunTrack as Track

/**
 * THE HOME HERO'S COMPANION — a carved trough with a real sun in it, in the
 * mockup's `.sun-track-*` shape (docs/mockups/neumorphism.html):
 *
 *   wrap      invisible, radius 22, padding 22/20/18, no shadow
 *   header    «مسار الشمس» right · current span, brass Kufi 12sp, left
 *   track     52dp recessed, radius 14, subtle horizon line inside
 *   ticks     2dp, heights 8/12/14 (Fajr big, next prayer ember), REAL x
 *   disc      44dp metal sun, softer glow; a crescent at night
 *   labels    ONE row, six short names + Kufi time, space-between
 *
 * The position is computed from the minutes of Fajr and Isha, NOT from a
 * `padding(end = …)`: in RTL `end` is the left edge. RTL trap, twice proven:
 * `Modifier.offset(x)` is mirrored in RTL, and Box anchors on the physical
 * RIGHT; this uses `absoluteOffset` with a TopEnd anchor; 0% = Fajr at right.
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
    val text = scheme.onSurface
    val brass = if (paper) Neo.paperBrass else Neo.brass
    val ember = if (paper) Neo.paperEmber else Neo.ember
    val minutes = times.list.map(::minutesOf)
    val fajrMinutes = minutes.first()
    val ishaMinutes = minutes.last()
    val positions = Track.tickPositions(minutes, fajrMinutes, ishaMinutes)
    val night = Track.isNight(nowMinutes, fajrMinutes, ishaMinutes)
    val position = Track.positionFromRight(nowMinutes, fajrMinutes, ishaMinutes)

    // next PRAYER (sunrise is a mark, not a prayer); wrap to tomorrow's Fajr
    val prayerOrder = listOf(0, 2, 3, 4, 5)
    val nextIndex = prayerOrder.firstOrNull { minutes[it] > nowMinutes } ?: 0

    val span = trackSpan(minutes, nowMinutes, night)

    Column(
        Modifier
            .fillMaxWidth()
            // invisible wrap, radius 22, padding 22/20/18, no shadow
            .padding(top = 22.dp, bottom = 18.dp, start = 20.dp, end = 20.dp),
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Bottom) {
            Text(
                "مسار الشمس",
                style = MaterialTheme.typography.labelMedium.copy(
                    fontFamily = Plex, fontSize = 10.sp, fontWeight = FontWeight.SemiBold,
                    lineHeight = 10.sp, platformStyle = PlatformTextStyle(includeFontPadding = false),
                ),
                color = dim,
                modifier = Modifier.weight(1f),
            )
            Text(
                span,
                style = MaterialTheme.typography.labelMedium.copy(
                    fontFamily = Kufi, fontSize = 12.sp, fontWeight = FontWeight.Bold,
                    lineHeight = 12.sp, platformStyle = PlatformTextStyle(includeFontPadding = false),
                ),
                color = brass,
            )
        }
        Spacer(Modifier.height(16.dp))

        BoxWithConstraints(
            Modifier
                .fillMaxWidth()
                .height(52.dp)
                .neuSurface(Radius.row, raised = false, depth = NeuDepth.SHALLOW)
                .drawBehind {
                    // subtle horizon line inside, inset 14dp, warm at centre
                    val inset = 14.dp.toPx()
                    val y = size.height / 2f
                    drawLine(
                        brush = Brush.horizontalGradient(
                            listOf(
                                Color.Transparent,
                                Neo.sunCore.copy(alpha = 0.18f),
                                Color.Transparent,
                            ),
                        ),
                        start = Offset(inset, y),
                        end = Offset(size.width - inset, y),
                        strokeWidth = 1f,
                    )
                },
            // RTL: Box's default TopStart anchors children on the RIGHT, so a
            // physical x would run off-screen. TopEnd is the left edge.
            contentAlignment = Alignment.TopEnd,
        ) {
            val w = maxWidth
            val trackH = 52.dp
            // real ticks, at their true computed positions, right = Fajr
            minutes.forEachIndexed { i, _ ->
                val x = (w * (1f - positions[i]) - 1.dp).coerceIn(0.dp, (w - 2.dp).coerceAtLeast(0.dp))
                val isNext = i == nextIndex
                val h = when {
                    isNext -> 14.dp
                    i == 0 -> 12.dp
                    else -> 8.dp
                }
                Box(
                    Modifier
                        .absoluteOffset(x = x, y = (trackH - h) / 2)
                        .size(width = 2.dp, height = h)
                        .background(
                            when {
                                isNext -> ember
                                i == 0 -> dim
                                else -> if (paper) Neo.paperDim else Neo.dimSoft
                            },
                            RoundedCornerShape(1.dp),
                        ),
                )
            }
            // the disc's halo bleeds past the trough; the box is bigger than
            // the disc, centre at 22dp inside the trough, vertically centred
            val diameter = 120.dp
            val disc = 44.dp
            // disc CENTRE runs from 22dp inside the right edge (Fajr) to 22dp
            // inside the left edge (Isha); physical x, not RTL `end`.
            val centreX = 22.dp + (w - 44.dp) * (1f - position)
            Box(
                Modifier
                    .absoluteOffset(x = centreX - diameter / 2, y = trackH / 2 - diameter / 2)
                    .size(diameter),
            ) {
                Canvas(Modifier.matchParentSize()) {
                    val c = Offset(size.width / 2f, size.height / 2f)
                    val r = (disc / 2).toPx()
                    val brass = Neo.sunMid
                    // halo: two soft circles, 32dp + 60dp (mockup 0 0 32 + 0 0 60)
                    drawCircle(
                        brush = Brush.radialGradient(
                            listOf(brass.copy(alpha = if (night) 0.16f else 0.55f), Color.Transparent),
                            center = c, radius = 32.dp.toPx(),
                        ),
                        radius = 32.dp.toPx(), center = c,
                    )
                    drawCircle(
                        brush = Brush.radialGradient(
                            listOf(brass.copy(alpha = if (night) 0.06f else 0.25f), Color.Transparent),
                            center = c, radius = 60.dp.toPx(),
                        ),
                        radius = 60.dp.toPx(), center = c,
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
                        // metal sun: light upper-left, deep rim, subtle inset
                        drawCircle(
                            brush = Brush.radialGradient(
                                listOf(
                                    Neo.sunCore, Neo.sunMid, Neo.sunDeep,
                                    Neo.sunEdge, Neo.sunRim,
                                ),
                                center = c + Offset(-r * 0.30f, -r * 0.38f),
                                radius = r * 1.25f,
                            ),
                            radius = r, center = c,
                        )
                        // bottom inner shade
                        drawCircle(
                            brush = Brush.radialGradient(
                                listOf(Color.Transparent, Neo.brassDark.copy(alpha = 0.35f)),
                                center = c + Offset(0f, r * 0.55f), radius = r,
                            ),
                            radius = r, center = c,
                        )
                        // top inner highlight
                        drawCircle(
                            brush = Brush.radialGradient(
                                listOf(Color.White.copy(alpha = 0.56f), Color.Transparent),
                                center = c + Offset(0f, -r * 0.55f), radius = r,
                            ),
                            radius = r, center = c,
                        )
                        // specular highlight
                        val spec = c + Offset(-r * 0.36f, -r * 0.36f)
                        drawCircle(
                            brush = Brush.radialGradient(
                                listOf(Color.White.copy(alpha = 0.70f), Color.Transparent),
                                center = spec, radius = r * 0.55f,
                            ),
                            radius = r * 0.5f, center = spec,
                        )
                    }
                }
            }
        }
        Spacer(Modifier.height(10.dp))

        // ONE row of six short labels, space-between; name + Kufi time.
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Top,
        ) {
            SHORT_NAMES.forEachIndexed { i, short ->
                val loud = i == nextIndex
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        short,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = Plex, fontSize = 10.sp, lineHeight = 10.sp,
                            platformStyle = PlatformTextStyle(includeFontPadding = false),
                        ),
                        color = if (loud) ember else dim,
                        textAlign = TextAlign.Center,
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        fmt.hhmmShort(minutes[i]),
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = Kufi, fontSize = 10.sp, fontWeight = FontWeight.SemiBold,
                            lineHeight = 10.sp, fontFeatureSettings = TabularFigures,
                            platformStyle = PlatformTextStyle(includeFontPadding = false),
                        ),
                        color = if (loud) ember else text,
                        textAlign = TextAlign.Center,
                    )
                }
            }
        }
    }
}

/** mockup `.sun-labels` — six short names. */
private val SHORT_NAMES = listOf("فجر", "شروق", "ظهر", "عصر", "مغرب", "عشاء")

/** «بين X وY» — the span being stood in; night brackets Isha → Fajr. */
private fun trackSpan(minutes: List<Int>, nowMinutes: Int, night: Boolean): String {
    val fajr = minutes[0]
    val sunrise = minutes[1]
    val dhuhr = minutes[2]
    val asr = minutes[3]
    val maghrib = minutes[4]
    val isha = minutes[5]
    return when {
        nowMinutes >= isha || nowMinutes < fajr || night && nowMinutes < fajr ->
            "بين العشاء والفجر"
        nowMinutes < sunrise -> "بين الفجر والشروق"
        nowMinutes < dhuhr -> "بين الشروق والظهر"
        nowMinutes < asr -> "بين الظهر والعصر"
        nowMinutes < maghrib -> "بين العصر والمغرب"
        else -> "بين المغرب والعشاء"
    }
}
