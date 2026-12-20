package app.miqat.core

import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import app.miqat.MainActivity
import app.miqat.R
import java.util.Calendar

/**
 * The «مواقيت اليوم» notification: every prayer of the day, posted WITHOUT
 * opening the app.
 *
 * Three doors lead to it — the Quick Settings tile «مواقيت الصلاة», the
 * launcher long-press shortcut «مواقيت اليوم», and the action button on the
 * other notifications. A fourth press on «تحديث» inside the card refreshes it
 * on the spot. The card is silent, one notification, and can be swiped away.
 */
object TimesCard {

    const val ID = 997
    const val ACTION_SHOW = "app.miqat.action.SHOW_TIMES"

    fun publish(context: Context) {
        val app = context.applicationContext
        NotifyChannels.ensure(app)
        val nm = app.getSystemService(NotificationManager::class.java) ?: return
        val state = AppStateHolder.state(app)
        val now = System.currentTimeMillis()
        val (y, m, d) = state.cityDate(now)
        val times = state.times(y, m, d)
        val (ty, tm, td) = state.cityTomorrow(now)
        val tomorrow = state.times(ty, tm, td)
        val timers = Timers.of(
            prayerPoints(times, tomorrow.fajr, Prayers.NAMES),
            state.cityHourOfDay(now),
            state.notifications.iqamaMinutes,
            iqamaFor = { state.iqamaMinutesFor(it) },
        )
        val nextIndex = Prayers.NAMES.indexOf(timers.nextPrayer)
        val minutes = listOf(times.fajr, times.dhuhr, times.asr, times.maghrib, times.isha)
            .map { Prayers.minutesOf(it) }
        val nextDelay = if (nextIndex in 0..5) state.iqamaMinutesFor(Prayers.KEYS[nextIndex]) else 0
        val nextHour = if (timers.nextIsTomorrow) timers.nextAt - 24.0 else timers.nextAt
        val iqamaNext = if (nextIndex in 0..5 && nextDelay > 0) {
            (Prayers.minutesOf(nextHour) + nextDelay) % 1440
        } else null
        val display = state.display
        val data = TimesCardText.build(
            state.city.ar, minutes, nextIndex, timers.nextIn, iqamaNext,
            display.arabicIndicDigits, display.use12h,
            state.cityCalendar(now).get(Calendar.DAY_OF_YEAR),
        )

        val open = PendingIntent.getActivity(
            app, 1,
            Intent(app, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val refresh = PendingIntent.getBroadcast(
            app, 2,
            Intent(app, TimesCardReceiver::class.java).setAction(ACTION_SHOW),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val n = NotificationCompat.Builder(app, NotifyChannels.SCHEDULE)
            .setSmallIcon(R.drawable.ic_notification)
            .setColor(0xFFD4A857.toInt())
            .setContentTitle(data.title)
            .setContentText(data.summary)
            .setStyle(NotificationCompat.BigTextStyle().bigText(data.lines.joinToString("\n")))
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setSilent(true)
            .setAutoCancel(true)
            .setOnlyAlertOnce(true)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setShowWhen(true)
            .setWhen(now)
            .setContentIntent(open)
            .addAction(0, "تحديث", refresh)
            .build()
        try {
            nm.notify(ID, n)
        } catch (_: SecurityException) {
            // POST_NOTIFICATIONS not granted: nothing to post, the tile says so
        }
    }
}

/** The door the tile, the shortcut and the other notifications' buttons use. */
class TimesCardReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        TimesCard.publish(context)
    }
}
