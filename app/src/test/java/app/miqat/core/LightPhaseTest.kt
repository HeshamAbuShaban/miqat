package app.miqat.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The five required cases, the half-open boundaries, the midnight wrap, a
 * shifted day, and a missing polar bound. If any of these regress, every
 * shadow in the app points the wrong way.
 */
class LightPhaseTest {

    // Cairo, 24 Jumada al-Ula: 04:59 / 06:31 / 14:36 / 16:55 / 18:17.
    private val fajr = 299
    private val sunrise = 391
    private val asr = 876
    private val maghrib = 1015
    private val isha = 1097

    private fun phase(now: Int) = LightPhaseRules.of(now, fajr, sunrise, asr, maghrib, isha)

    @Test fun `0530 between fajr and sunrise is FAJR`() =
        assertEquals(LightPhase.FAJR, phase(330))

    @Test fun `0900 in the day is DHUHR`() =
        assertEquals(LightPhase.DHUHR, phase(540))

    @Test fun `1500 after asr is ASR`() =
        assertEquals(LightPhase.ASR, phase(900))

    @Test fun `1720 after maghrib is MAGHRIB`() =
        assertEquals(LightPhase.MAGHRIB, phase(1040))

    @Test fun `2200 is ISHA`() =
        assertEquals(LightPhase.ISHA, phase(1320))

    @Test fun `0400 in isha tail before dawn is ISHA`() =
        assertEquals(LightPhase.ISHA, phase(240))

    @Test fun `boundaries belong to the window that opens there`() {
        assertEquals(LightPhase.FAJR, phase(fajr))
        assertEquals(LightPhase.DHUHR, phase(sunrise))
        assertEquals(LightPhase.ASR, phase(asr))
        assertEquals(LightPhase.MAGHRIB, phase(maghrib))
        assertEquals(LightPhase.ISHA, phase(isha))
    }

    @Test fun `midnight wraps inside ISHA`() {
        assertEquals(LightPhase.ISHA, phase(1439))
        assertEquals(LightPhase.ISHA, phase(0))
        assertEquals(LightPhase.ISHA, LightPhaseRules.of(-60, fajr, sunrise, asr, maghrib, isha))
    }

    @Test fun `the phase follows the day times not the clock alone`() {
        // A DST-shifted day: every appointment moved an hour earlier. 18:00
        // is Maghrib's window on the reference day but Isha on the shifted one.
        assertEquals(LightPhase.MAGHRIB, phase(1080))
        assertEquals(
            LightPhase.ISHA,
            LightPhaseRules.of(1080, 239, 331, 816, 955, 1037),
        )
    }

    @Test fun `a missing polar bound degrades to neutral ISHA`() {
        assertEquals(LightPhase.ISHA, LightPhaseRules.of(900, fajr, sunrise, asr, maghrib, null))
        assertEquals(LightPhase.ISHA, LightPhaseRules.of(900, null, sunrise, asr, maghrib, isha))
        assertEquals(LightPhase.ISHA, LightPhaseRules.of(900, fajr, sunrise, asr, maghrib, 1500))
    }

    @Test fun `the offsets really rotate`() {
        assertTrue(LightPhase.FAJR.fallsLeft)
        assertEquals(0f, LightPhase.DHUHR.lx)
        assertTrue(LightPhase.MAGHRIB.lx > 0f && LightPhase.MAGHRIB.ly > 0f)
        assertTrue(LightPhase.ASR.lx > 0f && LightPhase.ASR.ly > 0f)
        assertEquals(4f, LightPhase.ISHA.ly)
    }
}
