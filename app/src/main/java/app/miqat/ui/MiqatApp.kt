package app.miqat.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.List
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import java.util.Calendar
import java.util.TimeZone
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.miqat.core.DstInfo
import app.miqat.R
import app.miqat.core.LightPhaseRules
import app.miqat.core.DstTransition
import app.miqat.core.LocalPrayerTimes
import app.miqat.core.Moments
import app.miqat.core.Urgency
import app.miqat.core.UrgencyRules
import app.miqat.core.Hijri
import app.miqat.core.IslamicDays
import app.miqat.core.Qibla
import app.miqat.core.WorshipWindows
import kotlinx.coroutines.delay
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import app.miqat.core.Moment
import app.miqat.core.MomentCategory

/** The four top-level destinations — one per CORE, no dumping ground. */
enum class TopLevel(val label: String, val glyph: Glyph) {
    Home("الرئيسية", Glyph.HORIZON),
    Times("المواقيت", Glyph.TICKS),
    Fasting("الصيام", Glyph.DATES),
    Calendar("التقويم", Glyph.CELL),
    Acts("الطاعات", Glyph.SAJDA),
}

/** Sub-routes pushed on top of a top-level destination (their own screens). */
sealed interface Route {
    data class PrayerDetailArgs(val index: Int) : Route
    data object LocationSettings : Route
    data object CalculationSettings : Route
    data object NotificationsSettings : Route
    data object AwarenessSettings : Route
    data object AdhanSettings : Route
    data object VerifySettings : Route
    data object IndicatorsSettings : Route
    data object PrayerQuietSettings : Route
    data object Welcome : Route
    data object Qibla : Route
    data object Distance : Route
    data object Acts : Route
    data object Settings : Route
    /** The tools are a CONTEXTUAL layer, not a dumping-ground tab. */
    data object More : Route
    data class ActDetail(val id: String) : Route
    data object CalendarSettings : Route
    data object AppearanceSettings : Route
    data object AboutSettings : Route
    data class DayDetail(val year: Int, val month: Int, val day: Int) : Route
    data object Gaps : Route
    data object Interval : Route
    data object Sunnah : Route
}

/** The worship windows that deserve their own screen (R5 «زوائد غابت»). */

