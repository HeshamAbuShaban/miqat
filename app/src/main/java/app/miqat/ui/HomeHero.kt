package app.miqat.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.miqat.core.IqamaPhase
import app.miqat.core.NumFmt
import app.miqat.core.Urgency
import app.miqat.core.UrgencyRules
import app.miqat.core.prayerPoints
import app.miqat.core.Timers

/**
 * THE HOME HERO — a carved well holding one answer, in the mockup's
 * hierarchy (docs/mockups/neumorphism.html `.hero-*`):
 *
 *   eyebrow   small dim context line            (11sp)
 *   name      the prayer, Kufi                  (16sp, text)
 *   time      ONE loud line, H:MM + :SS         (58sp + 26sp, Kufi, tabular)
 *   sub       the appointment + city, dim       (11sp)
 *
 * The three timing phases are inherited verbatim: before the adhan, the
 * adhan→iqama window, and elapsed-since-iqama — every phase renders in the
 * SAME shape, so nothing jumps. No sky painting.
 */
@Composable
internal fun HomeHero(
    state: AppState,
    fmt: Fmt,
    times: app.miqat.core.LocalPrayerTimes,
    tomorrowFajr: Double,
    nowState: State<Long>,
    cityLabel: String,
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
    val phase = when {
        timers.sinceIqamaPrayer != null -> IqamaPhase.SINCE
        state.display.showTimerIqama && timers.currentPrayer != null &&
            timers.iqamaIn != null -> IqamaPhase.PENDING
        else -> IqamaPhase.BEFORE_ADHAN
    }
    val paper = isLightTheme()
    val brass = if (paper) Neo.paperBrass else Neo.brass
    val teal = if (paper) Neo.paperTeal else Neo.teal
    val ember = if (paper) Neo.paperEmber else Neo.ember
    val dim = if (paper) Neo.paperDim else Neo.dim
    val textColor = MaterialTheme.colorScheme.onSurface

    // urgency only ever re-inks the loud line, in the ember direction
    val urgency = if (state.display.urgencyEnabled && phase == IqamaPhase.BEFORE_ADHAN) {
        UrgencyRules.of(
            timers.remainingSeconds,
            state.display.urgencySoonMinutes,
            state.display.urgencyImminentMinutes,
        )
    } else Urgency.CALM

    // ---- phase → copy. The shape never changes; only the words do. ----
    val name: String
    val ink: Color
    val seconds: Long
    val eyebrow: String
    val appointmentMinute: Int?
    val appointmentLabel: String

    when (phase) {
        IqamaPhase.PENDING -> {
            name = timers.iqamaPrayer ?: timers.currentPrayer ?: "الصلاة"
            ink = teal
            seconds = timers.iqamaSeconds
            eyebrow = "الإقامة القادمة"
            appointmentMinute = app.miqat.core.Prayers.minutesOf(liveHour + timers.iqamaSeconds / 3600.0)
            appointmentLabel = "الإقامة"
        }

        IqamaPhase.SINCE -> {
            name = timers.sinceIqamaPrayer ?: timers.currentPrayer ?: "الصلاة"
            ink = brass
            seconds = timers.sinceIqamaSeconds
            eyebrow = "منذ الإقامة"
            appointmentMinute = app.miqat.core.Prayers.minutesOf(liveHour - timers.sinceIqamaSeconds / 3600.0)
            appointmentLabel = "الإقامة"
        }

        IqamaPhase.BEFORE_ADHAN -> {
            name = timers.nextPrayer ?: "—"
            ink = when (urgency) {
                Urgency.CALM -> brass
                Urgency.SOON -> ember.copy(alpha = 0.85f)
                else -> ember
            }
            seconds = timers.remainingSeconds
            eyebrow = "الصلاة القادمة" + if (timers.nextIsTomorrow) " · غداً" else ""
            if (timers.iqamaPrayer != null && timers.iqamaPrayer == timers.nextPrayer) {
                appointmentMinute = app.miqat.core.Prayers.minutesOf(liveHour + timers.iqamaSeconds / 3600.0)
                appointmentLabel = "الإقامة"
            } else {
                appointmentMinute = app.miqat.core.Prayers.minutesOf(timers.nextAt)
                appointmentLabel = "الأذان"
            }
        }
    }

    Column(
        Modifier
            .fillMaxWidth()
            .neuSurface(Radius.hero, raised = false, depth = NeuDepth.DEEP)
            // mockup `.hero-well`: 28 top / 24 sides / 26 bottom
            .padding(top = 28.dp, bottom = 26.dp, start = 24.dp, end = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            eyebrow,
            style = MaterialTheme.typography.labelMedium.copy(
                fontFamily = Plex, fontSize = 11.sp, lineHeight = 11.sp,
                platformStyle = PlatformTextStyle(includeFontPadding = false),
            ),
            color = dim,
        )
        Spacer(Modifier.height(10.dp))

        Text(
            name,
            style = MaterialTheme.typography.titleMedium.copy(
                fontFamily = Kufi, fontSize = 16.sp, fontWeight = FontWeight.SemiBold,
                lineHeight = 16.sp, platformStyle = PlatformTextStyle(includeFontPadding = false),
            ),
            color = textColor,
        )
        Spacer(Modifier.height(14.dp))

        // ONE loud line: big H:MM, small :SS on the same baseline. Built as a
        // single LTR run so RTL never reorders the two halves.
        val total = seconds.coerceAtLeast(0L)
        val totalMin = total / 60L
        val big = NumFmt.digits("%02d:%02d".format(totalMin / 60, totalMin % 60), fmt.ar)
        val sec = NumFmt.digits(":%02d".format(total % 60), fmt.ar)
        val time = buildAnnotatedString {
            append("\u2066")
            append(big)
            withStyle(
                SpanStyle(
                    fontSize = 26.sp, fontWeight = FontWeight.SemiBold,
                    color = ink.copy(alpha = 0.62f),
                ),
            ) { append(sec) }
            append("\u2069")
        }
        Text(
            time,
            modifier = Modifier.fillMaxWidth().height(58.dp),
            style = MaterialTheme.typography.displayLarge.copy(
                fontFamily = Kufi, fontWeight = FontWeight.Bold, fontSize = 58.sp,
                lineHeight = 58.sp,
                fontFeatureSettings = TabularFigures, color = ink,
                platformStyle = PlatformTextStyle(includeFontPadding = false),
                lineHeightStyle = androidx.compose.ui.text.style.LineHeightStyle(
                    alignment = androidx.compose.ui.text.style.LineHeightStyle.Alignment.Center,
                    trim = androidx.compose.ui.text.style.LineHeightStyle.Trim.Both,
                ),
            ),
        )
        Spacer(Modifier.height(12.dp))

        Text(
            (appointmentMinute?.let { "$appointmentLabel ${fmt.hhmm(it)}" } ?: appointmentLabel) +
                " · " + cityLabel,
            style = MaterialTheme.typography.labelMedium.copy(
                fontFamily = Plex, fontSize = 11.sp, lineHeight = 11.sp,
                fontFeatureSettings = TabularFigures,
                platformStyle = PlatformTextStyle(includeFontPadding = false),
            ),
            color = dim,
        )
    }
}
