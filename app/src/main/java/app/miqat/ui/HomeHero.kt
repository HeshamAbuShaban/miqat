package app.miqat.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.miqat.core.IqamaPhase
import app.miqat.core.Moment
import app.miqat.core.Urgency
import app.miqat.core.UrgencyRules
import app.miqat.core.prayerPoints
import app.miqat.core.Timers

/**
 * THE HOME HERO — a carved well holding one answer.
 *
 * The three timing phases are inherited verbatim from the previous hero:
 * before the adhan, the adhan→iqama window, and elapsed-since-iqama. Only the
 * material changed: no sky painting, no stars, no coloured ground — the
 * countdown is brass on the same charcoal as everything else.
 */
@Composable
internal fun HomeHero(
    state: AppState,
    fmt: Fmt,
    times: app.miqat.core.LocalPrayerTimes,
    tomorrowFajr: Double,
    nowState: State<Long>,
    upcoming: List<Moment>,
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
    val scheme = MaterialTheme.colorScheme
    val paper = isLightTheme()
    val brass = if (paper) Neo.paperBrass else Neo.brass
    val teal = if (paper) Neo.paperTeal else Neo.teal
    val ember = if (paper) Neo.paperEmber else Neo.ember
    val dim = if (paper) Neo.paperDim else Neo.dim

    Column(
        Modifier
            .fillMaxWidth()
            .neuSurface(Radius.hero, raised = false, depth = NeuDepth.DEEP)
            .padding(horizontal = Space.lg, vertical = Space.xl),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            "الموعد القادم" + if (timers.nextIsTomorrow) " · غداً" else "",
            style = MaterialTheme.typography.labelMedium.copy(fontFamily = Plex, fontSize = 11.sp),
            color = dim,
        )
        Spacer(Modifier.height(Space.sm))

        when (phase) {
            IqamaPhase.PENDING -> {
                Text(
                    "بقي إلى إقامة " + (timers.iqamaPrayer ?: "الصلاة"),
                    style = MaterialTheme.typography.bodyMedium.copy(fontFamily = Plex),
                    color = teal,
                )
                Spacer(Modifier.height(Space.xs))
                Text(
                    isolate(fmt.hms(timers.iqamaSeconds)),
                    style = heroNumber(teal),
                )
                Text(
                    "منذ أذان " + (timers.currentPrayer ?: "الصلاة") + " " +
                        fmt.hms(timers.sinceSeconds),
                    style = MaterialTheme.typography.bodySmall.copy(fontFamily = Plex),
                    color = scheme.onSurface,
                )
                val whole = (timers.sinceSeconds + timers.iqamaSeconds).coerceAtLeast(1L)
                Spacer(Modifier.height(Space.md))
                Box(
                    Modifier.fillMaxWidth().height(4.dp)
                        .clip(RoundedCornerShape(2.dp))
                        .background(if (paper) Neo.paperBg else Neo.bg),
                ) {
                    Box(
                        Modifier.fillMaxWidth(timers.sinceSeconds.toFloat() / whole)
                            .height(4.dp).clip(RoundedCornerShape(2.dp))
                            .background(teal),
                    )
                }
            }

            IqamaPhase.SINCE -> {
                Text(
                    "منذ إقامة " + (timers.sinceIqamaPrayer ?: "الصلاة"),
                    style = MaterialTheme.typography.bodyMedium.copy(fontFamily = Plex),
                    color = brass,
                )
                Spacer(Modifier.height(Space.xs))
                Text(isolate(fmt.hms(timers.sinceIqamaSeconds)), style = heroNumber(brass))
                Text(
                    "داخل وقت " + (timers.currentPrayer ?: "الصلاة"),
                    style = MaterialTheme.typography.bodySmall.copy(fontFamily = Plex),
                    color = scheme.onSurface,
                )
            }

            IqamaPhase.BEFORE_ADHAN -> {
                val urgency = if (state.display.urgencyEnabled) {
                    UrgencyRules.of(
                        timers.remainingSeconds,
                        state.display.urgencySoonMinutes,
                        state.display.urgencyImminentMinutes,
                    )
                } else Urgency.CALM
                val ink = when (urgency) {
                    Urgency.CALM -> brass
                    Urgency.SOON -> ember.copy(alpha = 0.85f)
                    else -> ember
                }
                val total = timers.remainingSeconds
                // BIG is H:MM, SMALL is :SS — converting seconds to minutes
                // before the split is what keeps them from printing the same
                // seconds twice.
                val totalMin = total / 60L
                val big = app.miqat.core.NumFmt.digits(
                    "%02d:%02d".format(totalMin / 60, totalMin % 60), fmt.ar,
                )
                val sec = app.miqat.core.NumFmt.digits(":%02d".format(total % 60), fmt.ar)
                Row(verticalAlignment = Alignment.Bottom) {
                    Text(
                        isolate(sec),
                        style = MaterialTheme.typography.displayMedium.copy(
                            fontFamily = Kufi, fontSize = 26.sp, fontWeight = FontWeight.SemiBold,
                            fontFeatureSettings = TabularFigures,
                        ),
                        color = ink.copy(alpha = 0.62f),
                    )
                    Spacer(Modifier.width(2.dp))
                    Text(isolate(big), style = heroNumber(ink))
                }
                Text(
                    timers.nextPrayer ?: "—",
                    style = MaterialTheme.typography.headlineMedium.copy(
                        fontFamily = Kufi, fontSize = 26.sp,
                    ),
                    color = scheme.onSurface,
                )
            }
        }

        if (upcoming.isNotEmpty()) {
            Spacer(Modifier.height(Space.md))
            Text(
                "بعد ذلك · " + upcoming.take(2).joinToString(" · ") {
                    it.labelAr + " " + fmt.hhmmShort(it.minuteOfDay)
                },
                style = MaterialTheme.typography.labelSmall.copy(fontFamily = Plex, fontSize = 10.sp),
                color = dim,
            )
        }
    }
}

/** Kufi, 58sp, tabular — the one loud element on the screen. */
@Composable
private fun heroNumber(color: androidx.compose.ui.graphics.Color) =
    MaterialTheme.typography.displayLarge.copy(
        fontFamily = Kufi,
        fontWeight = FontWeight.Bold,
        fontSize = 58.sp,
        lineHeight = 64.sp,
        fontFeatureSettings = TabularFigures,
        color = color,
        // engraved: 0.7dp black offset, blur 0; physical (not RTL-mirrored)
        shadow = androidx.compose.ui.graphics.Shadow(
            color = androidx.compose.ui.graphics.Color.Black.copy(alpha = 0.7f),
            offset = androidx.compose.ui.geometry.Offset(0.7f, 0.7f),
            blurRadius = 0f,
        ),
    )

private fun isolate(s: String) = "\u2066$s\u2069"
