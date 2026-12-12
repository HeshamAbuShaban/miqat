package app.miqat.core

import android.app.Notification
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import app.miqat.MainActivity
import app.miqat.R

/**
 * Builds the notifications themselves — one builder per KIND, so the system
 * settings show four meaningful channels instead of twenty-four.
 *
 * The motivational content rides ALONG at the end of another kind's payload
 * when the user asked for that («محتوى من ما تأتي به يكن مرفوقا مع اخواتها في
 * اخر المحتوى المقدم»), and stands alone when they did not.
 */
object NotificationPoster {

    private const val GROUP_DIRECT = "miqat_direct_group"

    /** The ongoing notification the adhan service owns. */
    const val ADHAN_NOTIFICATION_ID = 999

    /**
     * The adhan notification: the lock-screen full-screen intent opens the
     * alarm screen, and a stop action silences the call.
     */
    fun buildAdhanNotification(
        context: Context,
        slot: Int,
        label: String,
    ): android.app.Notification {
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
            Intent(context, AdhanService::class.java).apply { action = "app.miqat.action.STOP_ADHAN" },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        // the adhan SERVICE plays the audio; the channel stays silent so the
        // call is never doubled by a channel ringtone
        return NotificationCompat.Builder(context, NotifyChannels.DIRECT)
            .setSmallIcon(R.drawable.ic_notification_adhan)
            .setContentTitle("حان وقت $label")
            .setContentText("اضغط لعرض التفاصيل")
            .setColor(0xFFD4A857.toInt())
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setOngoing(true)
            .setAutoCancel(false)
            .setContentIntent(full)
            .setFullScreenIntent(full, true)
            .addAction(0, "إيقاف", stop)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .build()
    }

