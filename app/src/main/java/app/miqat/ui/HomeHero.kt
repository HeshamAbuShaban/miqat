package app.miqat.ui

import androidx.compose.foundation.background
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.miqat.core.IqamaPhase
import app.miqat.core.NumFmt
import app.miqat.core.Prayers
import app.miqat.core.Urgency
import app.miqat.core.UrgencyRules
import app.miqat.core.prayerPoints
import app.miqat.core.Timers
import java.util.Locale
import kotlin.math.roundToLong

/**
 * THE HOME HERO — one carved well, one answer, in a readable hierarchy:
 *
 *   eyebrow   what this line is                (11sp, dim)
 *   name      the prayer                      (Kufi 16sp)
 *   time      ONE loud line H:MM + :SS         (58sp + 26sp, Kufi, tabular)
 *   sub       the context, in words            (12sp, dim; numbers stronger)
 *
 * The loud line ALWAYS counts down to the next appointment:
 *  - before the adhan: to the adhan;
 *  - in the adhan→iqama window (ONLY while that iqama belongs to the current
 *    prayer): to the iqama, with the time since the adhan demoted below;
 *  - after the iqama, for the WHOLE rest of the gap: back to the next adhan,
 *    with the two elapsed clocks (since adhan, since iqama) below.
 * Ink follows urgency (brass → ember) in every phase; the progress bar is
 * always present (brass) so the well never changes height.
 */
