package app.miqat.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** The trough is read right-to-left; the night has its own span. */
class SunTrackTest {

    private val fajr = 299   // 04:59
    private val isha = 1097  // 18:17

    @Test fun `day position is right at fajr and left at isha`() {
        assertEquals(0f, SunTrack.positionFromRight(fajr, fajr, isha), 0.0001f)
        assertEquals(1f, SunTrack.positionFromRight(isha, fajr, isha), 0.0001f)
        assertEquals(0.5f, SunTrack.positionFromRight((fajr + isha) / 2, fajr, isha), 0.0001f)
    }

    @Test fun `night is detected across midnight`() {
        assertTrue(SunTrack.isNight(240, fajr, isha))   // 04:00
        assertTrue(SunTrack.isNight(1439, fajr, isha))  // 23:59
        assertTrue(!SunTrack.isNight(330, fajr, isha))  // 05:30
    }

    @Test fun `the moon travels the night instead of clamping to fajr`() {
        // 03:00 is 523 of the 642 minutes from Isha to the next Fajr; as a
        // right-origin position that is 0.185 — inside the trough, near dawn.
        val atThree = SunTrack.positionFromRight(180, fajr, isha)
        assertEquals(1f - 523f / 642f, atThree, 0.0001f)
        assertTrue(atThree in 0.05f..0.30f)
        assertEquals(1f, SunTrack.positionFromRight(isha, fajr, isha), 0.0001f)
        assertEquals(0f, SunTrack.positionFromRight(fajr - 1, fajr, isha), 0.01f)
    }

    @Test fun `the six ticks stay ordered from fajr at the right to isha at the left`() {
        val ticks = SunTrack.tickPositions(
            listOf(299, 391, 714, 852, 976, isha), fajr, isha,
        )
        assertEquals(0f, ticks.first(), 0.0001f)
        assertEquals(1f, ticks.last(), 0.0001f)
        assertTrue(ticks.zipWithNext().all { (a, b) -> a < b })
    }
}
