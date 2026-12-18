package app.miqat.core

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import app.miqat.MainActivity
import app.miqat.R

/**
 * The Android side of «سكينة الصلاة»: asks the system for Do Not Disturb while
 * a prayer window is open, and hands the user's own mode back when it closes.
 *
 * Rules that keep it honest:
 *  - Nothing happens without the system's "Do Not Disturb access" grant.
 *  - Only a silence THIS app set is undone; if the user changed the mode by
 *    hand during the window, their choice stays.
 *  - The previous mode is written down once, before the first change, so two
 *    adjacent windows cannot overwrite it with our own temporary value.
 */
object PrayerQuietController {

    private const val FILE = "prayer_quiet_state"
    private const val K_ACTIVE = "active"
    private const val K_PREV = "prev_filter"
    private const val K_APPLIED = "applied_filter"
    private const val K_UNTIL = "until"
    private const val K_LABEL = "label"
    private const val NOTIF_ID = 998

    fun hasAccess(context: Context): Boolean {
        val nm = context.applicationContext.getSystemService(NotificationManager::class.java) ?: return false
        return nm.isNotificationPolicyAccessGranted
    }

    /** Opens the system screen where the user grants "Do Not Disturb access". */
    fun openAccessSettings(context: Context) {
        val intent = Intent(android.provider.Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        runCatching { context.startActivity(intent) }
    }

    /** The interruption filter for the chosen mode: alarms stay audible in both. */
    fun targetFilter(prefs: PrayerQuietPrefs): Int =
        if (prefs.mode == PrayerQuietRules.MODE_PRIORITY) {
            NotificationManager.INTERRUPTION_FILTER_PRIORITY
        } else {
            NotificationManager.INTERRUPTION_FILTER_ALARMS
        }

    fun isActive(context: Context): Boolean =
        context.applicationContext.getSharedPreferences(FILE, Context.MODE_PRIVATE)
            .getBoolean(K_ACTIVE, false)

    /** The instant the current silence ends, or 0 when nothing is active. */
    fun activeUntil(context: Context): Long =
        context.applicationContext.getSharedPreferences(FILE, Context.MODE_PRIVATE)
            .getLong(K_UNTIL, 0L)

    fun activate(context: Context, untilMillis: Long, label: String) {
        val app = context.applicationContext
        val prefs = PrayerQuietStore.load(app)
        if (!prefs.enabled || !hasAccess(app)) return
        val nm = app.getSystemService(NotificationManager::class.java) ?: return
        val target = targetFilter(prefs)
        val state = app.getSharedPreferences(FILE, Context.MODE_PRIVATE)
        val wasActive = state.getBoolean(K_ACTIVE, false)
        try {
            if (!wasActive) {
                state.edit().putInt(K_PREV, nm.currentInterruptionFilter).apply()
            }
            nm.setInterruptionFilter(target)
        } catch (e: SecurityException) {
            return
        }
        state.edit()
            .putBoolean(K_ACTIVE, true)
            .putInt(K_APPLIED, target)
            .putLong(K_UNTIL, untilMillis)
            .putString(K_LABEL, label)
            .apply()
        if (prefs.notify) postOngoing(app, nm, label, untilMillis) else nm.cancel(NOTIF_ID)
    }

    fun deactivate(context: Context) {
        val app = context.applicationContext
        val state = app.getSharedPreferences(FILE, Context.MODE_PRIVATE)
        val nm = app.getSystemService(NotificationManager::class.java)
        if (state.getBoolean(K_ACTIVE, false) && nm != null) {
            val applied = state.getInt(K_APPLIED, 0)
            val prev = state.getInt(K_PREV, NotificationManager.INTERRUPTION_FILTER_ALL)
            if (nm.currentInterruptionFilter == applied) {
                val restore = if (prev in 1..5) prev else NotificationManager.INTERRUPTION_FILTER_ALL
                runCatching { nm.setInterruptionFilter(restore) }
            }
        }
        state.edit().clear().apply()
        runCatching { nm?.cancel(NOTIF_ID) }
    }

    /** A silent, low-priority line that says why the phone is quiet, and until when. */
    private fun postOngoing(context: Context, nm: NotificationManager, label: String, untilMillis: Long) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val ch = NotificationChannel(
                NotifyChannels.QUIET, "سكينة الصلاة", NotificationManager.IMPORTANCE_LOW,
            ).apply {
                description = "إشعار صامت يوضّح لماذا الهاتف صامت"
                setSound(null, null)
                enableVibration(false)
                enableLights(false)
                setShowBadge(false)
            }
            nm.createNotificationChannel(ch)
        }
        val open = PendingIntent.getActivity(
            context, 77,
            Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val n = NotificationCompat.Builder(context, NotifyChannels.QUIET)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle("سكينة الصلاة")
            .setContentText("الهاتف صامت لـ$label — حتى ${clock(untilMillis)}")
            .setContentIntent(open)
            .setOngoing(true)
            .setSilent(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setCategory(NotificationCompat.CATEGORY_STATUS)
            .build()
        try {
            nm.notify(NOTIF_ID, n)
        } catch (e: SecurityException) {
            // POST_NOTIFICATIONS not granted: the silence still works, quietly
        }
    }

    private fun clock(epochMillis: Long): String {
        val cal = java.util.Calendar.getInstance().apply { timeInMillis = epochMillis }
        return String.format(
            java.util.Locale.US, "%02d:%02d",
            cal.get(java.util.Calendar.HOUR_OF_DAY), cal.get(java.util.Calendar.MINUTE),
        )
    }
}
