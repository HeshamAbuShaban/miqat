package app.miqat.core

import android.content.Context
import android.content.SharedPreferences

/**
 * «سكينة الصلاة» — silences the phone's ringer during prayer time so a phone
 * in the mosque (or beside a worshipper) does not disturb the prayer.
 *
 * The mechanism is Android's own Do Not Disturb, with the user's explicit
 * permission (`ACCESS_NOTIFICATION_POLICY`). The app never touches the audio
 * stream or the phone's radios: it asks the system for a quiet window when the
 * prayer enters, and gives the user's previous mode back when the window ends.
 *
 * Everything here starts OFF: the feature does nothing until the user turns it
 * on and grants the system access.
 */
data class PrayerQuietPrefs(
    /** The master switch. Off until the user asks for it. */
    val enabled: Boolean = false,
    /** "alarms" = silent except alarms; "priority" = priority contacts only. */
    val mode: String = PrayerQuietRules.MODE_ALARMS,
    /** How long the silence lasts after the adhan, in minutes. */
    val durationMinutes: Int = 25,
    /** One flag per prayer: fajr, dhuhr, asr, maghrib, isha. */
    val perPrayer: List<Boolean> = List(5) { true },
    /** Stay silent from Isha until Fajr — for a night of sleep. */
    val nightQuiet: Boolean = false,
    /** One silent notification explains why the phone is quiet. */
    val notify: Boolean = true,
) {
    fun prayerOn(index: Int): Boolean = perPrayer.getOrElse(index) { true }
}

/**
 * The window rules — pure arithmetic on the hours the engine already computed,
 * so the behaviour can be unit-tested without Android.
 *
 * A prayer window starts at its adhan and ends after [durationMinutes] minutes,
 * clamped at the next of the six times (so Fajr never runs into sunrise).
 * The night window starts at Isha and ends at tomorrow's Fajr; it replaces the
 * Isha window because it covers it. Overlapping or touching windows merge.
 */
object PrayerQuietRules {

    const val MODE_ALARMS = "alarms"
    const val MODE_PRIORITY = "priority"

    /** The duration choices the settings row cycles through. */
    val DURATIONS: List<Int> = listOf(10, 15, 20, 25, 30, 45, 60)

    /** The five prayers' index in [Prayers.NAMES] and their keys. */
    val PRAYER_INDEX: List<Int> = listOf(0, 2, 3, 4, 5)
    val PRAYER_KEYS: List<String> = listOf("fajr", "dhuhr", "asr", "maghrib", "isha")
    val PRAYER_LABELS: List<String> = listOf("الفجر", "الظهر", "العصر", "المغرب", "العشاء")

    data class QuietWindow(
        val label: String,
        val startHour: Double,
        val endHour: Double,
        val night: Boolean = false,
    )

    /**
     * The silence windows of one city-day, in fractional local hours (may
     * exceed 24 for the night window). [tomorrowFajrHour] is the next day's
     * Fajr, in hours from that day's midnight (the night window's end).
     */
    fun windows(
        times: LocalPrayerTimes,
        tomorrowFajrHour: Double,
        prefs: PrayerQuietPrefs,
    ): List<QuietWindow> {
        val six = listOf(times.fajr, times.sunrise, times.dhuhr, times.asr, times.maghrib, times.isha)
        val raw = mutableListOf<QuietWindow>()
        PRAYER_INDEX.forEachIndexed { k, idx ->
            if (!prefs.prayerOn(k)) return@forEachIndexed
            val start = six[idx]
            if (start.isNaN()) return@forEachIndexed
            val next = if (idx + 1 < six.size && !six[idx + 1].isNaN()) six[idx + 1] else 24.0
            val end = minOf(start + prefs.durationMinutes.coerceIn(1, 180) / 60.0, next)
            if (end > start) raw += QuietWindow(PRAYER_LABELS[k], start, end)
        }
        // The night of sleep: Isha's adhan until tomorrow's Fajr.
        if (prefs.nightQuiet && !times.isha.isNaN() && !tomorrowFajrHour.isNaN()) {
            val nightEnd = 24.0 + tomorrowFajrHour
            if (nightEnd > times.isha) {
                raw.removeAll { it.startHour >= times.isha && !it.night }
                raw += QuietWindow("سكون الليل", times.isha, nightEnd, night = true)
            }
        }
        // Sorted, with touching or overlapping windows folded into one.
        val merged = mutableListOf<QuietWindow>()
        for (w in raw.sortedBy { it.startHour }) {
            val last = merged.lastOrNull()
            if (last != null && w.startHour <= last.endHour + 1e-6) {
                if (w.endHour > last.endHour) merged[merged.size - 1] = last.copy(endHour = w.endHour)
            } else {
                merged += w
            }
        }
        return merged
    }
}

/** Persisted settings — a plain SharedPreferences file, like the rest of the app. */
object PrayerQuietStore {

    private const val FILE = "prayer_quiet"
    private const val K_ENABLED = "enabled"
    private const val K_MODE = "mode"
    private const val K_DURATION = "duration_minutes"
    private const val K_PER_PRAYER = "per_prayer"
    private const val K_NIGHT = "night_quiet"
    private const val K_NOTIFY = "notify"

    private fun prefs(context: Context): SharedPreferences =
        context.getSharedPreferences(FILE, Context.MODE_PRIVATE)

    fun load(context: Context): PrayerQuietPrefs {
        val p = prefs(context)
        val defaults = PrayerQuietPrefs()
        val flags = (p.getString(K_PER_PRAYER, null) ?: defaults.perPrayer.joinToString(",") { if (it) "1" else "0" })
            .split(',').map { it == "1" }
        return PrayerQuietPrefs(
            enabled = p.getBoolean(K_ENABLED, defaults.enabled),
            mode = p.getString(K_MODE, defaults.mode) ?: defaults.mode,
            durationMinutes = p.getInt(K_DURATION, defaults.durationMinutes),
            perPrayer = if (flags.size == 5) flags else defaults.perPrayer,
            nightQuiet = p.getBoolean(K_NIGHT, defaults.nightQuiet),
            notify = p.getBoolean(K_NOTIFY, defaults.notify),
        )
    }

    fun save(context: Context, n: PrayerQuietPrefs) {
        prefs(context).edit()
            .putBoolean(K_ENABLED, n.enabled)
            .putString(K_MODE, n.mode)
            .putInt(K_DURATION, n.durationMinutes)
            .putString(K_PER_PRAYER, n.perPrayer.joinToString(",") { if (it) "1" else "0" })
            .putBoolean(K_NIGHT, n.nightQuiet)
            .putBoolean(K_NOTIFY, n.notify)
            .apply()
    }
}