    /** Posts a notification whose body carries a text and its citation. */
    fun postWithText(
        context: Context,
        kind: NotifyKind,
        label: String,
        slot: Int,
        quiet: Boolean,
        text: String,
        citation: String?,
        estimated: Boolean = false,
    ) {
        val nm = context.getSystemService(NotificationManager::class.java) ?: return
        NotifyChannels.ensure(context)
        val prefs = NotificationPrefsStore.load(context)
        val body = (if (citation != null) "$text\n$citation" else text) +
            (if (estimated) "\n" + ESTIMATED else "")
        val sound = !quiet && kind == NotifyKind.DIRECT && prefs.adhanSound
        val builder = NotificationCompat.Builder(context, notifyChannel(context, kind, sound, false))
            .setColor(tintFor(kind, false))
            .setSmallIcon(iconFor(kind, iqama = false))
            .setContentTitle(titleFor(kind, label))
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(priorityFor(kind))
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setColor(tintFor(kind, false))
            .setAutoCancel(true)
        val contentIntent = PendingIntent.getActivity(
            context, slot + 1,
            Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        builder.setContentIntent(contentIntent)
        // a second door: ask the app for the schedule, not the alarm screen
        val infoIntent = PendingIntent.getActivity(
            context, 50 + slot,
            Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        builder.addAction(0, "المواقيت", infoIntent)
        // on API 26+ the channel owns the sound; this line covers API 24-25
        if (sound) builder.setDefaults(NotificationCompat.DEFAULT_SOUND)
        try {
            nm.notify(notificationId(kind, slot), builder.build())
        } catch (_: SecurityException) {
        }
    }

    /** The chip that says: this bound is OUR convention, not a ruling. */
    const val ESTIMATED = "تقديري بحسب الاصطلاح"

    fun post(
        context: Context,
        kind: NotifyKind,
        label: String,
        slot: Int,
        quiet: Boolean = false,
        estimated: Boolean = false,
        iqama: Boolean = false,
    ) {
        val nm = context.getSystemService(NotificationManager::class.java) ?: return
        NotifyChannels.ensure(context)

        val prefs = NotificationPrefsStore.load(context)
        val motivational = motivationalText(context)

        // the iqama belongs to the adhan notification too, not only to its own
        val iqamaDelay =
            if (kind == NotifyKind.DIRECT && !iqama && slot in 0..5) prefs.iqamaForIndex(slot)
            else 0
        val body = bodyFor(kind, label, motivational, prefs) +
            (if (estimated) "\n" + ESTIMATED else "") +
            (if (iqama) "\nإقامة الصلاة" else "") +
            (if (iqamaDelay > 0) "\nالإقامة بعد ${iqamaDelay} دقيقة" else "")
        val sound = !quiet && kind == NotifyKind.DIRECT && prefs.adhanSound
        val vibrate = !quiet && kind == NotifyKind.DIRECT && !iqama && prefs.vibrate
        val builder = NotificationCompat.Builder(
            context, notifyChannel(context, kind, sound, vibrate, iqama),
        )
            .setSmallIcon(iconFor(kind, iqama))
            .setContentTitle(titleFor(kind, label))
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(priorityFor(kind))
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setAutoCancel(true)
            .setOnlyAlertOnce(true)
            .setSilent(quiet)
            .setWhen(System.currentTimeMillis())
            .setShowWhen(true)

        val contentIntent = PendingIntent.getActivity(
            context, slot + 1,
            if (kind == NotifyKind.DIRECT) {
                Intent(context, app.miqat.ui.AlarmActivity::class.java).apply {
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                    putExtra("slot", slot)
                    putExtra("label", label)
                }
            } else {
                Intent(context, MainActivity::class.java).apply {
                    flags = Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
                }
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        builder.setContentIntent(contentIntent)
        // a second door: ask the app for the schedule, not the alarm screen
        val infoIntent = PendingIntent.getActivity(
            context, 50 + slot,
            Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        builder.addAction(0, "المواقيت", infoIntent)

        // On API 26+ the channel owns sound and vibration (see NotifyChannels).
        // These compat calls cover API 24-25 only, and never fire without the
        // user's opt-in.
        if (sound) builder.setDefaults(NotificationCompat.DEFAULT_SOUND)
        if (vibrate) builder.setVibrate(longArrayOf(0, 400, 200, 400))
        if (kind == NotifyKind.DIRECT) {
            builder.setGroup(GROUP_DIRECT)
            if (prefs.fullScreenAlarm && !quiet && Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                builder.setFullScreenIntent(contentIntent, true)
                builder.setCategory(NotificationCompat.CATEGORY_ALARM)
            }
        } else if (kind == NotifyKind.MOTIVATIONAL) {
            builder.setPriority(NotificationCompat.PRIORITY_LOW)
        }

        // the motivational line rides along at the END of the other payloads
        if (kind != NotifyKind.MOTIVATIONAL && prefs.motivationalAppended && motivational != null) {
            builder.setStyle(
                // append to the FULL body — rebuilding it here used to drop
                // the «تقديري» qualifier and the iqama line
                NotificationCompat.BigTextStyle().bigText(body + "\n" + motivational),
            )
        }

        try {
            nm.notify(notificationId(kind, slot), builder.build())
        } catch (e: SecurityException) {
            // POST_NOTIFICATIONS not granted (Android 13+): nothing to do but
            // stay silent — the alarm itself still fired.
        }
    }

    /** A user-triggered preview — the same payload the real alarm posts. */
    fun preview(context: Context, kind: NotifyKind, label: String) {
        post(context, kind, if (label.isBlank()) "ذكرى" else label, 9)
    }

    /** The channel id for this post, on the silent base or an alert variant. */
    private fun notifyChannel(
        context: Context,
        kind: NotifyKind,
        sound: Boolean,
        vibrate: Boolean,
        iqama: Boolean = false,
    ): String = NotifyChannels.idFor(context, channelFor(kind, iqama), sound, vibrate)

    /** Each kind carries its own flat white silhouette. */
    private fun iconFor(kind: NotifyKind, iqama: Boolean): Int = when {
        iqama -> R.drawable.ic_notification_iqama
        kind == NotifyKind.PREPARATORY -> R.drawable.ic_notification_preparatory
        kind == NotifyKind.DIRECT -> R.drawable.ic_notification_adhan
        kind == NotifyKind.REMINDER -> R.drawable.ic_notification_reminder
        else -> R.drawable.ic_notification
    }

    private fun channelFor(kind: NotifyKind, iqama: Boolean = false): String {
        if (iqama) return NotifyChannels.IQAMA
        return when (kind) {
        NotifyKind.PREPARATORY -> NotifyChannels.PREPARATORY
        NotifyKind.DIRECT -> NotifyChannels.DIRECT
        NotifyKind.REMINDER -> NotifyChannels.REMINDER
        // the founder ruled: the motivational nudge rides the reminder
        NotifyKind.MOTIVATIONAL -> NotifyChannels.REMINDER
        }
    }

    private fun tintFor(kind: NotifyKind, iqama: Boolean): Int = when {
        iqama -> 0xFF5CC4B8.toInt()          // teal — the window to the iqama
        kind == NotifyKind.REMINDER -> 0xFFEBD9A8.toInt()
        else -> 0xFFD4A857.toInt()           // brass — the appointed time
    }

    private fun priorityFor(kind: NotifyKind) = when (kind) {
        NotifyKind.DIRECT -> NotificationCompat.PRIORITY_HIGH
        NotifyKind.MOTIVATIONAL -> NotificationCompat.PRIORITY_LOW
        else -> NotificationCompat.PRIORITY_DEFAULT
    }

    private fun titleFor(kind: NotifyKind, label: String) = when (kind) {
        NotifyKind.PREPARATORY -> "اقترب وقت $label"
        NotifyKind.DIRECT -> if (label.startsWith("إقامة")) label else "حان وقت $label"
        // the reminder fires AFTER the time: it must not declare that a window
        // has closed (the advisory council, 2026-11-11)
        NotifyKind.REMINDER -> "مضى على وقت $label"
        NotifyKind.MOTIVATIONAL -> if (label.startsWith("غداً")) label else "ذكرى"
    }

    private fun bodyFor(
        kind: NotifyKind,
        label: String,
        motivational: String?,
        prefs: NotificationPrefs,
    ): String {
        val base = when (kind) {
            NotifyKind.PREPARATORY -> "استعدّ للصلاة — تهيّئ مكانك وقلبك"
            NotifyKind.DIRECT -> "حان وقت $label"
            NotifyKind.REMINDER -> "هل أديت $label؟"
            NotifyKind.MOTIVATIONAL -> motivational ?: ""
        }
        return base
    }

    /**
     * The reminder payload: the donor's own dhikr for that prayer, with the
     * verified citation printed under it (nothing ships uncited).
     */
    fun reminderPayload(context: Context, slot: Int): Pair<String, String?>? {
        AdhkarCitations.load(context)
        val events = MiqatData.prayerEvents(context, slot)
        val event = events.firstOrNull { AdhkarCitations.citationFor(it.id) != null } ?: return null
        val citation = AdhkarCitations.lineFor(event.id)
        return event.messageAr to citation
    }

    /** The contextual motivational line for today (Islamic day). */
    private fun motivationalText(context: Context): String? {
        val hijri = Hijri.today(offsetDays = UserSettings.display(context).hijriOffsetDays)
        val card = IslamicDays.todayCard(hijri) ?: return null
        return "${card.first} — ${card.second}"
    }

    private fun notificationId(kind: NotifyKind, slot: Int) = 100 + kind.ordinal * 10 + slot
}
