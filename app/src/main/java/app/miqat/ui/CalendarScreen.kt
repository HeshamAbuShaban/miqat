package app.miqat.ui

import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.miqat.core.DstInfo
import app.miqat.core.Hijri
import app.miqat.core.IslamicDay
import app.miqat.core.MiqatData
import app.miqat.core.Moments
import java.util.Calendar

/**
 * CALENDAR — a worship ledger, not a grid of numbers (Design Council).
 *
 *  - the MONTH is the hub: one Hijri number per day + a fixed three-slot
 *    SIGIL STRIP (fast / event / rite) whose shapes never move;
 *  - the DAY is a sheet: the spine with the prayers as points, the windows as
 *    bands, the fast brackets, the Hajj pin;
 *  - the YEAR is an overlay from the prayer strip.
 *  - the MONTH LEDGER (every day's time) is a pull-up sheet, not a peer view;
 *  - "which prayer?" is a chip on the strip, not a settings prerequisite.
 */
@OptIn(ExperimentalMaterial3Api::class, androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
fun CalendarScreen(
    state: AppState,
    fmt: Fmt,
    nowState: androidx.compose.runtime.State<Long>,
    onOpenDay: (Int, Int, Int) -> Unit,
    onOpenPrayer: (Int) -> Unit = {},
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    // These screens show minutes, not seconds: subscribe to a minute bucket
    // so the 1 Hz tick does not rebuild their trees.
    val minuteBucket by androidx.compose.runtime.derivedStateOf {
        nowState.value / 60_000L
    }
    val now = minuteBucket * 60_000L
    val (cy, cm, _) = state.cityDate(now)
    var year by androidx.compose.runtime.saveable.rememberSaveable { mutableIntStateOf(cy) }
    var month by androidx.compose.runtime.saveable.rememberSaveable { mutableIntStateOf(cm) }
    var stripPrayer by androidx.compose.runtime.saveable.rememberSaveable {
        mutableIntStateOf(state.display.calendarPrayer)
    }
    var ledgerOpen by remember { mutableStateOf(false) }
    var yearOpen by remember { mutableStateOf(false) }
    var driftOpen by remember { mutableStateOf(false) }

    val d = state.display
    // WHAT THE CALENDAR IS ORGANIZED AROUND — the founder's "the method
    // highlights a context": the Hijri month, the Gregorian month, or the
    // worship the month holds.
    var axis by androidx.compose.runtime.saveable.rememberSaveable {
        mutableStateOf(
            when (runCatching { app.miqat.core.CalendarContext.valueOf(d.calendarContext) }.getOrNull()) {
                app.miqat.core.CalendarContext.GREGORIAN -> app.miqat.core.CalendarContext.GREGORIAN
                else -> app.miqat.core.CalendarContext.HIJRI // ACTS was never an axis
            },
        )
    }
    // A LENS, not a peer tab: the founder called the three-way split stupid.
    // The Hijri/Gregorian spine stays; this only dims what is not being sought.
    var lens by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf("الكل") }
    val lenses = listOf("الكل", "صيام", "مناسبات")
    val cityToday = state.cityDate(now)
    // the swipe: the month follows the finger and turns at the end (in RTL,
    // dragging to the LEFT is the next month)
    val window = remember(axis, year, month, d.hijriOffsetDays, cityToday) {
        app.miqat.core.CalendarWindows.build(
            context = axis,
            gregorianYear = year,
            gregorianMonth = month,
            hijriOffset = d.hijriOffsetDays,
            today = cityToday,
        )
    }
    // the days the GRID shows — the strip, the ledger and the export read them
    // (they used to read the Gregorian anchor, and so described another month)
    val windowDays = remember(window) {
        window.days.map { Triple(it.gregorianYear, it.gregorianMonth, it.gregorianDay) }
    }

    // the step: a Hijri month in the Hijri context, a Gregorian month in the
    // Gregorian contexts
    fun stepMonth(delta: Int) {
        if (axis == app.miqat.core.CalendarContext.HIJRI) {
            var hy = window.spineYear
            var hm = window.spineMonth + delta
            if (hm > 12) { hm = 1; hy++ }
            if (hm < 1) { hm = 12; hy-- }
            val anchor = app.miqat.core.CalendarWindows
                .anchorForHijriMonth(hy, hm, d.hijriOffsetDays)
            year = anchor.first
            month = anchor.second
        } else {
            month += delta
            if (month < 1) { month = 12; year-- }
            if (month > 12) { month = 1; year++ }
        }
    }

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = Space.md),
    ) {
        // THE HEAD — the screen names itself first (every peer tab does),
        // then the month: one name, one year, one span. The other axis is a
        // SPAN, never a bare name: a month that turns halfway through is
        // never hidden behind a half-title.
        Text(
            "التقويم",
            modifier = Modifier.padding(top = Space.md).capText(22f, 1.35f),
            style = MaterialTheme.typography.headlineSmall.copy(
                fontFamily = Kufi, fontSize = 22.sp, fontWeight = androidx.compose.ui.text.font.FontWeight.Bold,
            ),
            color = MaterialTheme.colorScheme.onBackground,
        )
        val monthNameAr = when (axis) {
            app.miqat.core.CalendarContext.HIJRI ->
                Hijri.MONTHS_AR[(window.spineMonth - 1).coerceIn(0, 11)]
            else ->
                app.miqat.core.MONTHS_AR_GREGORIAN[(window.spineMonth - 1).coerceIn(0, 11)]
        }
        // the turn: the span names the two months, this line names the DAY
        // the new one begins (the grid itself carries only a 12dp rule)
        val turnCell = window.days.firstOrNull { it.turnsHere && it.turnsToLabel.isNotEmpty() }
        Row(
            Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // in RTL the LEFT arrow steps back; the arrows were swapped once
            Box(
                Modifier.size(48.dp)
                    .neuSurface(24.dp, raised = true, depth = NeuDepth.SHALLOW)
                    .neuClickable(label = "الشهر السابق") { stepMonth(-1) },
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    Icons.AutoMirrored.Filled.KeyboardArrowLeft, null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Column(
                Modifier.weight(1f).padding(horizontal = Space.xs),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Row {
                    Text(
                        app.miqat.core.NumFmt.digits(monthNameAr, fmt.ar),
                        modifier = Modifier.alignByBaseline().capText(20f, 1.4f),
                        style = MaterialTheme.typography.titleLarge.copy(
                            fontFamily = Kufi,
                            fontSize = 20.sp,
                            lineHeight = 26.sp,
                            fontWeight = FontWeight.SemiBold,
                        ),
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                    )
                    Spacer(Modifier.width(5.dp))
                    Text(
                        app.miqat.core.NumFmt.digits("${window.spineYear}", fmt.ar),
                        modifier = Modifier.alignByBaseline().capText(15f, 1.4f),
                        style = MaterialTheme.typography.bodyMedium.copy(
                            fontFamily = Kufi,
                            fontSize = 15.sp,
                            lineHeight = 20.sp,
                            fontFeatureSettings = TabularFigures,
                        ),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                    )
                }
                Spacer(Modifier.height(2.dp))
                // ONE 11sp line: the other axis' span, bidi-isolated (a date
                // range inside an Arabic sentence) + the day it turns
                Text(
                    "\u2068" + app.miqat.core.NumFmt.digits(window.subtitleAr, fmt.ar) +
                        (turnCell?.let {
                            " · يبدأ " + it.turnsToLabel + " " + fmt.n(it.gregorianDay)
                        } ?: "") + "\u2069",
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                )
            }
            Box(
                Modifier.size(48.dp)
                    .neuSurface(24.dp, raised = true, depth = NeuDepth.SHALLOW)
                    .neuClickable(label = "الشهر التالي") { stepMonth(1) },
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    Icons.AutoMirrored.Filled.KeyboardArrowRight, null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        Spacer(Modifier.height(Space.sm))

        // ONE recessed tray, TWO groups: the axis (which calendar) and the
        // lens (what is being sought). They are the same kind of question
        // asked of the same ledger, so they share one object above the board;
        // the «العدسة» heading that used to separate them is gone.
        val todayHijri = app.miqat.core.Hijri.at(
            cityToday.first, cityToday.second, cityToday.third, d.hijriOffsetDays,
        )
        val onToday = when (axis) {
            app.miqat.core.CalendarContext.HIJRI ->
                window.spineYear == todayHijri.hYear && window.spineMonth == todayHijri.hMonth
            else -> window.spineYear == cityToday.first && window.spineMonth == cityToday.second
        }
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            // the tray is 3dp taller than its 48dp band ON PURPOSE: the inner
            // padding is real, and every chip keeps the platform's 48dp target
            Row(
                Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
                    .neuSurface(Radius.chip, raised = false, depth = NeuDepth.SHALLOW)
                    .padding(3.dp),
            ) {
                listOf(
                    app.miqat.core.CalendarContext.HIJRI,
                    app.miqat.core.CalendarContext.GREGORIAN,
                ).forEach { c ->
                    SegChip(
                        label = c.labelAr,
                        selected = c == axis,
                        a11y = "التقويم ${c.labelAr}",
                    ) {
                        axis = c
                        state.updateDisplay(d.copy(calendarContext = c.name))
                    }
                }
                // 12dp between the groups: two questions, one tray
                Spacer(Modifier.width(12.dp))
                lenses.forEach { l ->
                    SegChip(label = l, selected = l == lens, a11y = "العدسة $l") { lens = l }
                }
            }
            Spacer(Modifier.width(Space.sm))
            // «اليوم» — always visible; the way back is one tap, and it is
            // raised only when it would move something
            Box(
                Modifier
                    .heightIn(min = 48.dp)
                    .neuSurface(Radius.chip, raised = !onToday, depth = NeuDepth.SHALLOW)
                    .neuClickable(label = "العودة إلى اليوم") {
                        if (axis == app.miqat.core.CalendarContext.HIJRI) {
                            val a = app.miqat.core.CalendarWindows.anchorForHijriMonth(
                                todayHijri.hYear, todayHijri.hMonth, d.hijriOffsetDays,
                            )
                            year = a.first
                            month = a.second
                        } else {
                            val anchor = state.cityDate(now)
                            year = anchor.first
                            month = anchor.second
                        }
                    },
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    "اليوم",
                    style = MaterialTheme.typography.labelMedium,
                    color = if (onToday) MaterialTheme.colorScheme.onSurfaceVariant
                    else MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(horizontal = Space.sm),
                )
            }
        }

        // the FACT line — always present, never a placeholder: what this
        // month holds, under whichever lens is on («· مطابق» was noise)
        val fastN = window.days.count { it.isFast }
        val occN = window.days.count {
            it.isRite || it.occasion != app.miqat.core.DayOccasion.NONE
        }
        val factLine = when {
            lens == "الكل" ->
                "${fmt.n(window.days.size)} يوماً · ${fmt.n(fastN)} صيام · " +
                    "${fmt.n(occN)} مناسبة"
            lens == "صيام" -> when {
                fastN == 0 -> "لا صيام هذا الشهر"
                fastN in 3..10 -> "${fmt.n(fastN)} أيام صيام هذا الشهر"
                fastN == 2 -> "يومان صيام هذا الشهر"
                fastN == 1 -> "يوم صيام واحد هذا الشهر"
                else -> "${fmt.n(fastN)} يوم صيام هذا الشهر"
            }
            else -> when {
                occN == 0 -> "لا مناسبات هذا الشهر"
                occN in 3..10 -> "${fmt.n(occN)} أيام مناسبات هذا الشهر"
                occN == 2 -> "مناسبتان هذا الشهر"
                occN == 1 -> "مناسبة واحدة هذا الشهر"
                else -> "${fmt.n(occN)} يوم مناسبة هذا الشهر"
            }
        }
        Text(
            factLine,
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            modifier = Modifier.padding(vertical = Space.xs),
        )
        // THE MONTH BOARD: the grid is carved into the page as one object,
        // so the calendar is not a flat sheet of numbers with a screen behind.
        // No column rules and no week dividers: the cells are separated by one
        // 3dp gap (GRID_GAP), and the weekday header is the FIRST row of the
        // same seven columns with that same gap.
        Column(
            Modifier
                .fillMaxWidth()
                .neuSurface(Radius.panel, raised = false, depth = NeuDepth.SHALLOW)
                .clip(RoundedCornerShape(Radius.panel))
                .padding(BOARD_PAD),
            verticalArrangement = Arrangement.spacedBy(GRID_GAP),
        ) {
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(GRID_GAP),
            ) {
                FULL_WEEKDAYS.forEach { day ->
                    Text(
                        day,
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        maxLines = 1,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
            MonthGrid(
                all = List<app.miqat.core.CalendarCell?>(window.leadBlanks) { null } + window.days,
                axis = axis,
                showHijri = d.calendarShowHijri,
                showGregorian = d.calendarShowGregorian,
                showEvents = d.calendarShowEvents,
                fmt = fmt,
                onOpenDay = onOpenDay,
                onStepMonth = ::stepMonth,
                lens = lens,
            )
        } // month board
        // the calendar is tabular (Umm al-Qura), not a sighting
        Text(
            app.miqat.core.IslamicDays.HIJRI_APPROX,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = Space.md, vertical = 2.dp),
        )

        // the KEY: the chosen lens above decides which family of marks the
        // legend teaches, but the legend always teaches the WHOLE family.
        CalendarLegend(showEvents = d.calendarShowEvents)

        // «أقرب موعد ميقات» — one line, from the ONE proximity model; tapping
        // it opens that prayer's own detail (no new screen, no second clock)
        val nearToday = app.miqat.core.Dates.nextDay(
            cityToday.first, cityToday.second, cityToday.third,
        )
        val nearLine = app.miqat.core.DayLine.of(
            state.times(cityToday.first, cityToday.second, cityToday.third),
            state.times(nearToday.first, nearToday.second, nearToday.third).fajr,
            PRAYER_NAMES, ::minutesOf, state.imsakLeadMinutes,
        )
        val nearest = app.miqat.core.NearestMoment.find(
            nearLine, (state.cityHourOfDay(now) * 60).toInt(),
        )
        if (nearest != null) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .neuSurface(14.dp, raised = false, depth = NeuDepth.SHALLOW)
                    .neuClickable(label = "تفاصيل ${nearest.slot.labelAr}") {
                        onOpenPrayer(PRAYER_KEY.indexOf(nearest.slot.kind).coerceAtLeast(0))
                    }
                    .heightIn(min = 48.dp)
                    .padding(horizontal = Space.md, vertical = Space.sm),
                verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
            ) {
                Box(
                    Modifier.size(6.dp).clip(CircleShape)
                        .background(MaterialTheme.colorScheme.secondary),
                )
                Spacer(Modifier.width(Space.sm))
                Text(
                    "أقرب موعد: " + nearest.slot.labelAr,
                    style = MaterialTheme.typography.bodySmall.copy(fontFamily = Plex),
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    if (nearest.dayLabelAr != null) "${nearest.dayLabelAr} ${fmt.hhmm(nearest.clockMin)}"
                    else "\u2067" + fmt.duration(nearest.signedMin) + "\u2069",
                    style = MaterialTheme.typography.bodyMedium.copy(
                        fontFamily = Kufi, fontFeatureSettings = TabularFigures,
                    ),
                    color = MaterialTheme.colorScheme.secondary,
                )
            }
            Spacer(Modifier.height(Space.sm))
        }

        Spacer(Modifier.height(Space.md))

        // the DRIFT — one shared Expando, the very same PrayerStrip data
        Expando(
            id = "drift",
            openId = if (driftOpen) "drift" else null,
            onToggle = { driftOpen = it == "drift" },
            title = "انحراف ${PRAYER_NAMES[stripPrayer]} · هذا الشهر",
        ) {
            PrayerStrip(
                state = state,
                fmt = fmt,
                days = windowDays,
                prayer = stripPrayer,
                onPick = { stripPrayer = it; state.updateDisplay(d.copy(calendarPrayer = it)) },
                onLongPress = { yearOpen = true },
            )
        }

        Spacer(Modifier.height(Space.sm))
        if (d.calendarShowTable) Row(
            Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .neuClickable(label = "دفتر الشهر") { ledgerOpen = true }
                .padding(vertical = Space.sm),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                "دفتر الشهر — وقت ${PRAYER_NAMES[stripPrayer]} يوماً بيوم",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                "افتح",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary,
            )
        }

        Spacer(Modifier.height(Space.md))
    }

    if (ledgerOpen) {
        ModalBottomSheet(
            onDismissRequest = { ledgerOpen = false },
            sheetState = rememberModalBottomSheetState(),
            containerColor = MaterialTheme.colorScheme.surface,
        ) {
            MonthLedger(
                state = state,
                fmt = fmt,
                days = windowDays,
                prayer = stripPrayer,
                title = window.titleAr,
                primaryHijri = axis == app.miqat.core.CalendarContext.HIJRI,
                onOpenDay = { y, m, day ->
                    ledgerOpen = false
                    onOpenDay(y, m, day)
                },
                onShare = {
                    // the month's ledger, as a card you can share
                    val rows = app.miqat.ui.export.MonthCard.rows(
                        state, fmt, windowDays, stripPrayer,
                    )
                    val bitmap = app.miqat.ui.export.MonthCard.render(
                        context, state, fmt, windowDays, stripPrayer, rows,
                    )
                    app.miqat.ui.export.MonthShare.share(
                        context,
                        bitmap,
                        "دفتر ${PRAYER_NAMES[stripPrayer]} — " +
                            app.miqat.ui.export.MonthCard.hijriMonthLabel(year, month, state.display.hijriOffsetDays) +
                            " ${fmt.n(year)} · ${state.city.ar.ifBlank { state.city.en }}",
                    )
                },
            )
        }
    }
    if (yearOpen) {
        ModalBottomSheet(
            onDismissRequest = { yearOpen = false },
            sheetState = rememberModalBottomSheetState(),
            containerColor = MaterialTheme.colorScheme.surface,
        ) {
            YearDriftSheet(state, fmt, year, stripPrayer)
        }
    }
}