@Composable
fun MiqatApp(state: AppState, fmt: Fmt) {
    // ONE clock for the whole app (gate 0.2): the hero, the strip, the times
    // list and the tools all read this same instant — two clocks is how the
    // location bug happened.
    val now = rememberNowState()
    // The light source is derived ONCE a minute at the root, then provided to
    // every raised/recessed surface. Reading the raw 1 Hz state here would
    // recompose the whole tree every second; the minute bucket does not.
    val minuteBucket by remember { derivedStateOf { now.value / 60_000L } }
    val lightPhase = remember(minuteBucket) {
        val t = minuteBucket * 60_000L
        val (y, m, d) = state.cityDate(t)
        val times = state.times(y, m, d)
        LightPhaseRules.of(
            (state.cityHourOfDay(t) * 60).toInt(),
            minutesOf(times.fajr), minutesOf(times.sunrise), minutesOf(times.asr),
            minutesOf(times.maghrib), minutesOf(times.isha),
        )
    }
    var top by remember { mutableStateOf(TopLevel.Home) }
    var sub by remember { mutableStateOf<Route?>(null) }
    var pickerOpen by remember { mutableStateOf(false) }

    // Android back navigates the app's own stack: a sub-screen returns to its
    // parent, a non-home tab returns home, and only the home tab exits.
    BackHandler(enabled = sub != null || top != TopLevel.Home) {
        if (sub != null) sub = null else top = TopLevel.Home
    }

    // The sub-screen replaces the body but keeps the bottom bar visible so the
    // user never loses the map.
    CompositionLocalProvider(LocalLightPhase provides lightPhase) {
    Scaffold(
        bottomBar = {
            // ONE raised slab. The active destination is CARVED into it; the
            // inactive ones are unmarked. No elevation, no hairline, no pill.
            Box(
                Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    // the rim needs room or it is clipped at the bar's edge
                    .padding(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 24.dp),
            ) {
                Row(
                    Modifier
                        .fillMaxWidth()
                        .heightIn(min = 66.dp)
                        .neuSurface(Radius.nav, raised = true, depth = NeuDepth.SHALLOW)
                        .padding(horizontal = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    TopLevel.entries.forEach { dest ->
                        val selected = top == dest // the parent stays marked on sub-screens
                        Column(
                            Modifier
                                .weight(1f)
                                // a minimum, not fillMaxHeight: inside a
                                // heightIn slab, fillMaxHeight ate the screen
                                .heightIn(min = 56.dp)
                                .neuClickable(label = dest.label) {
                                    top = dest
                                    sub = null
                                },
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center,
                        ) {
                            // The fasting mark is the founder's own dates-fruit SVG
                            // (vector drawable, tinted); the rest stay the stroke family.
                            if (dest == TopLevel.Fasting) {
                                Icon(
                                    painter = androidx.compose.ui.res.painterResource(R.drawable.ic_dates),
                                    contentDescription = null,
                                    tint = if (selected) MaterialTheme.colorScheme.primary
                                    else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(20.dp),
                                )
                            } else {
                                BrandGlyph(kind = dest.glyph, active = selected, size = 20.dp)
                            }
                            Text(
                                dest.label,
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                                maxLines = 1,
                                // scheme.primary is paper brass in light:
                                // Neo.brass on paper is 1.3:1, unreadable
                                color = if (selected) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        },
        containerColor = MaterialTheme.colorScheme.background,
    ) { padding ->
        Box(
            Modifier
                .fillMaxSize()
                .padding(padding)
                .background(MaterialTheme.colorScheme.background),
        ) {
            when (val route = sub) {
                null -> when (top) {
                    TopLevel.Home -> HomeScreen(
                        state, fmt, now,
                        onOpenTimes = { top = TopLevel.Times },
                        onOpenQibla = { sub = Route.Qibla },
                        onOpenPrayer = { sub = Route.PrayerDetailArgs(it) },
                        onOpenMore = { sub = Route.More },
                        onOpenFasting = { top = TopLevel.Fasting },
                        onOpenDistance = { sub = Route.Distance },
                        onOpenSunnah = { sub = Route.Sunnah },
                    )
                    TopLevel.Times -> TimesScreen(
                        state, fmt, now,
                        onOpenPrayer = { sub = Route.PrayerDetailArgs(it) },
                        onOpenActs = { sub = Route.Acts },
                    )
                    TopLevel.Fasting -> FastingScreen(state, fmt, now)
                    TopLevel.Calendar -> CalendarScreen(
                        state, fmt, now,
                        onOpenDay = { y, m, d -> sub = Route.DayDetail(y, m, d) },
                        onOpenPrayer = { sub = Route.PrayerDetailArgs(it) },
                    )
                    TopLevel.Acts -> ActsScreen(
                        state, fmt, now,
                        onOpenAct = { sub = Route.ActDetail(it) },
                            onOpenDistance = { sub = Route.Distance },
                    )
                }
                is Route.PrayerDetailArgs -> PrayerDetailScreen(state, fmt, route.index) { sub = null }
                is Route.DayDetail -> DayDetailScreen(
                    state, fmt, route.year, route.month, route.day,
                    onBack = { sub = null },
                    onOpenPrayer = { i -> sub = Route.PrayerDetailArgs(i) },
                )
                Route.Gaps -> GapsScreen(state, fmt) { sub = null }
                Route.Interval -> IntervalScreen(state, fmt) { sub = null }
                Route.Sunnah -> SunnahScreen(state, fmt) { sub = null }
                Route.LocationSettings -> MiqatScaffold("الإعدادات", onBack = { sub = Route.Settings }) {
                    LocationSection(state, fmt) { pickerOpen = true }
                }
                Route.CalculationSettings -> MiqatScaffold("الإعدادات", onBack = { sub = Route.Settings }) {
                    CalculationSection(state, fmt)
                }
                Route.NotificationsSettings -> MiqatScaffold("الإعدادات", onBack = { sub = Route.Settings }) {
                    NotificationsSection(state, fmt)
                }
                Route.VerifySettings -> VerifyScreen(state, fmt) { sub = Route.Settings }
                Route.IndicatorsSettings -> MiqatScaffold("الإعدادات", onBack = { sub = Route.Settings }) {
                    IndicatorsSection(state, fmt)
                }
                Route.Qibla -> QiblaScreen(state, fmt) { sub = null }
                Route.Acts -> ActsScreen(state, fmt, now, onOpenAct = { sub = Route.ActDetail(it) })
                Route.Settings -> SettingsScreen(state, fmt, onOpen = { r ->
                    sub = when (r) {
                        SettingsRoute.Location -> Route.LocationSettings
                        SettingsRoute.Calculation -> Route.CalculationSettings
                        SettingsRoute.Notifications -> Route.NotificationsSettings
                        SettingsRoute.Awareness -> Route.AwarenessSettings
                        SettingsRoute.Adhan -> Route.AdhanSettings
                        SettingsRoute.Verify -> Route.VerifySettings
                        SettingsRoute.Indicators -> Route.IndicatorsSettings
                        SettingsRoute.Calendar -> Route.CalendarSettings
                        SettingsRoute.Appearance -> Route.AppearanceSettings
                        SettingsRoute.About -> Route.AboutSettings
                        SettingsRoute.PrayerQuiet -> Route.PrayerQuietSettings
                        SettingsRoute.Welcome -> Route.Welcome
                    }
                })
                    Route.More -> MoreScreen(state, fmt, now, onOpen = { target ->
                        sub = when (target) {
                            MoreTarget.QIBLA -> Route.Qibla
                            MoreTarget.ACTS -> Route.Acts
                            MoreTarget.SUNNAH -> Route.Sunnah
                            MoreTarget.DISTANCE -> Route.Distance
                            MoreTarget.GAPS -> Route.Gaps
                            MoreTarget.INTERVAL -> Route.Interval
                            MoreTarget.SETTINGS -> Route.Settings
                        }
                    })
                is Route.ActDetail -> ActDetailScreen(state, fmt, now, route.id) { sub = null }
                Route.Distance -> DistanceScreen(state, fmt) { sub = null }
                Route.AdhanSettings -> MiqatScaffold("الإعدادات", onBack = { sub = Route.Settings }) {
                    AdhanSection(state, fmt)
                }
                Route.AwarenessSettings -> MiqatScaffold("الإعدادات", onBack = { sub = Route.Settings }) {
                    AwarenessSection(state, fmt)
                }
                Route.CalendarSettings -> MiqatScaffold("الإعدادات", onBack = { sub = Route.Settings }) {
                    CalendarSection(state, fmt)
                }
                Route.AppearanceSettings -> MiqatScaffold("الإعدادات", onBack = { sub = Route.Settings }) {
                    AppearanceSection(state, fmt)
                }
                Route.AboutSettings -> MiqatScaffold("عن الميقات", onBack = { sub = Route.Settings }) {
                    AboutSection()
                }
                Route.PrayerQuietSettings -> MiqatScaffold("سكينة الصلاة", onBack = { sub = Route.Settings }) {
                    PrayerQuietSection(state, fmt)
                }
                Route.Welcome -> WelcomeScreen(
                    onStart = { sub = Route.Settings },
                    showBack = true,
                    onBack = { sub = Route.Settings },
                )
            }
        }
    }
    }

    // First run: one short introduction, shown once, reachable again from
    // the settings. It sits over the app so the bottom bar never peeks out.
    if (!state.welcomeSeen) {
        WelcomeScreen(onStart = { state.markWelcomeSeen() })
    }

    if (pickerOpen) {
        CityPickerSheet(
            fromCity = state.city,
            arabicIndic = state.display.arabicIndicDigits,
            onSelect = { state.selectCity(it); pickerOpen = false },
            onDismiss = { pickerOpen = false },
        )
    }
}

/** 1 Hz aligned ticker; leaves read [State.value] so recomposition stays scoped. */
@Composable
fun rememberNowState(): State<Long> {
    val now = remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            val n = System.currentTimeMillis()
            now.longValue = n
            delay(1000 - n % 1000)
        }
    }
    return now
}

/** The index of the next prayer among the six (for the rail's gold tick). */
private fun nextPrayerIndex(timers: app.miqat.core.Timers): Int {
    val name = timers.nextPrayer ?: return 0
    val i = PRAYER_NAMES.indexOf(name)
    return if (i in 0 until PRAYER_NAMES.size) i else 0
}

/**
 * THE HERO — the app's one rich moment.
 *
 * The sky bleeds to the card's edge (it IS the card, not a rectangle inside
 * it); the prayer's name is the big element (the number is the answer, the
 * name is the question); the seconds are smaller than the minutes (the clock
 * reads as one object); and the foot carries the day's shape — «بعد ذلك».
 */
internal val PRAYER_KEY: List<String> get() = app.miqat.core.Prayers.KEYS

/** A worship-window candidate for the "nearest window" line on home. */
internal data class WindowOption(val label: String, val start: Double, val end: Double)

/** The six times as a list (the order the app uses everywhere). */
internal val LocalPrayerTimes.list: List<Double>
    get() = listOf(fajr, sunrise, dhuhr, asr, maghrib, isha)
