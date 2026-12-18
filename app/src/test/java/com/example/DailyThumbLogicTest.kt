package com.example

import com.example.data.Weekday
import com.example.scheduler.ScheduleCalculator
import com.example.whatsapp.WhatsAppIntents
import java.util.Calendar
import java.util.TimeZone
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DailyThumbLogicTest {

    private val utc: TimeZone = TimeZone.getTimeZone("UTC")

    private fun calAt(year: Int, month: Int, day: Int, hour: Int, minute: Int): Long {
        return Calendar.getInstance(utc).apply {
            set(year, month, day, hour, minute, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
    }

    @Test
    fun `default enabled days has Mon to Sat on and Sunday off`() {
        val defaults = Weekday.DEFAULT_ENABLED
        assertTrue(Weekday.MON in defaults)
        assertTrue(Weekday.TUE in defaults)
        assertTrue(Weekday.WED in defaults)
        assertTrue(Weekday.THU in defaults)
        assertTrue(Weekday.FRI in defaults)
        assertTrue(Weekday.SAT in defaults)
        assertFalse(Weekday.SUN in defaults)
    }

    @Test
    fun `saturday after 20_00 skips sunday and schedules monday`() {
        // 2026-12-19 is a Saturday
        val satNight = calAt(2026, Calendar.DECEMBER, 19, 20, 5)
        val next =
            ScheduleCalculator.calculateNextTriggerMillis(
                nowMillis = satNight,
                hour = 20,
                minute = 0,
                enabledDays = Weekday.DEFAULT_ENABLED,
                timeZone = utc,
            )

        assertNotNull(next)
        val resultCal = Calendar.getInstance(utc).apply { timeInMillis = next!! }
        assertEquals(Calendar.MONDAY, resultCal.get(Calendar.DAY_OF_WEEK))
        assertEquals(21, resultCal.get(Calendar.DAY_OF_MONTH))
        assertEquals(20, resultCal.get(Calendar.HOUR_OF_DAY))
        assertEquals(0, resultCal.get(Calendar.MINUTE))
    }

    @Test
    fun `friday before 20_00 schedules friday same day`() {
        // 2026-12-18 is a Friday
        val friMorning = calAt(2026, Calendar.DECEMBER, 18, 9, 0)
        val next =
            ScheduleCalculator.calculateNextTriggerMillis(
                nowMillis = friMorning,
                hour = 20,
                minute = 0,
                enabledDays = Weekday.DEFAULT_ENABLED,
                timeZone = utc,
            )

        assertNotNull(next)
        val resultCal = Calendar.getInstance(utc).apply { timeInMillis = next!! }
        assertEquals(Calendar.FRIDAY, resultCal.get(Calendar.DAY_OF_WEEK))
        assertEquals(18, resultCal.get(Calendar.DAY_OF_MONTH))
        assertEquals(20, resultCal.get(Calendar.HOUR_OF_DAY))
        assertEquals(0, resultCal.get(Calendar.MINUTE))
    }

    @Test
    fun `empty enabled days returns null`() {
        val now = calAt(2026, Calendar.DECEMBER, 18, 9, 0)
        val next =
            ScheduleCalculator.calculateNextTriggerMillis(
                nowMillis = now,
                hour = 20,
                minute = 0,
                enabledDays = emptySet(),
                timeZone = utc,
            )
        assertNull(next)
    }

    @Test
    fun `whatsapp url encodes thumbs up and sanitizes number`() {
        val url = WhatsAppIntents.buildWhatsAppUrlString("+91 98765-43210", "👍")
        assertEquals("https://wa.me/919876543210?text=%F0%9F%91%8D", url)
    }

    @Test
    fun `whatsapp url encodes spaces as percent 20`() {
        val url = WhatsAppIntents.buildWhatsAppUrlString("919876543210", "Good morning 👍")
        assertEquals("https://wa.me/919876543210?text=Good%20morning%20%F0%9F%91%8D", url)
    }
}