/**
 * THE BOARD'S GRAMMAR (2026-12-11 review):
 *  - a cell is INK: the spine's numeral 16sp Kufi semibold, the other axis
 *    10sp, and the sigil strip (fast cut + occasion shape) — no rim;
 *  - depth is used once in the whole grid, on TODAY's plate;
 *  - the turn is a MARK (a 12dp rule), never a tint or a placard: the span
 *    line in the header names the two months and the day the new one starts.
 */

/** Saturday-first, the same order as the grid columns (RTL starts at the right). */
private val FULL_WEEKDAYS = listOf("السبت", "الأحد", "الاثنين", "الثلاثاء", "الأربعاء", "الخميس", "الجمعة")

/**
 * THE GRID'S ONE GEOMETRY: seven columns, one 3dp gap — the column gap, the
 * row gap and the gap under the weekday header are the SAME value, defined
 * once, so the header can never drift off its columns again.
 */
private val GRID_GAP = 3.dp

/** The board's inner padding (the carved rim needs 6dp to sit around it). */
private val BOARD_PAD = 6.dp

/**
 * One segment of the shared tray: a raised chip when selected (primary ink,
 * semibold), bare ink when not. A RowScope extension because the weight that
 * divides the tray is the row's, not the chip's.
 */
@Composable
private fun androidx.compose.foundation.layout.RowScope.SegChip(
    label: String,
    selected: Boolean,
    a11y: String,
    onClick: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    Box(
        Modifier
            .weight(1f)
            .heightIn(min = 48.dp)
            .then(
                if (selected) Modifier.neuSurface(
                    Radius.chip, raised = true, depth = NeuDepth.SHALLOW,
                ) else Modifier,
            )
            .semantics { this.selected = selected }
            .neuClickable(label = a11y, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            label,
            style = MaterialTheme.typography.labelMedium.copy(
                fontFamily = Plex,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
            ),
            color = if (selected) scheme.primary else scheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            maxLines = 1,
        )
    }
}

