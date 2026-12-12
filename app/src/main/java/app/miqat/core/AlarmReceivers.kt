package app.miqat.core

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import android.util.Log

/**
 * Fires the scheduled notification and re-arms the following ones.
 *
 * Split out of [AlarmScheduler] so neither file has to grow past the monolith
 * gate: the scheduler decides WHEN, this decides WHAT the user sees.
 */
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
        // in a pocket — but NOT for the iqama (a second call is not an adhan),
        // and not for a worship window (an adhan at 03:00 rang beside the night
        // alarm): only the five prayers get the recitation
        if (kind == NotifyKind.DIRECT && !quiet && !iqama && slot in 0..5) {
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
