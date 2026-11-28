package app.miqat.core

import kotlin.math.hypot

/**
 * The arithmetic behind a soft neumorphic rim, kept out of Compose so it can
 * be proven. A rim is a single linear-gradient stroke around a shape: dark at
 * the down-light edge, highlight at the up-light edge, transparent between.
 */
object NeumorphMetrics {

    /** A unit vector from the lit edge toward the shadowed edge. */
    fun direction(lx: Float, ly: Float): Pair<Float, Float> {
        val len = hypot(lx, ly)
        if (len <= 0f) return 0f to 1f
        return lx / len to ly / len
    }

    /** Soft falloff: 1 at the shape, 0 at the outer edge, never negative. */
    fun falloff(t: Float): Float {
        val x = t.coerceIn(0f, 1f)
        return (1f - x) * (1f - x)
    }

    /**
     * The gradient's five stops. The band is compressed toward the ends so a
     * thin rim outside a shape still catches the full shadow/highlight.
     */
    val stops: List<Float> = listOf(0f, 0.22f, 0.50f, 0.80f, 1f)
}
