package app.miqat.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** The words the notifications print: one correct benefit, five true times. */
class NotificationContentTest {

    private val minutes = listOf(5 * 60 + 12, 12 * 60 + 24, 15 * 60 + 24, 18 * 60 + 5, 19 * 60 + 34)

    private fun card(
        nextIndex: Int = 3,
        iqamaNext: Int? = null,
        daySeed: Int = 0,
    ) = TimesCardText.build(
        cityName = "مكة المكرمة",
        prayerMinutes = minutes,
        nextIndex = nextIndex,
        nextInMinutes = 72,
        iqamaNextMinute = iqamaNext,
        arabicIndic = true,
        use12h = false,
        daySeed = daySeed,
    )

    @Test fun `every adhan and iqama benefit carries its source`() {
        for (i in 0..5) {
            val b = NotificationBenefits.forAdhan(i)
            assertTrue(b.text.isNotBlank())
            assertTrue(b.source.isNotBlank())
            assertTrue(b.line.contains(b.source))
        }
        assertTrue(NotificationBenefits.forIqama().source.isNotBlank())
        assertTrue(NotificationBenefits.forWaiting().source.isNotBlank())
    }

    @Test fun `the adhan benefit is chosen per prayer`() {
        assertEquals(NotificationBenefits.forAdhan(0), NotificationBenefits.forAdhan(0))
        assertTrue(NotificationBenefits.forAdhan(0).text.contains("ركعتا الفجر"))
        assertTrue(NotificationBenefits.forAdhan(3).text.contains("البردين"))
        assertTrue(NotificationBenefits.forAdhan(5).text.contains("العشاء"))
    }

    @Test fun `the card lists the five prayers in order and marks only the next`() {
        val d = card(nextIndex = 3)
        val prayers = TimesCardText.PRAYERS.map { name -> d.lines.count { it.startsWith("$name ") } }
        assertTrue(prayers.all { it == 1 })
        assertEquals(1, d.lines.count { it.contains("— التالية") })
        assertTrue(d.lines[2].contains("العصر") && d.lines[2].contains("— التالية"))
        assertEquals(6, d.lines.size) // five prayers + one benefit, no iqama line yet
        assertEquals(d.benefit, NotificationBenefits.forTimes(3, 0))
        assertEquals(d.benefit.line, d.lines.last())
    }

    @Test fun `the summary names the next prayer and what is left`() {
        val d = card(nextIndex = 4)
        assertTrue(d.title.contains("مكة المكرمة"))
        assertTrue(d.summary.contains("المغرب"))
        assertTrue(d.summary.contains("١:١٢")) // 72 minutes → h:mm
        assertTrue(d.benefit.text.isNotBlank())
    }

    @Test fun `an iqama adds exactly one line and never an empty one`() {
        val withIqama = card(nextIndex = 3, iqamaNext = 15 * 60 + 40)
        assertEquals(7, withIqama.lines.size) // five prayers + iqama + one benefit
        assertTrue(withIqama.lines.any { it.startsWith("إقامة العصر") })
        assertFalse(withIqama.lines.any { it.isBlank() })
    }

    @Test fun `an unknown next prayer still gives all five times and a benefit`() {
        val d = card(nextIndex = -1)
        assertEquals(6, d.lines.size)
        assertFalse(d.lines.any { it.contains("— التالية") })
        assertTrue(d.benefit.source.isNotBlank())
    }

    @Test fun `the daily line rotates and changes across days`() {
        val a = NotificationBenefits.forTimes(2, 0)
        val b = NotificationBenefits.forTimes(2, 1)
        assertTrue(a != b || NotificationBenefits.forTimes(2, 2) != a)
    }
}
