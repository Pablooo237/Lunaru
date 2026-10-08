package com.lunaru.controlfinanciero.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar

class MonthKeyTest {

    private fun millisAt(year: Int, monthIndex: Int, day: Int, hour: Int = 12): Long =
        Calendar.getInstance().apply {
            set(year, monthIndex, day, hour, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis

    @Test
    fun `of formats timestamp as yyyy-MM`() {
        // Calendar months are 0-indexed, so 6 == July.
        assertEquals("2026-07", MonthKey.of(millisAt(2026, 6, 15)))
        assertEquals("2026-12", MonthKey.of(millisAt(2026, 11, 1)))
        assertEquals("2026-01", MonthKey.of(millisAt(2026, 0, 31)))
    }

    @Test
    fun `matches only the same month`() {
        val july = millisAt(2026, 6, 10)
        assertTrue(MonthKey.matches(july, "2026-07"))
        assertFalse(MonthKey.matches(july, "2026-06"))
        assertFalse(MonthKey.matches(july, "2026-08"))
    }

    @Test
    fun `matches across day boundaries within the month`() {
        val month = "2026-02"
        assertTrue(MonthKey.matches(millisAt(2026, 1, 1, 0), month))
        assertTrue(MonthKey.matches(millisAt(2026, 1, 28, 23), month))
    }

    @Test
    fun `current matches today's timestamp`() {
        val now = System.currentTimeMillis()
        assertEquals(MonthKey.of(now), MonthKey.current())
    }

    @Test
    fun `of is stable for every hour of the same day`() {
        val day = millisAt(2026, 6, 15, 0)
        val key = MonthKey.of(day)
        for (hour in 0..23) {
            assertEquals(key, MonthKey.of(millisAt(2026, 6, 15, hour)))
        }
    }
}
