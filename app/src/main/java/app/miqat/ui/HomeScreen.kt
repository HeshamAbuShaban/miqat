package app.miqat.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.absoluteOffset
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.miqat.core.DailyReminders
import app.miqat.core.DstInfo
import app.miqat.core.DstTransition
import app.miqat.core.Hijri
import app.miqat.core.HomeDensity
import app.miqat.core.IslamicDays
import app.miqat.core.Moment
import app.miqat.core.MomentCategory
import app.miqat.core.Moments
import app.miqat.core.Qibla
import java.util.Calendar
import java.util.TimeZone
import kotlin.math.roundToInt

/**
 * HOME (v4) — one raised answer, one carved sun track, then quiet wells.
 *
 * The identity, the occasion, the verse, the DST note and the qibla line all
 * survive — reshaped into the same material. What is gone is the second copy
 * of the six prayer times (the track's labels ARE the schedule now) and the
 * sky painting (the widget still owns that, in its own session).
 */
@Composable
fun HomeScreen(
    state: AppState,
    fmt: Fmt,
    nowState: State<Long>,
    onOpenTimes: () -> Unit,
    onOpenQibla: () -> Unit = {},
    onOpenPrayer: (Int) -> Unit = {},
    onOpenMore: () -> Unit = {},
    onOpenFasting: () -> Unit = {},
    onOpenDistance: () -> Unit = {},
    onOpenSunnah: () -> Unit = {},
) {
    val minuteBucket by remember { derivedStateOf { nowState.value / 60_000L } }
    val now = minuteBucket * 60_000L
    val (y, m, d) = state.cityDate(now)
    val times = state.times(y, m, d)
    val nowHour = state.cityHourOfDay(now)
    val (tyHome, tmHome, tdHome) = state.cityTomorrow(now)
    val tomorrowHome = state.times(tyHome, tmHome, tdHome)
    val timeline = rememberTimeline(state, now)
    val nowMinutes = (nowHour * 60).toInt()
    val density = state.display.homeDensity
    val cityLabel = if (state.usingGps) "موقعك الحالي" else state.city.ar.ifBlank { state.city.en }
    val paper = isLightTheme()
    val scheme = MaterialTheme.colorScheme
    val dim = if (paper) Neo.paperDim else Neo.dim
    val faint = if (paper) Neo.paperDimSoft else Neo.dimSoft
    val brass = if (paper) Neo.paperBrass else Neo.brass
    val teal = if (paper) Neo.paperTeal else Neo.teal
    val ember = if (paper) Neo.paperEmber else Neo.ember

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = Space.lg),
    ) {
        Spacer(Modifier.height(Space.md))

        // 1 — the identity: the place and the day
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            // two balanced columns, like the mockup header: place on the
            // start side, date on the end side. Each line ellipsizes instead
            // of pushing the other column out on a big font or a narrow phone.
            Column(Modifier.weight(1f), horizontalAlignment = Alignment.Start) {
                Text(
                    cityLabel,
                    style = MaterialTheme.typography.titleMedium,
                    color = scheme.onSurface,
                    maxLines = 1,
                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                )
                if (state.usingGps) {
                    Text(
                        "من نظام الموقع",
                        style = MaterialTheme.typography.labelSmall,
                        color = brass,
                        maxLines = 1,
                    )
                }
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    Hijri.label(Hijri.today(now, state.display.hijriOffsetDays), fmt.ar),
                    style = MaterialTheme.typography.bodySmall,
                    color = dim,
                    maxLines = 1,
                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                )
                Text(
                    IslamicDays.HIJRI_APPROX,
                    style = MaterialTheme.typography.labelSmall,
                    color = dim,
                    maxLines = 1,
                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                )
            }
            Spacer(Modifier.width(Space.md))
            // 30dp of visible mark, 48dp of touch target.
            Box(
                Modifier
                    .size(48.dp)
                    .neuClickable(label = "المزيد", onClick = onOpenMore),
                contentAlignment = Alignment.Center,
            ) {
                Box(
                    Modifier
                        .size(36.dp)
                        .neuSurface(Radius.card, raised = false, depth = NeuDepth.SHALLOW),
                    contentAlignment = Alignment.Center,
                ) {
                    BrandGlyph(kind = Glyph.GRID, active = false, size = 18.dp)
                }
            }
        }

        // 2 — the occasion, only on a day that has one
        IslamicDays.todayCard(Hijri.today(now, state.display.hijriOffsetDays))?.let { (title, sub) ->
            Spacer(Modifier.height(Space.md))
            NeoWell(Modifier.fillMaxWidth()) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        Modifier.size(8.dp).background(brass, CircleShape),
                    )
                    Spacer(Modifier.width(Space.md))
                    Column {
                        Text(title, style = MaterialTheme.typography.bodyLarge, color = scheme.onSurface)
                        Text(sub, style = MaterialTheme.typography.bodySmall, color = dim)
                    }
                }
            }
        }

        Spacer(Modifier.height(Space.lg))

        // 3 — THE hero and its instrument
        val upcoming = upcomingMoments(timeline, nowMinutes)
        Box(Modifier.fillMaxWidth().neuClickable(label = "المواقيت", onClick = onOpenTimes)) {
            HomeHero(
                state = state, fmt = fmt, times = times,
                tomorrowFajr = tomorrowHome.fajr,
                nowState = nowState,
                onOpenTimes = onOpenTimes,
            )
        }
        // «بعد ذلك» OUTSIDE the well: quiet context, and a door to the schedule
        if (upcoming.isNotEmpty()) {
            Spacer(Modifier.height(Space.sm))
            Text(
                "بعد ذلك · " + upcoming.take(2).joinToString(" · ") {
                    it.labelAr + " " + fmt.hhmmShort(it.minuteOfDay)
                },
                style = MaterialTheme.typography.labelSmall.copy(fontFamily = Plex, fontSize = 10.sp),
                color = dim,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .neuClickable(label = "المواقيت") { onOpenTimes() }
                    .padding(horizontal = Space.md),
            )
        }
        Spacer(Modifier.height(Space.md))
        Box(Modifier.fillMaxWidth().neuClickable(label = "المواقيت", onClick = onOpenTimes)) {
            SunTrack(times = times, nowMinutes = nowMinutes, fmt = fmt, onPickPrayer = onOpenPrayer)
        }
        Spacer(Modifier.height(Space.md))

        // 4 — the fasting window: honest copy, no claim about the person
        val imsakMinute = minutesOf(times.fajr) - state.imsakLeadMinutes
        val maghribMinute = minutesOf(times.maghrib)
        val tomorrowImsak = 1440 + minutesOf(tomorrowHome.fajr) - state.imsakLeadMinutes
        val fastingNow = nowMinutes >= imsakMinute && nowMinutes < maghribMinute
        val fastLabel = if (fastingNow) "نافذة الصيام · منذ الإمساك" else "نافذة الصيام · إلى الإمساك"
        val fastValue = when {
            fastingNow -> fmt.duration(nowMinutes - imsakMinute)
            nowMinutes < imsakMinute -> fmt.duration(imsakMinute - nowMinutes)
            else -> fmt.duration(tomorrowImsak - nowMinutes)
        }
        val fastMeta = if (fastingNow) {
            val pct = ((nowMinutes - imsakMinute).toFloat() /
                (maghribMinute - imsakMinute).coerceAtLeast(1) * 100f)
                .roundToInt().coerceIn(0, 100)
            "مضى ${fmt.n(pct)}٪ من النافذة"
        } else {
            "الإمساك " + fmt.hhmmShort(
                if (nowMinutes < imsakMinute) imsakMinute else tomorrowImsak % 1440,
            )
        }
        // FASTING CHANNEL — carved groove, teal liquid inside, NOT a raised card.
        // (mirrors the mockup; no `Neo.teal.copy(alpha=.4f)`, no `←`, no DEEP card)
        val total = (maghribMinute - imsakMinute).coerceAtLeast(1)
        // the liquid only exists INSIDE the fast window; before imsak and after
        // iftar the text counts down and the groove stays empty (it used to sit
        // full while counting to tomorrow's imsak)
        val elapsedFrac = if (fastingNow) {
            ((nowMinutes - imsakMinute).toFloat() / total).coerceIn(0f, 1f)
        } else 0f
        Column(
            Modifier
                .fillMaxWidth()
                .neuClickable(label = "التفاصيل في الصيام", onClick = onOpenFasting),
        ) {
            Text(fastLabel, style = MaterialTheme.typography.labelMedium.copy(fontFamily = Plex), color = dim)
            Spacer(Modifier.height(Space.xs))
            Text(
                buildAnnotatedString {
                    withStyle(
                        SpanStyle(
                            fontFamily = Kufi, fontSize = 16.sp, fontWeight = FontWeight.SemiBold,
                            color = if (fastingNow) teal else MaterialTheme.colorScheme.onSurface,
                        ),
                    ) { append(fastValue) }
                    if (fastingNow) {
                        withStyle(SpanStyle(fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)) {
                            append(" · متبقٍ ")
                            append(fmt.duration((maghribMinute - nowMinutes).coerceAtLeast(0)))
                        }
                    }
                },
            )
            Spacer(Modifier.height(Space.sm))
            // recessed track; teal fill inside the groove; 1dp brass tick at "now";
            // ember circle at the Iftar (maghrib) edge. RTL → "now" from right.
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(18.dp)
                    .neuSurface(Radius.row, raised = false, depth = NeuDepth.SHALLOW),
            ) {
                val paper = isLightTheme()
                val tealC = if (paper) Neo.paperTeal else Neo.teal
                val emberC = if (paper) Neo.paperEmber else Neo.ember
                // teal liquid inside the groove. RTL: Start = RIGHT = imsak, so
                // the liquid is anchored at imsak and grows toward iftar.
                if (fastingNow) {
                    Box(
                        Modifier
                            .fillMaxWidth(elapsedFrac)
                            .fillMaxHeight()
                            .padding(vertical = 2.dp)
                            .align(androidx.compose.ui.Alignment.CenterStart)
                            .background(tealC, androidx.compose.foundation.shape.RoundedCornerShape(Radius.row)),
                        contentAlignment = androidx.compose.ui.Alignment.CenterEnd, // liquid's left edge = now
                    ) {
                        // the now edge: a dark core inside a brass rule, legible
                        // on both the teal liquid and the carved track
                        Box(
                            Modifier.fillMaxHeight().width(3.dp).background(brass),
                            contentAlignment = androidx.compose.ui.Alignment.Center,
                        ) {
                            Box(
                                Modifier.fillMaxHeight().width(1.dp)
                                    .background(if (paper) Neo.paperBg else Neo.bg),
                            )
                        }
                    }
                }
                // imsak end (right in RTL)
                Box(
                    Modifier.size(5.dp).align(androidx.compose.ui.Alignment.CenterStart)
                        .background(tealC, androidx.compose.foundation.shape.CircleShape),
                )
                // iftar end (left in RTL)
                Box(
                    Modifier.size(7.dp).align(androidx.compose.ui.Alignment.CenterEnd)
                        .background(emberC, androidx.compose.foundation.shape.CircleShape),
                )
            }
            Spacer(Modifier.height(Space.xs))
            Text(fastMeta, style = MaterialTheme.typography.labelSmall.copy(fontFamily = Plex), color = dim)
        }
        Spacer(Modifier.height(Space.md))

        // 5 — three shortcuts, each a carved well (data-shaped, not a card)
        val saharMoment = timeline.firstOrNull { it.kind == Moments.SAHAR_START }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Space.md)) {
            ShelfWell("نوافذ اليوم", "التفاصيل", "الإمساك · الإفطار", teal, onOpenFasting, Modifier.weight(1f))
            ShelfWell("بين ميقاتين", "المسافة", "أي لحظتين", scheme.onSurface, onOpenDistance, Modifier.weight(1f))
            ShelfWell(
                "بعد المغرب", "الأسحار",
                "يبدأ " + (saharMoment?.let { fmt.hhmmShort(it.minuteOfDay) } ?: "—"),
                brass, onOpenSunnah, Modifier.weight(1f),
            )
        }
        Spacer(Modifier.height(Space.xl))

        // 6 — the daylight-saving notice
        if (state.display.showDstNotice && density == HomeDensity.FULL) {
            val transition = DstInfo.nextTransition(
                androidx.compose.ui.platform.LocalContext.current,
                zone = state.city.zone,
                zoneId = state.effectiveZoneId,
                nowMillis = now,
            )
            if (transition != null) {
                val days = (transition.atMillis - now) / 86_400_000L
                if (days in 0..30) {
                    val cal = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
                        timeInMillis = transition.atMillis
                    }
                    NeoWell(Modifier.fillMaxWidth()) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(Modifier.size(7.dp).background(ember, CircleShape))
                            Spacer(Modifier.width(Space.md))
                            Text(
                                "تغيّر التوقيت ${transition.directionAr}: الساعة " +
                                    "${DstTransition.fmtHours(kotlin.math.abs(transition.deltaHours))} " +
                                    "يوم ${fmt.n(cal.get(Calendar.DAY_OF_MONTH))}/" +
                                    "${fmt.n(cal.get(Calendar.MONTH) + 1)} — فتتغيّر مواعيد الصلوات في تلك الليلة.",
                                style = MaterialTheme.typography.bodySmall,
                                color = scheme.onSurface,
                            )
                        }
                    }
                    Spacer(Modifier.height(Space.lg))
                }
            }
        }

        // 7 — one verse, cited, and quiet
        if (state.display.showDailyReminder && density != HomeDensity.COMPACT) {
            val cal = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply { timeInMillis = now }
            val reminder = DailyReminders.forNow(nowHour, cal.get(Calendar.DAY_OF_YEAR))
            val (verse, source) = DailyReminders.line(reminder)
            NeoWell(Modifier.fillMaxWidth()) {
                // NeoWell is a Box: two sibling Texts would stack on each
                // other (the source printed over the verse). They are one column.
                Column(Modifier.fillMaxWidth()) {
                    Text(verse, style = MaterialTheme.typography.bodyLarge, color = scheme.onSurface)
                    Spacer(Modifier.height(Space.xs))
                    Text(source, style = MaterialTheme.typography.labelSmall, color = dim)
                }
            }
            Spacer(Modifier.height(Space.lg))
        }

        // 8 — the qibla, a destination not a fact
        if (state.display.showNearestMoment && density != HomeDensity.COMPACT) {
            val bearing = Qibla.bearing(state.city.lat, state.city.lon)
            val km = Qibla.distanceKm(state.city.lat, state.city.lon)
            Box(
                Modifier
                    .fillMaxWidth()
                    .neuSurface(Radius.card, raised = true, depth = NeuDepth.NORMAL)
                    .neuClickable(label = "القبلة", onClick = onOpenQibla)
                    .padding(Space.md),
            ) {
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("القبلة", style = MaterialTheme.typography.bodyMedium, color = dim)
                    Text(
                        "${fmt.decimalUnit(bearing, 1, "°")}، " +
                            (if (km < 1.0) "أقل من ١ كم" else "${fmt.n(km.toInt())} كم"),
                        style = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = TabularFigures),
                        color = scheme.onSurface,
                    )
                }
            }
        }
        Spacer(Modifier.height(80.dp)) // clearance under the floating nav
    }
}

