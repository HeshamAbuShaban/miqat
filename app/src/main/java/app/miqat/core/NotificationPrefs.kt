package app.miqat.core

import android.content.Context
import android.content.SharedPreferences

/**
 * Notification taxonomy + per-prayer control (R6, donor `AdhanPreferences` +
 * `RemindersSilentPreferences` + `VibrationPreferences` parity).
 *
 * The four kinds are Hesham's own taxonomy (research-agenda R6):
 *  - تمهيدية  PREPARATORY — lead time before the appointed time
 *  - مباشرة   DIRECT      — at the appointed time (adhan)
 *  - تذكيرية  REMINDER    — after it (missed-prayer dhikr / iqama gap)
 *  - تحفيزية  MOTIVATIONAL — separate channel; virtues + fasting encouragement
 * The motivational kind may ride ALONG appended to another kind's payload
 * («محتوى من ما تأتي به يكن مرفوقا مع اخواتها في اخر المحتوى المقدم»).
 */
enum class NotifyKind { PREPARATORY, DIRECT, REMINDER, MOTIVATIONAL }

data class NotificationPrefs(
    /**
     * Which kinds are enabled at all. Everything starts OFF: a fresh install
     * must not chime, vibrate or wake a lock screen until the user asks for
     * it. [NotificationPrefsStore.load] reads an absent key as the same false,
     * so no stored state can quietly switch a kind back on.
     */
    val kindEnabled: Map<NotifyKind, Boolean> = mapOf(
        NotifyKind.PREPARATORY to false,
        NotifyKind.DIRECT to false,
        NotifyKind.REMINDER to false,
    ),
    /** Per-slot enable for the direct adhan (index 0..5 = fajr..isha). */
    val directPerPrayer: List<Boolean> = List(6) { true },
    /** Minutes before the appointed time for the preparatory nudge. */
    val preparatoryLeadMinutes: Int = 10,
    /** Minutes after the appointed time for the reminder. */
    val reminderDelayMinutes: Int = 20,
    /** Append the motivational text to other kinds' payloads (vs. standalone). */
    val motivationalAppended: Boolean = true,
    /** Standalone motivational notifications (fasting virtues, Islamic days). */
    /** Play the adhan audio (vs. a plain notification). Opt-in only. */
    val adhanSound: Boolean = false,
    /** Which adhan pack to play (standard / maghrebi / haramayn). */
    val adhanPack: String = "standard",
    /** Which recording of the pack (each pack ships two). */
    val adhanVersion: Int = 1,
    // --- the fasting / motivational reminder (the تحفيزية kind) ---
    /** A nightly nudge about tomorrow's fasting. */
    val fastingReminderEnabled: Boolean = false,
    /** When the nudge arrives: "maghrib" (after sunset) or "fajr" (before dawn). */
    val fastingReminderTime: String = "maghrib",
    /** Which days the reminder mentions. */
    val fastingReminderDays: Set<String> = setOf("monday", "thursday", "white", "arafah", "ashura", "shawwal"),
    /** The default iqama (the second call) — minutes after the adhan; 0 = off. */
    val iqamaMinutes: Int = 0,
    /** Per-prayer overrides of that default, keyed by [PRAYER_KEY] ("fajr" …). */
    val iqamaByPrayer: Map<String, Int> = emptyMap(),
    /** The always-on countdown notification. */
    val alwaysOnCountdown: Boolean = false,
    /** Vibration on the direct adhan. Opt-in only. */
    val vibrate: Boolean = false,
    /** Full-screen lockscreen intent (the alarm experience). Opt-in only. */
    val fullScreenAlarm: Boolean = false,
    /** Keep a persistent countdown notification. */
    /** Quiet hours — notifications suppressed between these minutes (0..1439). */
    val quietFromMinute: Int = -1,
    val quietToMinute: Int = -1,
) {
    fun kindOn(kind: NotifyKind): Boolean = kindEnabled[kind] ?: false

    /** The same effective iqama delay the Home screen and the widget read. */
    fun iqamaForIndex(index: Int): Int =
        iqamaByPrayer[Prayers.KEYS.getOrNull(index)] ?: iqamaMinutes

    fun directOn(index: Int): Boolean = directPerPrayer.getOrElse(index) { true }

    fun quietActive(nowMinuteOfDay: Int): Boolean {
        if (quietFromMinute < 0 || quietToMinute < 0) return false
        return if (quietFromMinute <= quietToMinute)
            nowMinuteOfDay in quietFromMinute..quietToMinute
        else nowMinuteOfDay >= quietFromMinute || nowMinuteOfDay <= quietToMinute
    }
}

