package app.miqat.core

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import java.util.Calendar
import java.util.TimeZone

/**
 * Arms the silence boundaries: one exact alarm at each prayer window's start
 * and one at its end. Called wherever the prayer alarms are re-armed (app
 * start, settings change, boot, time change, and after each boundary fires).
 *
 * Cancel-and-rebuild: every boundary PendingIntent is wiped first, so turning
 * the feature off (or changing a prayer) can never leave a silence armed.
 */
object PrayerQuietScheduler {

    const val ACTION_BOUNDARY = "app.miqat.action.QUIET_BOUNDARY"
    private const val BASE = 9700
    private const val SPAN = 40

    fun reschedule(context: Context) {
        val app = context.applicationContext
        val prefs = PrayerQuietStore.load(app)
        val am = app.getSystemService(AlarmManager::class.java) ?: return

        for (i in 0 until SPAN) {
            val stale = PendingIntent.getBroadcast(
                app, BASE + i,
                Intent(app, QuietReceiver::class.java).setAction(ACTION_BOUNDARY),
                PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE,
            )
            if (stale != null) {
                am.cancel(stale)
                stale.cancel()
            }
        }
        if (!prefs.enabled || !PrayerQuietController.hasAccess(app)) {
            // off, or not allowed: never leave a silence behind
            PrayerQuietController.deactivate(app)
            return
        }

        val city = UserSettings.city(app) ?: CityStore.MAKKAH
        val adjusts = UserSettings.adjusts(app)
        val display = UserSettings.display(app)
        val method = MethodTable[display.methodOverride ?: city.calcMethod]
        val offset = display.manualUtcOffsetMinutes?.let { it / 60.0 } ?: city.utcOffset
        val loc = Location(city.lat, city.lon, offset)
        val now = System.currentTimeMillis()

        fun timesOf(dayShift: Int): LocalPrayerTimes {
            val (y, m, d) = cityDateOf(offset, now + dayShift * 86_400_000L)
            val t = PrayerTimes.compute(y, m, d, loc, method)
            return LocalPrayerTimes(
                t.fajr + adjusts.fajr / 60.0, t.sunrise + adjusts.sunrise / 60.0,
                t.dhuhr + adjusts.dhuhr / 60.0, t.asr + adjusts.asr / 60.0,
                t.maghrib + adjusts.maghrib / 60.0, t.isha + adjusts.isha / 60.0,
            )
        }
        val yesterday = timesOf(-1)
        val today = timesOf(0)
        val tomorrow = timesOf(1)
        val dayAfter = timesOf(2)

        // Three city-days: yesterday's night window can still be running after
        // midnight, and tomorrow's boundaries are armed before the day turns.
        val days = listOf(
            Triple(-1, PrayerQuietRules.windows(yesterday, today.fajr, prefs), yesterday),
            Triple(0, PrayerQuietRules.windows(today, tomorrow.fajr, prefs), today),
            Triple(1, PrayerQuietRules.windows(tomorrow, dayAfter.fajr, prefs), tomorrow),
        )

        var activeUntil = 0L
        var activeLabel: String? = null
        for ((dayShift, windows, _) in days) {
            for (w in windows) {
                val s = epoch(now, offset, dayShift, w.startHour)
                val e = epoch(now, offset, dayShift, w.endHour)
                if (now >= s && now < e && e > activeUntil) {
                    activeUntil = e
                    activeLabel = w.label
                }
            }
        }
        if (activeLabel != null) {
            PrayerQuietController.activate(app, activeUntil, activeLabel)
        } else {
            PrayerQuietController.deactivate(app)
        }

        val canExact = Build.VERSION.SDK_INT < Build.VERSION_CODES.S || am.canScheduleExactAlarms()
        var index = 0
        for ((dayShift, windows, _) in days) {
            for (w in windows) {
                if (index >= SPAN) break
                val s = epoch(now, offset, dayShift, w.startHour)
                val e = epoch(now, offset, dayShift, w.endHour)
                if (s > now) schedule(am, app, s, true, w.label, e, canExact, index++)
                if (index < SPAN && e > now) schedule(am, app, e, false, w.label, e, canExact, index++)
            }
        }
    }

    private fun schedule(
        am: AlarmManager,
        app: Context,
        at: Long,
        start: Boolean,
        label: String,
        until: Long,
        canExact: Boolean,
        index: Int,
    ) {
        val intent = Intent(app, QuietReceiver::class.java).apply {
            action = ACTION_BOUNDARY
            putExtra("start", start)
            putExtra("label", label)
            putExtra("until", until)
        }
        val pi = PendingIntent.getBroadcast(
            app, BASE + index, intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        try {
            if (canExact) {
                am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi)
            } else {
                am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi)
            }
        } catch (e: SecurityException) {
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi)
        }
    }

    /** Epoch millis of a city wall-clock hour on a city-day relative to today. */
    private fun epoch(now: Long, offset: Double, dayShift: Int, hourOfDay: Double): Long {
        val offsetMs = (offset * 3_600_000.0).toLong()
        val wallNow = now + offsetMs
        val midnight = Math.floorDiv(wallNow, 86_400_000L) * 86_400_000L
        return midnight + dayShift * 86_400_000L + (hourOfDay * 3_600_000.0).toLong() - offsetMs
    }

    private fun cityDateOf(offset: Double, epoch: Long): Triple<Int, Int, Int> {
        val cal = Calendar.getInstance(TimeZone.getTimeZone("UTC"))
        cal.timeInMillis = epoch + (offset * 3_600_000.0).toLong()
        return Triple(cal.get(Calendar.YEAR), cal.get(Calendar.MONTH) + 1, cal.get(Calendar.DAY_OF_MONTH))
    }
}

/** Fires at a window's start or end and re-arms what comes next. */
class QuietReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.getBooleanExtra("start", false)) {
            PrayerQuietController.activate(
                context,
                intent.getLongExtra("until", 0L),
                intent.getStringExtra("label") ?: "الصلاة",
            )
        } else {
            PrayerQuietController.deactivate(context)
        }
        PrayerQuietScheduler.reschedule(context)
    }
}
