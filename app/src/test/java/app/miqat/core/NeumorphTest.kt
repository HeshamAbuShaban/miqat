package app.miqat.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** The rim arithmetic stays cheap and well-behaved at every angle. */
class NeumorphTest {

    @Test fun `direction is unit length and points down-light`() {
        val (x, y) = NeumorphMetrics.direction(-4f, 4f)
        assertEquals(-0.7071f, x, 0.001f)
        assertEquals(0.7071f, y, 0.001f)
        assertEquals(1f, kotlin.math.hypot(x, y), 0.0001f)
        assertEquals(0f to 1f, NeumorphMetrics.direction(0f, 0f))
    }

    @Test fun `falloff is monotonic, bounded and ends at the shape edge`() {
        assertEquals(1f, NeumorphMetrics.falloff(0f), 0.0001f)
        assertEquals(0f, NeumorphMetrics.falloff(1f), 0.0001f)
        val ramp = (0..10).map { NeumorphMetrics.falloff(it / 10f) }
        assertTrue(ramp.zipWithNext().all { (a, b) -> a >= b })
        assertTrue(ramp.all { it in 0f..1f })
        assertEquals(0.25f, NeumorphMetrics.falloff(0.5f), 0.0001f)
    }
}
