package app.miqat.core

/**
 * SUN-TRACK GEOMETRY — pure, RTL-explicit, unit-tested.
 *
 * The trough is read from RIGHT to LEFT: Fajr sits at the right end (0%) and
 * Isha at the left end (100%). That is the opposite of an LTR chart, and the
 * reason the UI computes an absolute x instead of using `padding(end = …)` —
 * in RTL, `end` is the LEFT edge, so padding-end moves a disc the wrong way.
 *
 * Between Isha and Fajr the sun is below the horizon. The moon takes its place
 * and travels the NIGHT's own span (Isha → next Fajr), not a clamp onto Fajr:
 * at 03:00 the moon must be somewhere in the middle of the night, not parked
 * at the dawn end.
 */
object SunTrack {

    private fun wrap(m: Int): Int = ((m % 1440) + 1440) % 1440

    /** Is the luminary below the horizon at this minute? */
    fun isNight(nowMinute: Int, fajr: Int, isha: Int): Boolean {
        val n = wrap(nowMinute)
        return n >= wrap(isha) || n < wrap(fajr)
    }

    /** 0 at Fajr, 1 at Isha; before/after is clamped to the ends. */
    fun fractionOfDay(nowMinute: Int, fajr: Int, isha: Int): Float {
        val f = wrap(fajr)
        var i = wrap(isha)
        if (i <= f) i += 1440
        var n = wrap(nowMinute)
        if (n < f) n += 1440
        return ((n - f).toFloat() / (i - f).toFloat()).coerceIn(0f, 1f)
    }

    /** 0 at Isha, 1 at the NEXT Fajr; wraps midnight. */
    fun fractionOfNight(nowMinute: Int, isha: Int, fajr: Int): Float {
        val i = wrap(isha)
        val nextFajr = wrap(fajr) + 1440
        var n = wrap(nowMinute)
        if (n < i) n += 1440
        return ((n - i).toFloat() / (nextFajr - i).toFloat()).coerceIn(0f, 1f)
    }

    /**
     * Right-origin position for the marker: 0 = the right edge (Fajr),
     * 1 = the left edge (Isha). The disc's x is `width * (1 - position)`.
     */
    fun positionFromRight(nowMinute: Int, fajr: Int, isha: Int): Float =
        if (isNight(nowMinute, fajr, isha)) {
            1f - fractionOfNight(nowMinute, isha, fajr)
        } else {
            fractionOfDay(nowMinute, fajr, isha)
        }

    /** The six ticks' right-origin positions, in prayer order. */
    fun tickPositions(minutes: List<Int>, fajr: Int, isha: Int): List<Float> =
        minutes.map { m ->
            val f = wrap(fajr)
            var i = wrap(isha)
            if (i <= f) i += 1440
            var x = wrap(m)
            if (x < f) x += 1440
            ((x - f).toFloat() / (i - f).toFloat()).coerceIn(0f, 1f)
        }
}
