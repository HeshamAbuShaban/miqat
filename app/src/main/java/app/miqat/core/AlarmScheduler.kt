package app.miqat.core

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import android.provider.Settings
import android.util.Log
import app.miqat.R
import java.util.Calendar
import java.util.TimeZone

/**
 * S3 — the notification machinery, built to the council's map (4+1 channels,
 * not 24) and the donor's re-arm list.
 *
 * What is REAL here:
 *  - one NotificationChannel per KIND (تمهيدية/مباشرة/تذكيرية/تحفيزية) + a
 *    silent countdown channel; per-prayer granularity lives in the app, not in
 *    the system settings (24 channels would be unusable there).
 *  - exact alarms through AlarmManager for the six prayer times and the
 *    worship windows the user enabled.
 *  - re-arm on boot, time change and timezone change (the donor's list).
 *  - honest degradation: if exact alarms are not permitted, we fall back to
 *    inexact alarms and the UI says so — a late adhan must never be silent.
 */
object NotifyChannels {
    const val PREPARATORY = "miqat_preparatory"
    const val DIRECT = "miqat_direct"
    const val IQAMA = "miqat_iqama"
    const val REMINDER = "miqat_reminder"
    const val COUNTDOWN = "miqat_countdown"

    // A channel's sound, vibration and lights are FIXED when it is created.
    // So the base ids are silent — no sound, no vibration, no lights, no
    // badges — and an alert variant is created on first use, only after the
    // user opts in. `setDefaults(DEFAULT_SOUND)` cannot raise a silent
    // channel on API 26+; a second id can.
    private const val SUFFIX_SOUND = "_sound"
    private const val SUFFIX_VIBRATE = "_vibrate"
    private const val SUFFIX_ALERT = "_alert"

    fun ensure(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val nm = context.getSystemService(NotificationManager::class.java) ?: return
        silent(nm, PREPARATORY, "تنبيه تمهيدي", NotificationManager.IMPORTANCE_DEFAULT, "قبل الموعد بقليل")
        silent(nm, DIRECT, "الأذان", NotificationManager.IMPORTANCE_DEFAULT, "عند دخول وقت الصلاة")
        silent(nm, IQAMA, "الإقامة", NotificationManager.IMPORTANCE_DEFAULT, "النداء الثاني")
        silent(nm, REMINDER, "تذكير", NotificationManager.IMPORTANCE_DEFAULT, "بعد الموعد")
        silent(nm, COUNTDOWN, "العدّاد", NotificationManager.IMPORTANCE_LOW, "عدّاد دائم للمتبقي")
    }

    private fun silent(
        nm: NotificationManager,
        id: String,
        name: String,
        importance: Int,
        description: String,
    ) {
        val ch = NotificationChannel(id, name, importance).apply {
            this.description = description
            setSound(null, null)
            enableVibration(false)
            enableLights(false)
            setShowBadge(false)
        }
        nm.createNotificationChannel(ch)
    }

    /**
     * The channel to post on: the silent base id, or the alert variant that
     * matches the user's choice. Idempotent — re-creating an existing channel
     * keeps its original settings.
     */
    fun idFor(context: Context, base: String, sound: Boolean, vibrate: Boolean): String {
        if (!sound && !vibrate) return base
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return base
        val nm = context.getSystemService(NotificationManager::class.java) ?: return base
        val suffix = when {
            sound && vibrate -> SUFFIX_ALERT
            sound -> SUFFIX_SOUND
            else -> SUFFIX_VIBRATE
        }
        val id = base + suffix
        val tuned = when {
            sound && vibrate -> "صوت وهزاز"
            sound -> "صوت"
            else -> "هزاز"
        }
        val importance = if (base == DIRECT || base == IQAMA) {
            NotificationManager.IMPORTANCE_HIGH
        } else {
            NotificationManager.IMPORTANCE_DEFAULT
        }
        val ch = NotificationChannel(id, "${nameOf(base)} — $tuned", importance).apply {
            description = "نسخة مفعّلة يستطيع المستخدم إسكاتها من إعدادات النظام"
            setShowBadge(false)
            enableLights(false)
            if (sound) setSound(Settings.System.DEFAULT_NOTIFICATION_URI, null) else setSound(null, null)
            enableVibration(vibrate)
            if (vibrate) vibrationPattern = longArrayOf(0, 400, 200, 400)
        }
        nm.createNotificationChannel(ch)
        return id
    }

