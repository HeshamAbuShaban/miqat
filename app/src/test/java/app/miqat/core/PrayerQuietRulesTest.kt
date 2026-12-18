package app.miqat.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PrayerQuietRulesTest {

    private val times = LocalPrayerTimes(
        fajr = 5.0, sunrise = 6.2, dhuhr = 12.0, asr = 15.3, maghrib = 18.0, isha = 19.5,
    )

    @Test
    fun defaultGivesOneWindowPerPrayer() {
        val w = PrayerQuietRules.windows(times, 5.1, PrayerQuietPrefs())
        assertEquals(listOf("الفجر", "الظهر", "العصر", "المغرب", "العشاء"), w.map { it.label })
        assertEquals(5.0, w[0].startHour, 0.0)
        assertEquals(5.0 + 25.0 / 60.0, w[0].endHour, 1e-9)
    }

    @Test
    fun fajrWindowStopsAtSunrise() {
        val long = PrayerQuietPrefs(durationMinutes = 120)
        val w = PrayerQuietRules.windows(times, 5.1, long)
        assertEquals("sunrise caps the fajr window", 6.2, w[0].endHour, 1e-9)
    }

    @Test
    fun ishaWindowStopsAtMidnight() {
        val late = LocalPrayerTimes(4.9, 6.0, 12.0, 15.0, 17.9, 23.8)
        val w = PrayerQuietRules.windows(late, 4.9, PrayerQuietPrefs(durationMinutes = 60))
        assertEquals(24.0, w.last().endHour, 1e-9)
    }

    @Test
    fun disabledPrayerHasNoWindow() {
        val p = PrayerQuietPrefs(perPrayer = listOf(true, false, false, false, false))
        val w = PrayerQuietRules.windows(times, 5.1, p)
        assertEquals(listOf("الفجر"), w.map { it.label })
    }

    @Test
    fun touchingWindowsMerge() {
        val close = LocalPrayerTimes(4.9, 6.0, 12.0, 12.5, 17.9, 19.4)
        val w = PrayerQuietRules.windows(close, 4.9, PrayerQuietPrefs(durationMinutes = 30))
        // dhuhr 12:00-12:30 touches asr 12:30-13:00
        assertEquals(1, w.count { it.startHour >= 12.0 && it.startHour < 14.0 })
        val merged = w.first { it.startHour == 12.0 }
        assertEquals(13.0, merged.endHour, 1e-9)
    }

    @Test
    fun nightCoversIshaUntilTomorrowFajr() {
        val p = PrayerQuietPrefs(nightQuiet = true)
        val w = PrayerQuietRules.windows(times, 5.1, p)
        val night = w.last()
        assertEquals("سكون الليل", night.label)
        assertTrue(night.night)
        assertEquals(19.5, night.startHour, 0.0)
        assertEquals(29.1, night.endHour, 1e-9)
        assertFalse(w.any { it.label == "العشاء" })
    }

    @Test
    fun nanTimesAreSkipped() {
        val bad = LocalPrayerTimes(5.0, 6.2, 12.0, 15.3, 18.0, Double.NaN)
        val w = PrayerQuietRules.windows(bad, 5.1, PrayerQuietPrefs())
        assertEquals(4, w.size)
    }
}