/** A carved well — the new home's only container for quiet information. */
@Composable
private fun NeoWell(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Box(
        modifier.neuSurface(Radius.card, raised = false, depth = NeuDepth.SHALLOW)
            .padding(Space.md),
        content = { content() },
    )
}

@Composable
private fun ShelfWell(
    label: String,
    value: String,
    meta: String,
    tint: androidx.compose.ui.graphics.Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier
            .neuSurface(Radius.card, raised = true, depth = NeuDepth.NORMAL)
            .neuClickable(label = label, onClick = onClick)
            .padding(Space.md),
        verticalArrangement = Arrangement.spacedBy(Space.xs),
    ) {
        Text(
            label,
            style = MaterialTheme.typography.labelSmall.copy(fontFamily = Plex, fontSize = 10.sp),
            color = if (isLightTheme()) Neo.paperDim else Neo.dim,
            textAlign = TextAlign.Start,
        )
        Text(
            value,
            style = MaterialTheme.typography.titleSmall.copy(fontFamily = Kufi),
            color = tint,
        )
        Text(
            meta,
            style = MaterialTheme.typography.labelSmall.copy(fontFamily = Plex, fontSize = 10.sp),
            color = if (isLightTheme()) Neo.paperDim else Neo.dim,
        )
    }
}

/** The next three appointments of the day — «بعد ذلك». */
private fun upcomingMoments(timeline: List<Moment>, nowMinutes: Int): List<Moment> =
    timeline
        .filter {
            it.minute > nowMinutes &&
                it.isEvent &&
                it.category != MomentCategory.FASTING &&
                it.kind != Moments.SUNRISE
        }
        .sortedBy { it.minute }
        .take(3)