    private fun nameOf(base: String): String = when (base) {
        PREPARATORY -> "تنبيه تمهيدي"
        DIRECT -> "الأذان"
        IQAMA -> "الإقامة"
        REMINDER -> "تذكير"
        else -> "العدّاد"
    }
}

/** What a scheduled alarm carries. */
data class AlarmSpec(
    val kind: NotifyKind,
    /** 0..5 for the six prayer slots, -1 for a worship window. */
    val slot: Int,
    val label: String,
    /** Trigger time in epoch millis. */
    val atMillis: Long,
    /**
     * Is this a CONVENTION (a worship window's bound, computed by our own
     * rule)? Then the payload must carry «تقديري بحسب الاصطلاح» — a window
     * bound announced without it is a claim of certainty we do not have.
     */
    val estimated: Boolean = false,
    /** The iqama — the second call, minutes after the adhan. */
    val iqama: Boolean = false,
)

object AlarmScheduler {

    private const val TAG = "MiqatAlarm"
    const val ACTION_ALARM = "app.miqat.action.ALARM"

    /**
     * Schedule every enabled alarm for the next 24 h. Called on start, on
     * every settings change, and after boot/time changes.
     */
    fun reschedule(context: Context) {
        val app = context.applicationContext
        NotifyChannels.ensure(app)
        val prefs = NotificationPrefsStore.load(app)
        val city = UserSettings.city(app) ?: CityStore.MAKKAH
        val adjusts = UserSettings.adjusts(app)
        val display = UserSettings.display(app)
        val method = MethodTable[display.methodOverride ?: city.calcMethod]
        val offset = display.manualUtcOffsetMinutes?.let { it / 60.0 } ?: city.utcOffset
        val loc = Location(city.lat, city.lon, offset)

        val am = app.getSystemService(AlarmManager::class.java) ?: return
        val canExact = Build.VERSION.SDK_INT < Build.VERSION_CODES.S || am.canScheduleExactAlarms()

        val now = System.currentTimeMillis()
        val cal = Calendar.getInstance().apply { timeInMillis = now }
        val (y, m, d) = cityDateOf(city, offset, now)
        val (ty, tm, td) = cityDateOf(city, offset, now + 86_400_000L)

        fun timesOf(yy: Int, mm: Int, dd: Int): LocalPrayerTimes {
            val t = PrayerTimes.compute(yy, mm, dd, loc, method)
            return LocalPrayerTimes(
                t.fajr + adjusts.fajr / 60.0, t.sunrise + adjusts.sunrise / 60.0,
                t.dhuhr + adjusts.dhuhr / 60.0, t.asr + adjusts.asr / 60.0,
                t.maghrib + adjusts.maghrib / 60.0, t.isha + adjusts.isha / 60.0,
            )
        }
        val today = timesOf(y, m, d)
        val tomorrow = timesOf(ty, tm, td)
        val prayerNames = Prayers.NAMES
        val todayList = listOf(
            today.fajr, today.sunrise, today.dhuhr, today.asr, today.maghrib, today.isha,
        )
        val tomorrowList = listOf(
            tomorrow.fajr, tomorrow.sunrise, tomorrow.dhuhr, tomorrow.asr, tomorrow.maghrib, tomorrow.isha,
        )

        val specs = mutableListOf<AlarmSpec>()

        // --- direct adhan per prayer ---
        if (prefs.kindOn(NotifyKind.DIRECT)) {
            for (i in 0..5) {
                if (!prefs.directOn(i)) continue
                // the sunris is not a prayer — the adhan is for the five + none
                if (i == 1) continue
                val at = epochFor(city, offset, now, todayList[i], isTomorrow = false)
                if (at > now) specs.add(AlarmSpec(NotifyKind.DIRECT, i, prayerNames[i], at))
                val at2 = epochFor(city, offset, now, tomorrowList[i], isTomorrow = true)
                if (at2 > now) specs.add(AlarmSpec(NotifyKind.DIRECT, i, prayerNames[i], at2))
                // the iqama — the second call, if the user asked for it
                val delay = prefs.iqamaForIndex(i) // NOT the global default
                if (delay > 0) {
                    val iq1 = at + delay * 60_000L
                    if (iq1 > now) specs.add(AlarmSpec(NotifyKind.DIRECT, i, "إقامة ${prayerNames[i]}", iq1, iqama = true))
                    val iq2 = at2 + delay * 60_000L
                    if (iq2 > now) specs.add(AlarmSpec(NotifyKind.DIRECT, i, "إقامة ${prayerNames[i]}", iq2, iqama = true))
                }
            }
        }

        // --- preparatory (lead time) ---
        if (prefs.kindOn(NotifyKind.PREPARATORY)) {
            val lead = prefs.preparatoryLeadMinutes * 60_000L
            for (i in 0..5) {
                if (!prefs.directOn(i) || i == 1) continue
                val at = epochFor(city, offset, now, todayList[i], isTomorrow = false) - lead
                if (at > now) specs.add(AlarmSpec(NotifyKind.PREPARATORY, i, prayerNames[i], at))
                val at2 = epochFor(city, offset, now, tomorrowList[i], isTomorrow = true) - lead
                if (at2 > now) specs.add(AlarmSpec(NotifyKind.PREPARATORY, i, prayerNames[i], at2))
            }
        }

        // --- reminder (after the time) ---
        if (prefs.kindOn(NotifyKind.REMINDER)) {
            val delay = prefs.reminderDelayMinutes * 60_000L
            for (i in 0..5) {
                if (!prefs.directOn(i) || i == 1) continue
                val at = epochFor(city, offset, now, todayList[i], isTomorrow = false) + delay
                if (at > now) specs.add(AlarmSpec(NotifyKind.REMINDER, i, prayerNames[i], at))
                val at2 = epochFor(city, offset, now, tomorrowList[i], isTomorrow = true) + delay
                if (at2 > now) specs.add(AlarmSpec(NotifyKind.REMINDER, i, prayerNames[i], at2))
            }
        }

        // --- the fasting / motivational nudge (the تحفيزية kind) ---
        if (prefs.motivationalAppended && prefs.fastingReminderEnabled) {
            for (dayAhead in 1..7) {
                val (dy, dm, dd) = cityDateOf(city, offset, now + dayAhead * 86_400_000L)
                val hijri = Hijri.at(dy, dm, dd, display.hijriOffsetDays)
                if (!fastingDayMatches(prefs, hijri)) continue
                val card = IslamicDays.todayCard(hijri) ?: continue
                val times = PrayerTimes.compute(dy, dm, dd, loc, method)
                val hour = if (prefs.fastingReminderTime == "fajr") {
                    times.fajr - 20.0 / 60.0
                } else {
                    times.maghrib + 20.0 / 60.0
                }
                val at = epochFor(city, offset, now, hour, isTomorrow = dayAhead >= 1)
                if (at > now) {
                    specs.add(AlarmSpec(NotifyKind.MOTIVATIONAL, -10, "غداً ${card.first}", at))
                }
            }
        }

        // --- worship windows (الضحى / الأسحار / الثلث الأخير) ---
        val night = WorshipWindows.night(today.maghrib, tomorrow.fajr)
        val duha = WorshipWindows.duha(today.sunrise, today.dhuhr)
        val sahar = WorshipWindows.sahar(today.maghrib, tomorrow.fajr)
        if (prefs.kindOn(NotifyKind.DIRECT)) {
            val dAt = epochFor(city, offset, now, duha.startHour, isTomorrow = false)
            if (!duha.startHour.isNaN() && dAt > now) {
                specs.add(AlarmSpec(NotifyKind.DIRECT, -1, "وقت الضحى", dAt))
            }
            val sAt = epochFor(city, offset, now, sahar.startHour, isTomorrow = true)
            if (!sahar.startHour.isNaN() && sAt > now) {
                specs.add(AlarmSpec(NotifyKind.DIRECT, -2, "وقت الأسحار", sAt, estimated = true))
            }
            val tAt = epochFor(city, offset, now, night.lastThirdStartHour, isTomorrow = true)
            if (!night.lastThirdStartHour.isNaN() && tAt > now) {
                specs.add(AlarmSpec(NotifyKind.DIRECT, -3, "الثلث الأخير من الليل", tAt, estimated = true))
            }
        }

        // --- CANCEL-AND-REBUILD ---
        // Android keeps an alarm until the SAME PendingIntent is cancelled;
        // leaving a key out of the new specs does not disarm it. The old code
        // cancelled a key that was never scheduled, so switching a kind (or a
        // prayer, or the iqama) off could still leave its alarm armed.
        for (kind in NotifyKind.entries) {
            for (slot in -10..9) {
                val stale = PendingIntent.getBroadcast(
                    app,
                    REQUEST_BASE + kind.ordinal * 10 + (slot + 1),
                    Intent(app, AlarmReceiver::class.java).setAction(ACTION_ALARM),
                    PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE,
                )
                if (stale != null) {
                    am.cancel(stale)
                    stale.cancel()
                }
            }
        }

        // quiet hours: the alarm still fires, but the notification stays silent
        val quiet = prefs.quietFromMinute >= 0
        for (spec in specs) {
            val inQuiet = quiet && quietActive(prefs, spec.atMillis, offset)
            schedule(app, am, spec, canExact, inQuiet)
        }
        Log.i(TAG, "scheduled ${specs.size} alarms (exact=$canExact)")
    }