@Composable
internal fun HomeHero(
    state: AppState,
    fmt: Fmt,
    times: app.miqat.core.LocalPrayerTimes,
    tomorrowFajr: Double,
    nowState: State<Long>,
    onOpenTimes: () -> Unit = {},
) {
    // Only this leaf reads the 1 Hz clock; the rest of Home stays minute-based.
    val now = nowState.value
    val liveHour = state.cityHourOfDay(now)
    val timers = Timers.of(
        prayerPoints(times, tomorrowFajr, PRAYER_NAMES),
        liveHour,
        state.notifications.iqamaMinutes,
        iqamaFor = { state.iqamaMinutesFor(it) },
    )
    val scheme = MaterialTheme.colorScheme
    val paper = isLightTheme()
    val brass = if (paper) Neo.paperBrass else Neo.brass
    val ember = if (paper) Neo.paperEmber else Neo.ember
    val dim = if (paper) Neo.paperDim else Neo.dim
    // numbers one step stronger than their labels: onSurface, not the same
    // dim the label uses (in dark they were identical)
    val ink2 = scheme.onSurface

    // ---- the phase, anchored to the CURRENT prayer's own iqama --------------
    val currentIdx = PRAYER_NAMES.indexOf(timers.currentPrayer)
    val currentDelay =
        if (currentIdx >= 0) state.iqamaMinutesFor(app.miqat.core.Prayers.KEYS[currentIdx]) else 0
    val iqamaHour =
        if (currentIdx >= 0 && currentDelay > 0) times.list[currentIdx] + currentDelay / 60.0
        else null
    // after the iqama: no one-hour cap (that cap belongs to the old "منذ الإقامة"
    // line); this lasts until the next adhan
    val pastIqama = iqamaHour != null && liveHour >= iqamaHour &&
        liveHour - iqamaHour < 12.0
    val sinceIqamaSeconds =
        if (pastIqama) ((liveHour - iqamaHour!!) * 3600.0).roundToLong() else 0L
    val showIqama = state.display.showTimerIqama
    val pendingForCurrent = showIqama &&
        timers.iqamaPrayer != null && timers.iqamaPrayer == timers.currentPrayer &&
        timers.iqamaIn != null && !pastIqama
    val phase = when {
        pendingForCurrent -> IqamaPhase.PENDING
        showIqama && pastIqama -> IqamaPhase.SINCE
        else -> IqamaPhase.BEFORE_ADHAN
    }

    fun urgencyOf(seconds: Long): Urgency = if (state.display.urgencyEnabled) {
        UrgencyRules.of(
            seconds,
            state.display.urgencySoonMinutes,
            state.display.urgencyImminentMinutes,
        )
    } else Urgency.CALM

    fun inkOf(u: Urgency): Color = when (u) {
        Urgency.CALM -> brass
        Urgency.SOON -> ember.copy(alpha = 0.85f)
        else -> ember
    }

    val name: String
    val seconds: Long
    val ink: Color
    val eyebrow: String
    val sub: AnnotatedString

    fun pair(label: String, value: String): AnnotatedString = buildAnnotatedString {
        withStyle(SpanStyle(color = dim)) { append(label) }
        withStyle(SpanStyle(color = ink2)) { append(value) }
    }

    // the clock since the adhan is always part of the hero, in every phase
    fun sinceAdhan(): AnnotatedString? =
        if (timers.currentPrayer != null) pair("منذ الأذان ", fmt.hms(timers.sinceSeconds))
        else null

    when (phase) {
        IqamaPhase.PENDING -> {
            ink = inkOf(urgencyOf(timers.iqamaSeconds))
            name = timers.iqamaPrayer ?: timers.currentPrayer ?: "الصلاة"
            seconds = timers.iqamaSeconds
            eyebrow = "الإقامة القادمة"
            sub = sinceAdhan() ?: pair("إلى الإقامة ", fmt.hms(timers.iqamaSeconds))
        }

        IqamaPhase.SINCE -> {
            ink = inkOf(urgencyOf(timers.remainingSeconds))
            name = timers.nextPrayer ?: "—"
            seconds = timers.remainingSeconds
            eyebrow = "الصلاة القادمة"
            sub = buildAnnotatedString {
                sinceAdhan()?.let { append(it) }
                if (sinceIqamaSeconds > 0) {
                    if (length > 0) append(" · ")
                    append(pair("منذ الإقامة ", fmt.hms(sinceIqamaSeconds)))
                }
            }
        }

        IqamaPhase.BEFORE_ADHAN -> {
            ink = inkOf(urgencyOf(timers.remainingSeconds))
            name = timers.nextPrayer ?: "—"
            seconds = timers.remainingSeconds
            eyebrow = "الصلاة القادمة" + if (timers.nextIsTomorrow) " · غداً" else ""
            val appointment =
                if (showIqama && timers.iqamaPrayer == timers.nextPrayer && timers.iqamaIn != null) {
                    "الإقامة " + fmt.hhmm(Prayers.minutesOf(liveHour + timers.iqamaSeconds / 3600.0))
                } else {
                    "الأذان " + fmt.hhmm(Prayers.minutesOf(timers.nextAt))
                }
            sub = buildAnnotatedString {
                withStyle(SpanStyle(color = ink2)) { append(appointment) }
                sinceAdhan()?.let {
                    append(" · ")
                    append(it)
                }
            }
        }
    }

    // Always a bar, always the same height: progress through the current span.
    val fraction = when {
        phase == IqamaPhase.PENDING ->
            timers.sinceSeconds.toFloat() / (timers.sinceSeconds + timers.iqamaSeconds).coerceAtLeast(1L)
        timers.currentPrayer != null ->
            timers.sinceSeconds.toFloat() / (timers.sinceSeconds + timers.remainingSeconds).coerceAtLeast(1L)
        else -> 0f
    }.coerceIn(0f, 1f)

    Column(
        Modifier
            .fillMaxWidth()
            .neuSurface(Radius.hero, raised = false, depth = NeuDepth.DEEP)
            .padding(horizontal = Space.lg, vertical = Space.xl),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            eyebrow,
            style = MaterialTheme.typography.labelMedium.copy(
                fontFamily = Plex, fontSize = 11.sp, lineHeight = 16.sp,
            ),
            color = dim,
            maxLines = 1,
        )
        Spacer(Modifier.height(4.dp))
        Text(
            name,
            style = MaterialTheme.typography.titleMedium.copy(
                fontFamily = Kufi, fontSize = 16.sp, lineHeight = 22.sp,
                fontWeight = FontWeight.SemiBold,
            ),
            color = scheme.onSurface,
        )
        Spacer(Modifier.height(14.dp))

        // ONE loud line, one LTR run: H:MM large, :SS small on the same
        // baseline. The split is in MINUTES so seconds never print twice.
        val total = seconds.coerceAtLeast(0L)
        val totalMin = total / 60L
        val big = NumFmt.digits(
            String.format(Locale.ROOT, "%d:%02d", totalMin / 60, totalMin % 60), fmt.ar,
        )
        val sec = NumFmt.digits(String.format(Locale.ROOT, ":%02d", total % 60), fmt.ar)
        val time = buildAnnotatedString {
            append("\u2066")
            append(big)
            withStyle(
                SpanStyle(
                    fontSize = 26.sp,
                    fontWeight = FontWeight.SemiBold,
                    // demoted but still legible: same ink, lower emphasis
                    color = ink.copy(alpha = 0.65f),
                ),
            ) { append(sec) }
            append("\u2069")
        }
        Text(
            time,
            // Kufi's line box can be ~2x its em; cap it to the intended line
            modifier = Modifier.capText(58f),
            style = MaterialTheme.typography.displayLarge.copy(
                fontFamily = Kufi, fontWeight = FontWeight.Bold, fontSize = 58.sp,
                lineHeight = 58.sp,
                fontFeatureSettings = TabularFigures, color = ink,
                platformStyle = PlatformTextStyle(includeFontPadding = false),
                lineHeightStyle = LineHeightStyle(
                    alignment = LineHeightStyle.Alignment.Center,
                    trim = LineHeightStyle.Trim.Both,
                ),
            ),
        )
        Spacer(Modifier.height(10.dp))

        Text(
            sub,
            style = MaterialTheme.typography.labelMedium.copy(
                fontFamily = Plex, fontSize = 12.sp, lineHeight = 18.sp,
                fontFeatureSettings = TabularFigures,
            ),
        )
        Spacer(Modifier.height(Space.md))
        Box(
            Modifier.fillMaxWidth().height(4.dp)
                .neuSurface(2.dp, raised = false, depth = NeuDepth.SHALLOW),
        ) {
            Box(
                Modifier.fillMaxWidth(fraction)
                    .fillMaxHeight()
                    .padding(1.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(brass),
            )
        }
    }
}
