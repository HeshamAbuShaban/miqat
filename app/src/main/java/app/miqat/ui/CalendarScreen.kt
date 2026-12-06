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
@OptIn(ExperimentalMaterial3Api::class)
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
    var swipe by remember { androidx.compose.runtime.mutableFloatStateOf(0f) }
    val swipeScope = androidx.compose.runtime.rememberCoroutineScope()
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
    fun stepYear(delta: Int) {
        if (axis == app.miqat.core.CalendarContext.HIJRI) {
            val a = app.miqat.core.CalendarWindows.anchorForHijriMonth(
                window.spineYear + delta, window.spineMonth, d.hijriOffsetDays,
            )
            year = a.first
            month = a.second
        } else {
            year += delta
        }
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
    val transitions = remember(state.city.zone, state.effectiveZoneId, year) {
        DstInfo.transitionsInYear(
            context,
            zone = state.city.zone,
            zoneId = state.effectiveZoneId,
            year = year,
        )
    }

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = Space.md),
    ) {
        Text(
            "التقويم",
            style = MaterialTheme.typography.headlineMedium.copy(
                fontFamily = Kufi, fontSize = 22.sp, fontWeight = FontWeight.Bold,
            ),
            color = MaterialTheme.colorScheme.onBackground,
        )
        Spacer(Modifier.height(Space.sm))

        // THE SPINE — the calendar is organized around ONE axis (a true
        // segmented control: the two segments share one visual container).
        Row(
            Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // ONE control, not two chips: a bordered container holds both
            // axes, and only the selected one is filled. (The comment used to
            // claim this while the code drew two separate pills 4dp apart.)
            Row(
                Modifier
                    .weight(1f)
                    .neuSurface(Radius.chip, raised = false, depth = NeuDepth.SHALLOW)
                    .padding(3.dp),
            ) {
                listOf(
                    app.miqat.core.CalendarContext.HIJRI,
                    app.miqat.core.CalendarContext.GREGORIAN,
                ).forEach { c ->
                    val selected = c == axis
                    Box(
                        Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .then(
                                if (selected) Modifier.neuSurface(
                                    Radius.chip, raised = true, depth = NeuDepth.SHALLOW,
                                ) else Modifier,
                            )
                            .neuClickable(label = "التقويم ${c.labelAr}") {
                                axis = c
                                state.updateDisplay(d.copy(calendarContext = c.name))
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            c.labelAr,
                            style = MaterialTheme.typography.labelMedium.copy(fontFamily = Plex),
                            color = if (selected) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                        )
                    }
                }
            }
            // «اليوم» — always visible; the way back is one tap
            val todayHijri = app.miqat.core.Hijri.at(
                cityToday.first, cityToday.second, cityToday.third, d.hijriOffsetDays,
            )
            val onToday = when (axis) {
                app.miqat.core.CalendarContext.HIJRI ->
                    window.spineYear == todayHijri.hYear && window.spineMonth == todayHijri.hMonth
                else -> window.spineYear == cityToday.first && window.spineMonth == cityToday.second
            }
            Spacer(Modifier.width(Space.sm))
            Text(
                "اليوم",
                style = MaterialTheme.typography.labelMedium,
                color = if (onToday) MaterialTheme.colorScheme.onSurfaceVariant
                else MaterialTheme.colorScheme.primary,
                modifier = Modifier
                    .clip(RoundedCornerShape(Radius.chip))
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
                    }
                    // 16 + 16dp of type + 16 = a 48dp target, text centred
                    .padding(horizontal = Space.md, vertical = 16.dp),
            )
        }
        Spacer(Modifier.height(Space.sm))
        // THE LENS — a carved segmented control, same idiom as the axis:
        // acts are a way of looking at the same ledger, and the chosen lens
        // decides which key the legend below teaches.
        Row(
            Modifier.fillMaxWidth(),
            verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
        ) {
            Text(
                "العدسة",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.width(Space.sm))
            Row(
                Modifier
                    .weight(1f)
                    .neuSurface(Radius.chip, raised = false, depth = NeuDepth.SHALLOW)
                    .padding(3.dp),
            ) {
                lenses.forEach { l ->
                    val active = l == lens
                    Box(
                        Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .then(
                                if (active) Modifier.neuSurface(
                                    Radius.chip, raised = true, depth = NeuDepth.SHALLOW,
                                ) else Modifier,
                            )
                            .neuClickable(label = "العدسة $l") { lens = l },
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            l,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (active) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
        Spacer(Modifier.height(Space.sm))
        // the header — the SPINE names itself; the other axis is a SPAN, so a
        // month that turns halfway through is never hidden by a half-title
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // in RTL the RIGHT button is «previous» — the arrows were swapped
            Box(
                Modifier.size(48.dp)
                    .neuSurface(24.dp, raised = false, depth = NeuDepth.SHALLOW)
                    .neuClickable(label = "الشهر السابق") { stepMonth(-1) },
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    Icons.AutoMirrored.Filled.KeyboardArrowLeft, null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    app.miqat.core.NumFmt.digits(window.titleAr, fmt.ar),
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onBackground,
                )
                Text(
                    app.miqat.core.NumFmt.digits(window.subtitleAr, fmt.ar),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                // the calendar is tabular (Umm al-Qura), not a sighting
                Text(
                    app.miqat.core.IslamicDays.HIJRI_APPROX,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Box(
                Modifier.size(48.dp)
                    .neuSurface(24.dp, raised = false, depth = NeuDepth.SHALLOW)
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
        // THE MONTH BOARD: the grid is carved into the page as one object,
        // so the calendar is not a flat sheet of numbers with a screen behind.
        Column(
            Modifier
                .fillMaxWidth()
                .neuSurface(Radius.panel, raised = false, depth = NeuDepth.SHALLOW)
                .clip(RoundedCornerShape(Radius.panel))
                .padding(Space.sm),
        ) {
        Row(Modifier.fillMaxWidth()) {
            ARABIC_WEEKDAYS.forEach { day ->
                Text(
                    day,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.weight(1f),
                )
            }
        }
        Spacer(Modifier.height(Space.xs))

        // the month grid — the spine's days, with the turn marked
        val all = List<app.miqat.core.CalendarCell?>(window.leadBlanks) { null } + window.days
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
                                stepMonth(if (swipe < 0f) 1 else -1)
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
        ) {
        val weeks = all.chunked(7)
        weeks.forEachIndexed { wi, week ->
            Row(Modifier.fillMaxWidth()) {
                week.forEach { cell ->
                    Box(Modifier.weight(1f)) {
                        if (cell == null) {
                            Box(Modifier.size(58.dp))
                        } else {
                            DayCell(
                                cell = cell,
                                primaryHijri = axis == app.miqat.core.CalendarContext.HIJRI,
                                emphasiseActs = false,
                                showPrimary = if (axis == app.miqat.core.CalendarContext.HIJRI)
                                    d.calendarShowHijri else d.calendarShowGregorian,
                                showSecondary = if (axis == app.miqat.core.CalendarContext.HIJRI)
                                    d.calendarShowGregorian else d.calendarShowHijri,
                                showEvents = d.calendarShowEvents,
                                lens = lens,
                                fmt = fmt,
                                onClick = {
                                    onOpenDay(cell.gregorianYear, cell.gregorianMonth, cell.gregorianDay)
                                },
                            )
                        }
                    }
                }
                repeat(7 - week.size) { Box(Modifier.weight(1f)) }
            }
            // a week is a ledger line, not a card: one engraved separator
            if (wi != weeks.lastIndex) {
                androidx.compose.material3.HorizontalDivider(
                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f),
                )
            }
        }
        }
        } // month board

        // the LEGEND is the KEY for the chosen lens: it teaches exactly the
        // marks that lens puts on the grid (the old legend taught a colour
        // code the grid never had).
        if (d.calendarShowEvents) Row(
            Modifier.fillMaxWidth().padding(horizontal = Space.md, vertical = Space.sm),
            horizontalArrangement = Arrangement.spacedBy(Space.md),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            when (lens) {
                "صيام" -> {
                    LegendMark("نفل") {
                        Box(
                            Modifier.width(10.dp).height(5.dp)
                                .border(1.dp, MaterialTheme.colorScheme.secondary, RoundedCornerShape(0.dp)),
                        )
                    }
                    LegendMark("سنّة") {
                        Box(
                            Modifier.width(14.dp).height(6.dp)
                                .clip(RoundedCornerShape(1.dp))
                                .background(MaterialTheme.colorScheme.secondary.copy(alpha = 0.10f))
                                .border(1.dp, MaterialTheme.colorScheme.secondary, RoundedCornerShape(1.dp)),
                        )
                    }
                    LegendMark("عرفة") {
                        Box(
                            Modifier.width(16.dp).height(6.dp)
                                .border(2.dp, MaterialTheme.colorScheme.secondary, RoundedCornerShape(1.dp)),
                        )
                    }
                    LegendMark("رمضان") {
                        Box(
                            Modifier.width(20.dp).height(6.dp)
                                .clip(RoundedCornerShape(2.dp))
                                .background(MaterialTheme.colorScheme.secondary),
                        )
                    }
                }

                "مناسبات" -> {
                    LegendMark("عرفة") {
                        Box(
                            Modifier.size(8.dp)
                                .graphicsLayer { rotationZ = 45f }
                                .background(MaterialTheme.colorScheme.onTertiaryContainer),
                        )
                    }
                    LegendMark("عيد") {
                        Box(
                            Modifier.width(6.dp).height(10.dp)
                                .clip(RoundedCornerShape(3.dp, 3.dp, 0.dp, 0.dp))
                                .background(MaterialTheme.colorScheme.onTertiaryContainer),
                        )
                    }
                    LegendMark("حج") {
                        Box(
                            Modifier.width(6.dp).height(10.dp)
                                .clip(RoundedCornerShape(3.dp, 3.dp, 0.dp, 0.dp))
                                .border(
                                    1.dp, MaterialTheme.colorScheme.onTertiaryContainer,
                                    RoundedCornerShape(3.dp, 3.dp, 0.dp, 0.dp),
                                ),
                        )
                    }
                }

                else -> {
                    LegendMark("صيام") {
                        Box(
                            Modifier.width(12.dp).height(6.dp)
                                .border(1.dp, MaterialTheme.colorScheme.secondary, RoundedCornerShape(0.dp)),
                        )
                    }
                    LegendMark("مناسبة") {
                        Box(
                            Modifier.size(8.dp)
                                .graphicsLayer { rotationZ = 45f }
                                .background(MaterialTheme.colorScheme.onTertiaryContainer),
                        )
                    }
                    LegendMark("اليوم") {
                        Box(
                            Modifier.size(14.dp).neuSurface(4.dp, raised = false, depth = NeuDepth.SHALLOW),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                "١",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                    }
                }
            }
        }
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
            val line = app.miqat.core.Proximity.timerLine(
                app.miqat.core.TimerKind.PRAYER_REMAINING,
                nearest.signedMin * 60L, nearest.slot.labelAr,
            )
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
                    else fmt.duration(nearest.signedMin),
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
        Row(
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
 * The month cell: ONE Hijri number, the Gregorian small, and the three-slot
 * sigil strip — fast (a bar), event (a lozenge), rite (a pin). The slots are
 * always reserved, so the grid never jumps.
 */
/**
 * The cell: TWO numbers (the spine's is the big one), the sigil strip, and —
 * where the other axis turns — a gold hairline and the placard naming the new
 * month. The turn is a MARK, never a tint: a tint would turn the calendar
 * into a two-tone board (the design council, 2026-11-11).
 */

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
