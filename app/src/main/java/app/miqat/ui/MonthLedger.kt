package app.miqat.ui

import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import kotlinx.coroutines.launch
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.miqat.core.DstInfo
import app.miqat.core.Hijri
import app.miqat.core.IslamicDay
import app.miqat.core.MiqatData
import app.miqat.core.Moments
import java.util.Calendar

@Composable
internal fun MonthLedger(
    state: AppState,
    fmt: Fmt,
    days: List<Triple<Int, Int, Int>>,
    prayer: Int,
    title: String,
    primaryHijri: Boolean,
    onOpenDay: (Int, Int, Int) -> Unit,
    onShare: () -> Unit = {},
) {
    val scheme = MaterialTheme.colorScheme
    // each row keeps its OWN full date: in Hijri mode the window can span two
    // Gregorian months, so a bare day-of-month would mis-number and open wrong
    val rows = remember(days, prayer, primaryHijri, state.city.calcMethod, state.display.methodOverride, state.adjusts) {
        var prev: Int? = null
        days.map { (y, m, d) ->
            val t = state.times(y, m, d).list[prayer]
            val minute = (((t % 24.0) + 24.0) % 24.0 * 60).toInt()
            val label = if (primaryHijri) {
                Hijri.at(y, m, d, state.display.hijriOffsetDays).hDay
            } else d
            val delta = prev?.let { minute - it }
            prev = minute
            Triple(y, m, d) to Triple(label, minute, delta)
        }
    }
    Column(
        Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = Space.lg),
    ) {
        Text(
            "دفتر الشهر — ${PRAYER_NAMES[prayer]} في $title",
            style = MaterialTheme.typography.titleMedium,
            color = scheme.onSurface,
            modifier = Modifier.padding(bottom = Space.sm),
        )
        // share the month as a card
        NavRow(
            "مشاركة دفتر الشهر",
            "صورة واحدة فيها كل أيام الشهر — تُرسل كما هي",
            onShare,
        )
        Divider(Modifier.padding(horizontal = Space.lg))
        // the month at a glance, above the long list
        val clockList = rows.map { it.second.second }
        val biggest = rows.map { it.first to it.second }
            .filter { it.second.third != null }
            .maxByOrNull { kotlin.math.abs(it.second.third!!) }
        Text(
            "أقصر " + fmt.hhmm(clockList.min()) + " · أطول " + fmt.hhmm(clockList.max()) +
                (biggest?.let {
                    " · أكبر فرق " + "⁧" + fmt.signed(it.second.third!!) + " د⁩ (" +
                        fmt.n(it.first.third) + ")"
                } ?: ""),
            style = MaterialTheme.typography.labelSmall.copy(fontFamily = Plex),
            color = scheme.onSurfaceVariant,
            modifier = Modifier.padding(vertical = Space.sm),
        )
        rows.forEach { (date, cell) ->
            val (day, minute, delta) = cell
            Row(
                Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .neuClickable(label = "يوم ${fmt.n(day)}") {
                        onOpenDay(date.first, date.second, date.third)
                    }
                    .padding(vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        fmt.n(day),
                        style = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = TabularFigures),
                        color = scheme.onSurface,
                        modifier = Modifier.padding(end = Space.sm),
                    )
                    Text(
                        fmt.hhmm(minute),
                        style = MaterialTheme.typography.bodyLarge.copy(fontFeatureSettings = TabularFigures),
                        color = scheme.onSurface,
                    )
                    Text(
                        Hijri.weekdayAr(Hijri.at(date.first, date.second, date.third, state.display.hijriOffsetDays).weekday),
                        style = MaterialTheme.typography.labelSmall,
                        color = scheme.onSurfaceVariant,
                        modifier = Modifier.padding(start = Space.sm),
                    )
                }
                Text(
                    when {
                        delta == null -> ""
                        delta == 0 -> "—"
                        else -> "⁧${fmt.signed(delta)} د⁩"
                    },
                    style = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = TabularFigures),
                    color = if (delta == null || delta == 0) scheme.onSurfaceVariant else scheme.secondary,
                )
            }
            androidx.compose.material3.HorizontalDivider(color = scheme.outline)
        }
        Spacer(Modifier.height(Space.xxl))
    }
}

/** The year overlay: the chosen prayer across the twelve months. */
