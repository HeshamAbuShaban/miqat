package app.miqat.core

/** Everything the «مواقيت اليوم» card prints. Pure data — testable off-device. */
data class TimesCardData(
    val title: String,
    /** The collapsed line: next prayer, its clock and what is left. */
    val summary: String,
    /** The expanded body: the five prayers, the iqama if set, then one benefit. */
    val lines: List<String>,
    val benefit: Benefit,
)

/**
 * The text of the all-times notification. It answers one question — «what are
 * today's five prayers?» — without opening the app: five lines in order, the
 * next one marked, the next iqama if the user set one, and ONE benefit line.
 */
object TimesCardText {

    /** The five prayers only — sunrise is a mark on the sky, not a prayer. */
    val PRAYERS: List<String> = listOf("الفجر", "الظهر", "العصر", "المغرب", "العشاء")

    /** Their indexes in [Prayers.NAMES] / [Prayers.KEYS]. */
    val INDEXES: List<Int> = listOf(0, 2, 3, 4, 5)

    fun build(
        cityName: String,
        prayerMinutes: List<Int>,
        nextIndex: Int,
        nextInMinutes: Int,
        iqamaNextMinute: Int?,
        arabicIndic: Boolean,
        use12h: Boolean,
        daySeed: Int,
    ): TimesCardData {
        val nextPos = INDEXES.indexOf(nextIndex)
        val nextName = if (nextPos >= 0) PRAYERS[nextPos] else null
        val nextClock = if (nextPos >= 0) {
            NumFmt.hhmm(prayerMinutes.getOrElse(nextPos) { 0 }, arabicIndic, use12h)
        } else null

        val lines = ArrayList<String>(8)
        PRAYERS.forEachIndexed { pos, name ->
            val clock = NumFmt.hhmm(prayerMinutes.getOrElse(pos) { 0 }, arabicIndic, use12h)
            lines += if (pos == nextPos) "$name $clock — التالية" else "$name $clock"
        }
        if (nextPos >= 0 && iqamaNextMinute != null) {
            lines += "إقامة $nextName ${NumFmt.hhmm(iqamaNextMinute, arabicIndic, use12h)}"
        }
        val benefit = NotificationBenefits.forTimes(nextIndex, daySeed)
        lines += benefit.line

        val summary = if (nextName != null && nextClock != null) {
            "التالي: $nextName $nextClock · بعد ${NumFmt.duration(nextInMinutes, arabicIndic)}"
        } else {
            "مواقيت الصلاة الخمس"
        }
        return TimesCardData("مواقيت اليوم — $cityName", summary, lines, benefit)
    }
}
