package com.lunaru.controlfinanciero.notification

import com.lunaru.controlfinanciero.data.SaaSConfig
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.util.Calendar

/**
 * Tests for the pure scheduling math in [NotificationScheduler]. These run on the
 * JVM with `isReturnDefaultValues = true`, so the `android.util.Log` calls on the
 * error paths are stubbed out rather than crashing.
 */
class NotificationSchedulerTest {

    // --- parseHourMinute ---

    @Test
    fun `parses 24h time`() {
        assertEquals(14 to 30, NotificationScheduler.parseHourMinute("14:30"))
        assertEquals(0 to 5, NotificationScheduler.parseHourMinute("00:05"))
        assertEquals(23 to 59, NotificationScheduler.parseHourMinute("23:59"))
    }

    @Test
    fun `parses 12h AM time`() {
        assertEquals(9 to 30, NotificationScheduler.parseHourMinute("09:30 AM"))
        // 12 AM is midnight, not noon.
        assertEquals(0 to 0, NotificationScheduler.parseHourMinute("12:00 AM"))
    }

    @Test
    fun `parses 12h PM time`() {
        assertEquals(14 to 15, NotificationScheduler.parseHourMinute("02:15 PM"))
        // 12 PM stays at 12.
        assertEquals(12 to 0, NotificationScheduler.parseHourMinute("12:00 PM"))
        assertEquals(23 to 45, NotificationScheduler.parseHourMinute("11:45 PM"))
    }

    @Test
    fun `rejects out of range 24h time`() {
        assertNull(NotificationScheduler.parseHourMinute("24:00"))
        assertNull(NotificationScheduler.parseHourMinute("12:60"))
        assertNull(NotificationScheduler.parseHourMinute("-1:00"))
    }

    @Test
    fun `rejects out of range 12h time`() {
        assertNull(NotificationScheduler.parseHourMinute("13:00 PM"))
        assertNull(NotificationScheduler.parseHourMinute("00:30 AM"))
        assertNull(NotificationScheduler.parseHourMinute("09:75 AM"))
    }

    @Test
    fun `rejects malformed input`() {
        assertNull(NotificationScheduler.parseHourMinute(""))
        assertNull(NotificationScheduler.parseHourMinute("abc"))
        assertNull(NotificationScheduler.parseHourMinute("09h30"))
    }

    // --- parseCitaDateTime ---

    @Test
    fun `parses a valid date and time to epoch millis`() {
        val millis = NotificationScheduler.parseCitaDateTime("2026-07-15", "14:30")
        val cal = Calendar.getInstance().apply { timeInMillis = millis!! }
        assertEquals(2026, cal[Calendar.YEAR])
        assertEquals(Calendar.JULY, cal[Calendar.MONTH])
        assertEquals(15, cal[Calendar.DAY_OF_MONTH])
        assertEquals(14, cal[Calendar.HOUR_OF_DAY])
        assertEquals(30, cal[Calendar.MINUTE])
    }

    @Test
    fun `returns null on invalid date`() {
        assertNull(NotificationScheduler.parseCitaDateTime("not-a-date", "14:30"))
        assertNull(NotificationScheduler.parseCitaDateTime("2026-07-15", "99:99"))
    }

    // --- calculateNotificationTime ---

    @Test
    fun `appointment before cut-off notifies the night before`() {
        val config = SaaSConfig(corteHour = 11, nightNotifyHour = 19, hoursAhead = 2)
        // 8:00 is before the 11:00 cut-off -> notify previous day at 19:00.
        val result = NotificationScheduler.calculateNotificationTime("2026-07-15", "08:00", config)
        val cal = Calendar.getInstance().apply { timeInMillis = result }

        assertEquals(14, cal[Calendar.DAY_OF_MONTH])
        assertEquals(19, cal[Calendar.HOUR_OF_DAY])
        assertEquals(0, cal[Calendar.MINUTE])
    }

    @Test
    fun `appointment at or after cut-off notifies hoursAhead before`() {
        val config = SaaSConfig(corteHour = 11, nightNotifyHour = 19, hoursAhead = 2)
        // 14:30 is after the cut-off -> notify 2 hours earlier (12:30 same day).
        val result = NotificationScheduler.calculateNotificationTime("2026-07-15", "14:30", config)
        val cal = Calendar.getInstance().apply { timeInMillis = result }

        assertEquals(15, cal[Calendar.DAY_OF_MONTH])
        assertEquals(12, cal[Calendar.HOUR_OF_DAY])
        assertEquals(30, cal[Calendar.MINUTE])
    }

    @Test
    fun `invalid input falls back to one hour in the future`() {
        val config = SaaSConfig(corteHour = 11, nightNotifyHour = 19, hoursAhead = 2)
        val before = System.currentTimeMillis()
        val result = NotificationScheduler.calculateNotificationTime("bad", "bad", config)
        val after = System.currentTimeMillis()

        // Fallback is ~1h ahead; allow a small window for test execution time.
        assert(result >= before + 3_600_000 - 5_000) { "expected ~1h in the future, was $result" }
        assert(result <= after + 3_600_000 + 5_000) { "expected ~1h in the future, was $result" }
    }
}