/** One legend entry: the same mark the cell draws, then its name. */
@Composable
private fun LegendMark(label: String, mark: @Composable () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            Modifier.size(width = 18.dp, height = 12.dp),
            contentAlignment = Alignment.Center,
        ) { mark() }
        Spacer(Modifier.width(5.dp))
        Text(
            label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/**
 * The legend. Its own composable so [CalendarScreen] stays under the dex
 * verifier's method limits on old devices (API 27 rejected the monolith with
 * a VerifyError) and so the key has one owner.
 */
@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
private fun CalendarLegend(showEvents: Boolean) {
    // the LEGEND is the KEY: it renders the SAME sigil composables as the
        // cells and teaches the WHOLE family (4 fast cuts, 4 occasions, today,
        // the turn), not whichever subset a lens happened to select.
        if (!showEvents) {
            Text(
                "العلامات مخفية — تُظهر من الإعدادات ← المؤشرات والعرض",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = Space.md, vertical = Space.sm),
            )
        } else {
            androidx.compose.foundation.layout.FlowRow(
                Modifier.fillMaxWidth().padding(horizontal = Space.md, vertical = 2.dp),
                horizontalArrangement = Arrangement.spacedBy(Space.md),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text("الصيام", style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                LegendMark("نفل") { FastSigil(app.miqat.core.IslamicDays.FastDay.MON_THU, 1f) }
                LegendMark("سنّة") { FastSigil(app.miqat.core.IslamicDays.FastDay.WHITE, 1f) }
                LegendMark("عرفة") { FastSigil(app.miqat.core.IslamicDays.FastDay.ARAFAH, 1f) }
                LegendMark("رمضان") { FastSigil(app.miqat.core.IslamicDays.FastDay.RAMADAN, 1f) }
            }
            androidx.compose.foundation.layout.FlowRow(
                Modifier.fillMaxWidth().padding(horizontal = Space.md, vertical = 2.dp),
                horizontalArrangement = Arrangement.spacedBy(Space.md),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text("المناسبات", style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                LegendMark("عرفة") { OccasionSigil(app.miqat.core.DayOccasion.ARAFAH, 1f) }
                LegendMark("عيد") { OccasionSigil(app.miqat.core.DayOccasion.EID, 1f) }
                LegendMark("حج") { OccasionSigil(app.miqat.core.DayOccasion.HAJJ_RITE, 1f) }
                LegendMark("غد رمضان") { OccasionSigil(app.miqat.core.DayOccasion.EVE_RAMADAN, 1f) }
                LegendMark("اليوم") {
                    // the SAME object the grid draws: one raised plate and the
                    // ember tab on the reading edge — never a tinted socket
                    Box(
                        Modifier.width(20.dp).height(13.dp)
                            .neuSurface(Radius.control, raised = true, depth = NeuDepth.SHALLOW),
                    ) {
                        Box(
                            Modifier.align(Alignment.BottomCenter)
                                .padding(bottom = 2.dp)
                                .width(7.dp).height(2.dp)
                                .clip(RoundedCornerShape(1.dp))
                                .background(MaterialTheme.colorScheme.tertiary),
                        )
                    }
                }
                LegendMark("تحوّل") {
                    Box(
                        Modifier.width(12.dp).height(2.dp)
                            .clip(RoundedCornerShape(1.dp))
                            .background(MaterialTheme.colorScheme.primary),
                    )
                }
            }
        }

}

/**
 * The month board + grid, extracted from [CalendarScreen]: on API 27 the
 * dex verifier rejected the monolithic composable (VerifyError), and a
 * separate function is the general cure, not a device-specific tweak.
 */
@Composable
private fun MonthGrid(
    all: List<app.miqat.core.CalendarCell?>,
    axis: app.miqat.core.CalendarContext,
    showHijri: Boolean,
    showGregorian: Boolean,
    showEvents: Boolean,
    fmt: Fmt,
    onOpenDay: (Int, Int, Int) -> Unit,
    onStepMonth: (Int) -> Unit,
    lens: String,
) {
    var swipe by androidx.compose.runtime.remember { androidx.compose.runtime.mutableFloatStateOf(0f) }
    val swipeScope = androidx.compose.runtime.rememberCoroutineScope()
    // the gesture lambda must always call the LATEST step, not the first one
    val step by androidx.compose.runtime.rememberUpdatedState(onStepMonth)
        Column(
            Modifier
                .pointerInput(Unit) {
                    detectHorizontalDragGestures(
                        onHorizontalDrag = { change, amount ->
                            change.consume()
                            swipe += amount
                        },
                        onDragEnd = {
                            val w = size.width.toFloat()
                            if (kotlin.math.abs(swipe) > w * 0.3f) {
                                // RTL: dragging LEFT is the NEXT month
                                step(if (swipe < 0f) 1 else -1)
                            }
                            swipeScope.launch {
                                val from = swipe
                                androidx.compose.animation.core.animate(
                                    initialValue = from,
                                    targetValue = 0f,
                                    animationSpec = androidx.compose.animation.core.spring(
                                dampingRatio = androidx.compose.animation.core.Spring.DampingRatioNoBouncy,
                                stiffness = androidx.compose.animation.core.Spring.StiffnessMedium,
                            ),
                                ) { value, _ -> swipe = value }
                            }
                        },
                        onDragCancel = {
                            swipeScope.launch {
                                val from = swipe
                                androidx.compose.animation.core.animate(
                                    initialValue = from,
                                    targetValue = 0f,
                                    animationSpec = androidx.compose.animation.core.spring(
                                dampingRatio = androidx.compose.animation.core.Spring.DampingRatioNoBouncy,
                                stiffness = androidx.compose.animation.core.Spring.StiffnessMedium,
                            ),
                                ) { value, _ -> swipe = value }
                            }
                        },
                    )
                }
                .graphicsLayer {
                    // the grid follows the finger; the month turns at the end
                    translationX = swipe
                    alpha = 1f - (kotlin.math.abs(swipe) / (size.width * 0.45f)).coerceAtMost(0.45f)
                },
            verticalArrangement = Arrangement.spacedBy(GRID_GAP),
        ) {
        // ALWAYS SIX ROWS: 42 slots (lead blanks + up to 31 days), the surplus
        // silent. Five-row months used to shrink the board and the whole screen
        // jumped when you stepped to a six-row one.
        val slots = ArrayList<app.miqat.core.CalendarCell?>(42)
        slots.addAll(all.take(42))
        while (slots.size < 42) slots.add(null)
        slots.chunked(7).forEach { week ->
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(GRID_GAP),
            ) {
                week.forEach { cell ->
                    Box(Modifier.weight(1f)) {
                        if (cell == null) {
                            // a placeholder is SILENT: no mark, no rim, and the
                            // same height as a day, so no row is shallower
                            Box(Modifier.fillMaxWidth().heightIn(min = CellMinHeight))
                        } else {
                            DayCell(
                                cell = cell,
                                primaryHijri = axis == app.miqat.core.CalendarContext.HIJRI,
                                showPrimary = if (axis == app.miqat.core.CalendarContext.HIJRI)
                                    showHijri else showGregorian,
                                showSecondary = if (axis == app.miqat.core.CalendarContext.HIJRI)
                                    showGregorian else showHijri,
                                showEvents = showEvents,
                                lens = lens,
                                fmt = fmt,
                                onClick = {
                                    onOpenDay(cell.gregorianYear, cell.gregorianMonth, cell.gregorianDay)
                                },
                            )
                        }
                    }
                }
            }
        }
        }
}
