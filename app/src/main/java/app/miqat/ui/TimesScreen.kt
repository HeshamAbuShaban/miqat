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
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import app.miqat.core.Moments
import app.miqat.core.Proximity
import app.miqat.core.Surface
import app.miqat.core.TimerKind
import app.miqat.core.Urgency
import app.miqat.core.UrgencyRules
import app.miqat.core.WorshipWindows

/** Minutes-of-day for a fractional hour (same round-half-up as the donor). */
fun minutesOf(hours: Double): Int = app.miqat.core.Prayers.minutesOf(hours)

/**
 * TIMES — the day's schedule in one place: the six prayers (each with its own
 * dual clock) and the worship windows (each opening ITS OWN screen, not a line
 * in a list). This screen replaces the v1 stack of unrelated cards.
 */
@Composable
fun TimesScreen(
    state: AppState,
    fmt: Fmt,
    nowState: State<Long>,
    onOpenPrayer: (Int) -> Unit,
    onOpenActs: () -> Unit = {},
) {
    val now = nowState.value
    val (y, m, d) = state.cityDate(now)
    val (ty, tm, td) = state.cityTomorrow(now)
    val times = state.times(y, m, d)
    val tomorrow = state.times(ty, tm, td)
    val nowHour = state.cityHourOfDay(now)
    // THE timers — the same model the home uses (one clock for the app)
    val timers = app.miqat.core.Timers.of(
        app.miqat.core.prayerPoints(times, tomorrow.fajr, PRAYER_NAMES),
        nowHour,
        state.notifications.iqamaMinutes,
        iqamaFor = { state.iqamaMinutesFor(it) },
    )

    val night = WorshipWindows.night(maghrib = times.maghrib, fajrNext = tomorrow.fajr)
    val duha = WorshipWindows.duha(sunrise = times.sunrise, dhuhr = times.dhuhr)
    val sahar = WorshipWindows.sahar(maghrib = times.maghrib, fajrNext = tomorrow.fajr)

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = Space.lg),
    ) {
        Spacer(Modifier.height(Space.md))
        Text(
            "مواقيت اليوم",
            style = MaterialTheme.typography.headlineSmall,
            color = MaterialTheme.colorScheme.onBackground,
        )
        Spacer(Modifier.height(Space.sm))

        // the bridges are between PRAYERS, never between a prayer and a
        // sunnah marker parked on the same minute (that printed «٠ د»).
        // Each bridge is a SPAN: a number AND a proportional window.
        val nowMinute = (nowHour * 60).toInt()
        val points = times.list.map(::minutesOf) + (minutesOf(tomorrow.fajr) + 1440)
        val labels = PRAYER_NAMES + "الفجر غداً"
        // prayer index -> the NEXT PRAYER (sunrise, index 1, is a mark on the
        // sky, not a prayer: no bridge to or from it). 6 = tomorrow's Fajr.
        val nextPrayer = mapOf(0 to 2, 2 to 3, 3 to 4, 4 to 5, 5 to 6)
        val spans = nextPrayer.mapValues { (from, to) ->
            app.miqat.core.Span(points[from], points[to], nowMinute) to
                (labels[from] to labels[to])
        }

        // Each prayer is its OWN carved row (the mockup), not one raised card.
        PRAYER_NAMES.forEachIndexed { i, name ->
            // after the Isha the countdown BELONGS to tomorrow's Fajr — the
            // night must not go silent, and the row says «غداً»
            val isNext = timers.nextPrayer == name
            val isCurrent = timers.currentPrayer == name
            val urgency = if (state.display.urgencyEnabled && isNext) {
                UrgencyRules.of(
                    timers.remainingSeconds,
                    state.display.urgencySoonMinutes,
                    state.display.urgencyImminentMinutes,
                )
            } else Urgency.CALM
            PrayerRow(
                name = name,
                time = fmt.hhmm(minutesOf(times.list[i])) +
                    if (isNext && timers.nextIsTomorrow) " · غداً" else "",
                clock = buildList {
                    when {
                        isNext -> add(
                            Proximity.timerLine(
                                TimerKind.PRAYER_REMAINING, timers.remainingSeconds, name,
                            ).prefixAr + " " + fmt.hms(timers.remainingSeconds),
                        )
                        // the elapsed only exists inside the prayer's own window
                        isCurrent && timers.sinceWorthShowing -> add(
                            Proximity.timerLine(
                                TimerKind.ELAPSED, timers.sinceSeconds, name,
                            ).prefixAr + " " + fmt.hms(timers.sinceSeconds),
                        )
                    }
                    // the iqama is a real appointment of this row, not a setting
                    val iq = state.iqamaMinutesFor(PRAYER_KEY[i])
                    if (iq > 0) add("الإقامة " + fmt.hhmm(minutesOf(times.list[i]) + iq))
                }.joinToString(" · ").ifEmpty { null },
                highlighted = isNext,
                current = isCurrent,
                passed = minutesOf(times.list[i]) <= nowMinute,
                urgency = urgency,
                onClick = { onOpenPrayer(i) },
            )
            // the window to the NEXT PRAYER — a real span, never a ٠ د marker
            spans[i]?.let { (span, pair) ->
                if (state.display.showGaps && span.totalMin > 0 &&
                    state.display.gapCategories.contains(app.miqat.core.MomentCategory.PRAYER.labelAr)
                ) {
                    GapBridge(span, pair.first, pair.second, fmt)
                }
            }
        }

        // ONE entry to the acts that already own these windows; the day's
        // times are the whole first screen (the founder's nearest-first)
        Spacer(Modifier.height(Space.lg))
        NavRow(
            "مواقيت العبادات",
            "الضحى والأسحار والليل وأوقات السنة — في تبويب الطاعات",
            onOpenActs,
        )
        Spacer(Modifier.height(Space.xxl))
    }
}

