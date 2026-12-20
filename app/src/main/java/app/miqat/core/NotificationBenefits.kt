package app.miqat.core

/**
 * One short benefit and where it comes from. Every text printed in a
 * notification carries its verified reference next to it — nothing ships
 * uncited, and a notification carries ONE line, never a stack of them.
 */
data class Benefit(val text: String, val source: String) {
    /** «النص» — المصدر */
    val line: String get() = "«$text» — $source"
}

/**
 * The curated benefits for the adhan, the iqama and the all-times card.
 *
 * Each one is short, authentic, and fits the moment the notification arrives:
 * what to say when the mu'adhdhin calls, what to do at the iqama, and one
 * line for the day that changes with the next prayer and the date.
 */
object NotificationBenefits {

    private val FAJR = Benefit("ركعتا الفجر خير من الدنيا وما فيها", "صحيح مسلم ٧٢٥")
    private val DHUHR = Benefit(
        "من صلى قبل الظهر أربعًا وبعدها أربعًا حرّمه الله على النار", "جامع الترمذي ٤٢٧",
    )
    private val ASR = Benefit("من صلى البردين دخل الجنة", "صحيح البخاري ٥٧٤")
    private val ADHAN_REPLY = Benefit(
        "إذا سمعتم المؤذن فقولوا مثل ما يقول، ثم صلّوا عليّ", "صحيح مسلم ٣٨٤",
    )
    private val ISHA = Benefit(
        "من صلى العشاء في جماعة فكأنما قام نصف الليل", "صحيح مسلم ٦٥٦",
    )
    private val STRAIGHTEN = Benefit(
        "سووا صفوفكم فإن تسوية الصف من تمام الصلاة", "صحيح البخاري ٧٢٣",
    )
    private val BETWEEN = Benefit("الدعاء لا يرد بين الأذان والإقامة", "جامع الترمذي ٢١٢")
    private val ADHAN_DUA = Benefit(
        "اللهم رب هذه الدعوة التامة والصلاة القائمة آت محمدًا الوسيلة والفضيلة",
        "صحيح البخاري ٦١٤",
    )
    private val ON_TIME = Benefit("إن الصلاة كانت على المؤمنين كتابًا موقوتًا", "سورة النساء ١٠٣")
    private val GUARD = Benefit("حافظوا على الصلوات والصلاة الوسطى", "سورة البقرة ٢٣٨")
    private val TWO_RAKA = Benefit("بين كل أذانين صلاة", "صحيح البخاري ٦٢٧")

    /** The one benefit that fits the adhan of this prayer (index 0..5). */
    fun forAdhan(prayerIndex: Int): Benefit = when (prayerIndex) {
        0 -> FAJR
        2 -> DHUHR
        3 -> ASR
        5 -> ISHA
        else -> ADHAN_REPLY
    }

    /** At the iqama: an act that fits the standing row. */
    fun forIqama(): Benefit = STRAIGHTEN

    /** While waiting between the adhan and the iqama. */
    fun forWaiting(): Benefit = BETWEEN

    private val ROTATION = listOf(ADHAN_DUA, ON_TIME, GUARD, TWO_RAKA, BETWEEN, ADHAN_REPLY)

    /**
     * The card's single line: tied to the next prayer when one has its own
     * benefit, otherwise one of the day's rotation — so it changes daily and
     * never crowds the five times.
     */
    fun forTimes(nextIndex: Int, daySeed: Int): Benefit = when (nextIndex) {
        0 -> FAJR
        3 -> ASR
        else -> ROTATION[Math.floorMod(daySeed, ROTATION.size)]
    }
}
