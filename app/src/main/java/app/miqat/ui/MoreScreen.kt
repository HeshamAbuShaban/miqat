package app.miqat.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import app.miqat.core.MomentCategory
import app.miqat.core.Qibla
import app.miqat.core.Moments

/**
 * «المUQ» — the index of everything else, with a LIVE preview on every tile.
 *
 * The settings tree is a tree, not a destination: it is opened once a week,
 * while the compass, the tasbih and the acts of worship are opened daily.
 * So the bar keeps five daily things, and this screen holds the rest — each
 * tile carrying its current state, so it reads before you tap it.
 */
@Composable
fun MoreScreen(
    state: AppState,
    fmt: Fmt,
    nowState: androidx.compose.runtime.State<Long>,
    onOpen: (MoreTarget) -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    // These screens show minutes, not seconds: subscribe to a minute bucket
    // so the 1 Hz tick does not rebuild their trees.
    val minuteBucket by androidx.compose.runtime.derivedStateOf {
        nowState.value / 60_000L
    }
    val now = minuteBucket * 60_000L
    val (y, m, d) = state.cityDate(now)
    val times = state.times(y, m, d)
    val (ty, tm, td) = state.cityTomorrow(now)
    val tomorrow = state.times(ty, tm, td)
    val nowMinutes = (state.cityHourOfDay(now) * 60).toInt()
    val timeline = rememberTimeline(state, now)

    // the next act of worship (of any kind) — the tasbih/acts preview
    val nextAct = timeline
        .filter { it.isEvent && it.category != MomentCategory.FASTING }
        .filter { it.minute > nowMinutes }
        .minByOrNull { it.minute }

    Column(
        Modifier
            .fillMaxWidth()
            .verticalScroll(androidx.compose.foundation.rememberScrollState())
            .padding(horizontal = 20.dp),
    ) {
        Spacer(Modifier.height(Space.md))
        Text(
            "المزيد",
            style = MaterialTheme.typography.headlineSmall,
            color = scheme.onBackground,
        )
        Text(
            "أدوات اليوم — مع حالتها الآن",
            style = MaterialTheme.typography.bodySmall,
            color = scheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(Space.md))

        // grouped by what you came for: worship first, then the tools,
        // then the app itself. Each tile keeps its live preview.
        val qibla = MoreTile(
            "القبلة",
            "${fmt.decimalUnit(Qibla.bearing(state.city.lat, state.city.lon), 1, "°")} · " +
                "${fmt.n(Qibla.distanceKm(state.city.lat, state.city.lon).toInt())} كم",
            MoreTarget.QIBLA,
        )
        val acts = MoreTile(
            "مواقيت العبادات",
            nextAct?.let { "${it.labelAr} · ${fmt.hhmm(it.minuteOfDay)}" } ?: "—",
            MoreTarget.ACTS,
        )
        val sunnah = MoreTile("أوقات السنة", "النوم والسحور والقيلولة وقيام الليل", MoreTarget.SUNNAH)
        val distance = MoreTile("البُعد عن ميقات", "كم مرّ منذ أيّ وقت", MoreTarget.DISTANCE)
        val gaps = MoreTile("المدد بين المواقيت", "كم يبقى بين كل موعد والذي يليه", MoreTarget.GAPS)
        val interval = MoreTile("احسب بين ميقوتين", "أيّ ميقوتين كان — من أيّ نوع", MoreTarget.INTERVAL)
        val settings = MoreTile("الإعدادات", "المظهر والحساب والإشعارات", MoreTarget.SETTINGS)

        // a dense index: one carved panel per group, one row per tool.
        // (The 2-column card grid made every choice a billboard.)
        listOf(
            "العبادة" to listOf(qibla, acts, sunnah),
            "الحساب" to listOf(distance, gaps, interval),
            "التطبيق" to listOf(settings),
        ).forEach { (label, group) ->
            Text(
                label,
                style = MaterialTheme.typography.labelSmall,
                color = scheme.onSurfaceVariant,
                modifier = Modifier.padding(bottom = Space.sm),
            )
            Column(
                Modifier
                    .fillMaxWidth()
                    .neuSurface(Radius.card, raised = false, depth = NeuDepth.SHALLOW),
            ) {
                group.forEachIndexed { i, tile ->
                    NavRow(tile.title, tile.preview, onClick = { onOpen(tile.target) })
                    if (i != group.lastIndex) {
                        Divider(Modifier.padding(horizontal = Space.lg))
                    }
                }
            }
            Spacer(Modifier.height(Space.lg))
        }

        Spacer(Modifier.height(Space.xxl))
    }
}

/** One tile of «المUQ». */
data class MoreTile(
    val title: String,
    val preview: String,
    val target: MoreTarget,
)

/** What a «المUQ» tile opens. */
enum class MoreTarget { QIBLA, ACTS, SUNNAH, DISTANCE, GAPS, INTERVAL, SETTINGS }