object NotificationPrefsStore {

    private const val FILE = "notification_prefs"
    private const val K_ADHAN_PACK = "adhan_pack"
    private const val K_ADHAN_VERSION = "adhan_version"
    private const val K_FASTING_ON = "fasting_on"
    private const val K_FASTING_TIME = "fasting_time"
    private const val K_FASTING_DAYS = "fasting_days"
    private const val K_IQAMA = "iqama_minutes"
    private const val K_IQAMA_BY_PRAYER = "iqama_by_prayer"
    private const val K_COUNTDOWN = "always_on_countdown"

    private fun prefs(context: Context): SharedPreferences =
        context.getSharedPreferences(FILE, Context.MODE_PRIVATE)

    fun load(context: Context): NotificationPrefs {
        val p = prefs(context)
        val defaults = NotificationPrefs()
        return NotificationPrefs(
            kindEnabled = NotifyKind.entries.associateWith { kind ->
                p.getBoolean("kind_${kind.name}", defaults.kindOn(kind))
            },
            directPerPrayer = (0..5).map {
                p.getBoolean("direct_$it", defaults.directPerPrayer.getOrElse(it) { true })
            },
            preparatoryLeadMinutes = p.getInt("prep_lead", defaults.preparatoryLeadMinutes),
            reminderDelayMinutes = p.getInt("reminder_delay", defaults.reminderDelayMinutes),
            motivationalAppended = p.getBoolean("mot_appended", defaults.motivationalAppended),
            adhanSound = p.getBoolean("adhan_sound", defaults.adhanSound),
            adhanPack = p.getString(K_ADHAN_PACK, defaults.adhanPack) ?: defaults.adhanPack,
            adhanVersion = p.getInt(K_ADHAN_VERSION, defaults.adhanVersion),
            fastingReminderEnabled = p.getBoolean(K_FASTING_ON, false),
            fastingReminderTime = p.getString(K_FASTING_TIME, "maghrib") ?: "maghrib",
            fastingReminderDays = p.getStringSet(
                K_FASTING_DAYS, defaults.fastingReminderDays,
            ) ?: defaults.fastingReminderDays,
            iqamaMinutes = p.getInt(K_IQAMA, defaults.iqamaMinutes),
            iqamaByPrayer = (p.getString(K_IQAMA_BY_PRAYER, "") ?: "")
                .split(',').filter { it.contains(':') }
                .mapNotNull { pair ->
                    val parts = pair.split(':')
                    val delay = parts.getOrNull(1)?.toIntOrNull()
                    if (parts.size == 2 && delay != null && delay >= 0) parts[0] to delay else null
                }.toMap(),
            alwaysOnCountdown = p.getBoolean(K_COUNTDOWN, defaults.alwaysOnCountdown),
            vibrate = p.getBoolean("vibrate", defaults.vibrate),
            fullScreenAlarm = p.getBoolean("fsi", defaults.fullScreenAlarm),
            quietFromMinute = p.getInt("quiet_from", -1),
            quietToMinute = p.getInt("quiet_to", -1),
        )
    }

    fun save(context: Context, n: NotificationPrefs) {
        val e = prefs(context).edit()
        for ((k, v) in n.kindEnabled) e.putBoolean("kind_${k.name}", v)
        for (i in 0..5) e.putBoolean("direct_$i", n.directPerPrayer.getOrElse(i) { true })
        e.putInt("prep_lead", n.preparatoryLeadMinutes)
        e.putInt("reminder_delay", n.reminderDelayMinutes)
        e.putBoolean("mot_appended", n.motivationalAppended)
        e.putBoolean("adhan_sound", n.adhanSound)
        e.putString(K_ADHAN_PACK, n.adhanPack)
        e.putInt(K_ADHAN_VERSION, n.adhanVersion)
        e.putBoolean(K_FASTING_ON, n.fastingReminderEnabled)
        e.putString(K_FASTING_TIME, n.fastingReminderTime)
        e.putStringSet(K_FASTING_DAYS, n.fastingReminderDays)
        e.putInt(K_IQAMA, n.iqamaMinutes)
        e.putString(
            K_IQAMA_BY_PRAYER,
            n.iqamaByPrayer.entries.sortedBy { it.key }
                .joinToString(",") { "${it.key}:${it.value}" },
        )
        e.putBoolean(K_COUNTDOWN, n.alwaysOnCountdown)
        e.putBoolean("vibrate", n.vibrate)
        e.putBoolean("fsi", n.fullScreenAlarm)
        e.putInt("quiet_from", n.quietFromMinute)
        e.putInt("quiet_to", n.quietToMinute)
        e.apply()
    }
}