    private const val REQUEST_BASE = 9100

    /** Does the user want a nudge about this Islamic day? */
    private fun fastingDayMatches(prefs: NotificationPrefs, h: IslamicDay): Boolean {
        val days = prefs.fastingReminderDays
        if (days.contains("white") && IslamicDays.isWhiteDays(h)) return true
        if (days.contains("arafah") && IslamicDays.isDayOfArafah(h)) return true
        if (days.contains("ashura") && IslamicDays.isAshura(h)) return true
        if (days.contains("shawwal") && IslamicDays.isSixOfShawwal(h)) return true
        if (days.contains("monday") && IslamicDays.isMondayThursday(h) && h.weekday == 2) return true
        if (days.contains("thursday") && IslamicDays.isMondayThursday(h) && h.weekday == 5) return true
        return false
    }

    /** Is this instant inside the user's quiet window (city wall clock)? */
    private fun quietActive(prefs: NotificationPrefs, epoch: Long, offset: Double): Boolean {
        val cal = Calendar.getInstance(TimeZone.getTimeZone("UTC"))
        cal.timeInMillis = epoch + (offset * 3_600_000.0).toLong()
        val minute = cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE)
        return prefs.quietActive(minute)
    }

    private fun schedule(
        context: Context, am: AlarmManager, spec: AlarmSpec, canExact: Boolean, quiet: Boolean,
    ) {
        val intent = Intent(context, AlarmReceiver::class.java).apply {
            action = ACTION_ALARM
            putExtra("kind", spec.kind.name)
            putExtra("slot", spec.slot)
            putExtra("label", spec.label)
            putExtra("quiet", quiet)
            putExtra("estimated", spec.estimated)
            putExtra("iqama", spec.iqama)
        }
        val pi = PendingIntent.getBroadcast(
            context,
            REQUEST_BASE + spec.kind.ordinal * 10 + (spec.slot + 1),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        try {
            if (canExact) {
                am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, spec.atMillis, pi)
            } else {
                // honest degradation: it may be late, but it will arrive
                am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, spec.atMillis, pi)
            }
        } catch (e: SecurityException) {
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, spec.atMillis, pi)
        }
    }

    /** Epoch millis of a city wall-clock hour, today or tomorrow. */
    private fun epochFor(
        city: City,
        offset: Double,
        now: Long,
        hourOfDay: Double,
        isTomorrow: Boolean,
    ): Long {
        if (hourOfDay.isNaN()) return 0L
        val (y, m, d) = cityDateOf(city, offset, now)
        val cal = Calendar.getInstance(TimeZone.getTimeZone("UTC"))
        val dayShift = if (isTomorrow) 86_400_000L else 0L
        val midnightUtc = (now + dayShift) - (((now + dayShift) / 1000) % 86_400) * 1000
        cal.timeInMillis = midnightUtc + (hourOfDay * 3_600_000.0).toLong()
        // convert the city wall clock to epoch: wall = utc + offset
        var epoch = cal.timeInMillis - (offset * 3_600_000.0).toLong()
        // keep the same Y/M/D in the city frame
        val check = cityDateOf(city, offset, epoch)
        if (check != Triple(y, m, d)) {
            // the wall clock belongs to the other day — recompute from the date
            val c2 = Calendar.getInstance(TimeZone.getTimeZone("UTC"))
            val ymd = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
                clear(); set(check.first, check.second - 1, check.third)
            }
            c2.timeInMillis = ymd.timeInMillis + (hourOfDay * 3_600_000.0).toLong()
            epoch = c2.timeInMillis - (offset * 3_600_000.0).toLong()
        }
        return epoch
    }

    private fun cityDateOf(city: City, offset: Double, epoch: Long): Triple<Int, Int, Int> {
        val cal = Calendar.getInstance(TimeZone.getTimeZone("UTC"))
        cal.timeInMillis = epoch + (offset * 3_600_000.0).toLong()
        return Triple(cal.get(Calendar.YEAR), cal.get(Calendar.MONTH) + 1, cal.get(Calendar.DAY_OF_MONTH))
    }
}