@Composable
private fun PrayerRow(
    name: String,
    time: String,
    clock: String?,
    highlighted: Boolean,
    current: Boolean = false,
    passed: Boolean = false,
    urgency: Urgency = Urgency.CALM,
    onClick: () -> Unit,
) {
    val paper = isLightTheme()
    val dim = if (paper) Neo.paperDim else Neo.dim
    // one ink per state: next = ember, current = brass, passed = dim
    // theme-aware urgency: fixed dark ember is 2.9:1 on paper
    val urgent = if (paper) Neo.paperEmber else Neo.ember
    val ink = when {
        urgency == Urgency.IMMINENT || urgency == Urgency.NOW -> urgent
        urgency == Urgency.SOON -> if (paper) urgent else urgent.copy(alpha = 0.85f)
        highlighted -> MaterialTheme.colorScheme.tertiary
        current -> MaterialTheme.colorScheme.primary
        passed -> dim
        else -> MaterialTheme.colorScheme.onSurface
    }
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .padding(vertical = 6.dp)
            .neuSurface(Radius.row, raised = false, depth = NeuDepth.SHALLOW)
            .neuClickable(label = "$name — التفاصيل", onClick = onClick)
            .semantics(mergeDescendants = true) {}
            .padding(horizontal = Space.lg, vertical = Space.md),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                name,
                style = MaterialTheme.typography.bodyLarge,
                color = ink,
            )
            if (clock != null) {
                Text(
                    clock,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        Text(
            time,
            style = MaterialTheme.typography.titleMedium.copy(
                fontFamily = Kufi, fontFeatureSettings = TabularFigures,
            ),
            color = ink,
            maxLines = 1,
        )
    }
}

@Composable
private fun WorshipRow(
    title: String,
    value: String,
    blurb: String,
    onClick: () -> Unit,
) {
    Row(
        Modifier.fillMaxWidth().clickable { onClick() }.padding(vertical = Space.md),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // teal = a worship WINDOW (the palette's one rule: a point is gold,
        // a span is teal) — so the window rows never look like the prayer rows
        Box(
            Modifier
                .size(7.dp)
                .background(MaterialTheme.colorScheme.secondary, CircleShape),
        )
        Spacer(Modifier.width(Space.md))
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurface)
            Text(blurb, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Spacer(Modifier.width(Space.md))
        Text(value, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.secondary)
    }
}

/** A worship window gets a FULL SCREEN: what it is, when it is, and its source. */
