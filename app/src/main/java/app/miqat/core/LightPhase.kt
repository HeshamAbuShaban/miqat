package app.miqat.core

/**
 * THE ROTATING LIGHT SOURCE — a fact about the hour, not a theme.
 *
 * The neumorphic surface has one light source. It moves with the sun through
 * five states, so a raised or recessed edge falls in the direction the light
 * actually comes from at that moment. `lx`/`ly` are the CSS-variable
 * equivalents from docs/mockups/neumorphism.html §LIGHT ROTATION STRIP:
 *
 *   phase    lx   ly   light from
 *   FAJR     -4    4   the right (the east, in an RTL screen)
 *   DHUHR     0    5   directly above
 *   ASR       3    4   the left
 *   MAGHRIB   4    3   the left, stronger
 *   ISHA      0    4   above, neutral
 *
 * The direction is PHYSICAL, so it must never be mirrored with the layout
 * direction: Arabic text flips at RTL, the sun does not.
 *
 * The signature is deliberately time-based, not slot-based. A slot cannot
 * express "04:00 is still Isha's tail" or a DST-shifted day — and the five
 * required cases are clock times. Pure and unit-testable; no Android here.
 */
enum class LightPhase(val lx: Float, val ly: Float, val labelAr: String) {
    FAJR(-4f, 4f, "الفجر"),
    DHUHR(0f, 5f, "الظهر"),
    ASR(3f, 4f, "العصر"),
    MAGHRIB(4f, 3f, "المغرب"),
    ISHA(0f, 4f, "العشاء"),
    ;

    /** True when the shadow falls left (the sun rose on the RTL right). */
    val fallsLeft: Boolean get() = lx < 0f
}

object LightPhaseRules {

    /**
     * The phase for a wall-clock minute and the day's REAL appointment
     * minutes. A null bound means the calculation produced no time (a polar
     * day, for instance): degrade to ISHA, the neutral light, never throw.
     *
     * Windows are half-open and inclusive at their start: at 04:59 the light
     * is Fajr's, at 06:31 it is Dhuhr's. The night wraps midnight, so 00:30
     * and 23:30 are both ISHA.
     */
    fun of(
        nowMinute: Int,
        fajr: Int?,
        sunrise: Int?,
        asr: Int?,
        maghrib: Int?,
        isha: Int?,
    ): LightPhase {
        val bounds = listOf(fajr, sunrise, asr, maghrib, isha)
        if (bounds.any { it == null || it !in 0 until 1440 }) return LightPhase.ISHA
        val f = fajr!!
        val s = sunrise!!
        val a = asr!!
        val m = maghrib!!
        val i = isha!!
        // A monotonic day is the precondition for every half-open window.
        if (!(f < s && s < a && a < m && m < i)) return LightPhase.ISHA
        val now = ((nowMinute % 1440) + 1440) % 1440
        return when {
            now >= f && now < s -> LightPhase.FAJR
            now >= s && now < a -> LightPhase.DHUHR
            now >= a && now < m -> LightPhase.ASR
            now >= m && now < i -> LightPhase.MAGHRIB
            else -> LightPhase.ISHA
        }
    }
}