/** Fires the scheduled notification and re-arms the following ones. */
class AlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        NotifyChannels.ensure(context)
        val kind = NotifyKind.valueOf(intent.getStringExtra("kind") ?: NotifyKind.DIRECT.name)
        val label = intent.getStringExtra("label") ?: "الموعد"
        val slot = intent.getIntExtra("slot", -1)
        val quiet = intent.getBooleanExtra("quiet", false)
        val estimated = intent.getBooleanExtra("estimated", false)
        val iqama = intent.getBooleanExtra("iqama", false)
        if (kind == NotifyKind.REMINDER) {
            // the reminder carries the dhikr (with its verified citation)
            val payload = NotificationPoster.reminderPayload(context, slot)
            if (payload != null) {
                NotificationPoster.postWithText(
                    context, kind, label, slot, quiet, payload.first, payload.second, estimated,
                )
            } else {
                NotificationPoster.post(context, kind, label, slot, quiet, estimated)
            }
        } else {
            NotificationPoster.post(context, kind, label, slot, quiet, estimated, iqama)
        }
        // the widget counts down to the NEXT prayer — at the moment a prayer
        // arrives, that next one changes
        try {
            app.miqat.ui.widget.MiqatWidgetProvider.refresh(context)
        } catch (e: Exception) {
            // a widget must never break a notification
        }

        // the adhan itself: a foreground service so it is heard with the phone
        // in a pocket — but NOT for the iqama (a second call is not an adhan:
        // the recitation used to play twice per prayer)
        if (kind == NotifyKind.DIRECT && !quiet && !iqama) {
            val prefs = NotificationPrefsStore.load(context)
            if (prefs.adhanSound) {
                try {
                    val svc = Intent(context, AdhanService::class.java).apply {
                        putExtra("slot", slot)
                        putExtra("label", label)
                        putExtra("pack", prefs.adhanPack)
                        putExtra("version", prefs.adhanVersion)
                    }
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                        context.startForegroundService(svc)
                    } else {
                        context.startService(svc)
                    }
                } catch (e: Exception) {
                    Log.w("MiqatAlarm", "adhan service failed: ${e.message}")
                }
            }
        }
        // keep the chain alive
        AlarmScheduler.reschedule(context)
    }
}

/** Re-arms after boot, time change, timezone change — the donor's list. */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            Intent.ACTION_BOOT_COMPLETED,
            Intent.ACTION_MY_PACKAGE_REPLACED,
            Intent.ACTION_TIME_CHANGED,
            Intent.ACTION_TIMEZONE_CHANGED,
            Intent.ACTION_DATE_CHANGED -> AlarmScheduler.reschedule(context)
            else -> {}
        }
        // the widget's minute tick is armed here as well: after a reboot the
        // countdown would otherwise stand still until the app is opened
        if (intent.action != null) {
            app.miqat.ui.widget.MiqatWidgetProvider.armAndRefresh(context)
        }
    }
}
