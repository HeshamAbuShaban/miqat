package app.miqat.core

import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import app.miqat.R

/**
 * The ongoing notification the adhan service owns: the prayer's name, the
 * iqama clock if the user set one, the next prayer, one benefit with its
 * source, a «مواقيت اليوم» action (posts the all-times card without opening
 * the app), a stop action, and — only when the user asked for it — the one
 * full-screen intent of the adhan.
 *
 * It lives beside the service, not in [NotificationPoster], so the service is
 * the single owner of both the sound and the alarm screen. The poster used to
 * build a second notification for the same moment; that is what doubled the
 * tray, the ring and the lock screen.
 */
object AdhanNotification {

    fun build(context: Context, slot: Int, label: String): android.app.Notification {
        NotifyChannels.ensure(context)
        val prefs = NotificationPrefsStore.load(context)
        val full = PendingIntent.getActivity(
            context, slot + 1,
            Intent(context, app.miqat.ui.AlarmActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                putExtra("slot", slot)
                putExtra("label", label)
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val stop = PendingIntent.getService(
            context, slot + 50,
            Intent(context, AdhanService::class.java).apply { action = AdhanService.ACTION_STOP_ADHAN },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val showTimes = PendingIntent.getBroadcast(
            context, slot + 60,
            Intent(context, TimesCardReceiver::class.java).setAction(TimesCard.ACTION_SHOW),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val iqamaAfter = if (slot in 0..5) prefs.iqamaForIndex(slot) else 0
        val body = PrayerNotice.build(context, slot, label, iqama = false)
            ?: if (iqamaAfter > 0) "الإقامة بعد $iqamaAfter دقيقة" else "اضغط لعرض التفاصيل"
        // the adhan SERVICE plays the audio; the channel stays silent so the
        // call is never doubled by a channel ringtone
        val builder = NotificationCompat.Builder(context, NotifyChannels.DIRECT)
            .setSmallIcon(R.drawable.ic_notification_adhan)
            .setContentTitle("حان وقت $label")
            .setContentText(body.lineSequence().first())
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setColor(0xFFD4A857.toInt())
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setOngoing(true)
            .setAutoCancel(false)
            .setContentIntent(full)
            .addAction(0, "مواقيت اليوم", showTimes)
            .addAction(0, "إيقاف", stop)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
        // one full-screen owner, and only when the user asked for it
        val nm = context.getSystemService(NotificationManager::class.java)
        val allowed = Build.VERSION.SDK_INT < 34 || nm == null || nm.canUseFullScreenIntent()
        if (prefs.fullScreenAlarm && allowed) builder.setFullScreenIntent(full, true)
        return builder.build()
    }
}
