package app.miqat.core

import android.content.Context

/**
 * The body of the adhan and iqama notifications — the lines a worshipper
 * reads in the moment the call arrives:
 *
 *  adhan:  the iqama clock and how long until it, the next prayer, ONE benefit
 *  iqama:  that the prayer is established, the next prayer, ONE benefit
 *
 * The title stays in [NotificationPoster] / [AdhanNotification]; this only
 * supplies the text so the service-owned notification and the silent one
 * never disagree.
 */
object PrayerNotice {

    private val PRAYER_KEYS = listOf("fajr", "dhuhr", "asr", "maghrib", "isha")
    private val PRAYER_NAMES = listOf("الفجر", "الظهر", "العصر", "المغرب", "العشاء")

    /** Returns the body, or null when the state or the slot is not usable. */
    fun build(context: Context, slot: Int, label: String, iqama: Boolean): String? {
        if (slot !in 0..5) return null
        val state = try {
            AppStateHolder.state(context.applicationContext)
        } catch (_: Exception) {
            return null
        }
        val now = System.currentTimeMillis()
        val (y, m, d) = state.cityDate(now)
        val times = state.times(y, m, d)
        val (ty, tm, td) = state.cityTomorrow(now)
        val tomorrow = state.times(ty, tm, td)
        val display = state.display

        // the same five prayers in the same order on both days
        val todayMinutes = listOf(times.fajr, times.dhuhr, times.asr, times.maghrib, times.isha)
            .map { Prayers.minutesOf(it) }
        val pos = PRAYER_KEYS.indexOf(Prayers.KEYS[slot])
        val prayerMinute = todayMinutes.getOrElse(pos) { 0 }
        val delay = state.iqamaMinutesFor(Prayers.KEYS[slot])

        val lines = ArrayList<String>(4)
        val benefit: Benefit
        if (iqama) {
            benefit = NotificationBenefits.forIqama()
            val at = NumFmt.hhmm((prayerMinute + delay) % 1440, display.arabicIndicDigits, display.use12h)
            lines += "أقيمت الصلاة — ${PRAYER_NAMES.getOrElse(pos) { label }} $at"
        } else {
            benefit = NotificationBenefits.forAdhan(slot)
            if (delay > 0) {
                val at = NumFmt.hhmm((prayerMinute + delay) % 1440, display.arabicIndicDigits, display.use12h)
                lines += "الإقامة $at — بعد ${NumFmt.duration(delay, display.arabicIndicDigits)}"
            }
        }

        // the prayer after this one — tomorrow's Fajr after Isha
        val nextName: String
        val nextMinute: Int
        if (pos in 0..3) {
            nextName = PRAYER_NAMES[pos + 1]
            nextMinute = todayMinutes[pos + 1]
        } else {
            nextName = PRAYER_NAMES[0]
            nextMinute = Prayers.minutesOf(tomorrow.fajr)
        }
        lines += "التالي: $nextName ${NumFmt.hhmm(nextMinute, display.arabicIndicDigits, display.use12h)}"
        lines += benefit.line
        return lines.joinToString("\n")
    }
}
