package com.lunaru.controlfinanciero.util

import org.junit.Assert.assertEquals
import org.junit.Test

class DurationFormatTest {

    @Test
    fun `splits minutes into hours and rest`() {
        assertEquals(1 to 30, DurationFormat.split(90))
        assertEquals(1 to 0, DurationFormat.split(60))
        assertEquals(0 to 45, DurationFormat.split(45))
        assertEquals(0 to 0, DurationFormat.split(0))
        assertEquals(2 to 15, DurationFormat.split(135))
    }

    @Test
    fun `combines hours and minutes`() {
        assertEquals(90, DurationFormat.combine(1, 30))
        assertEquals(120, DurationFormat.combine(2, 0))
        assertEquals(45, DurationFormat.combine(0, 45))
        assertEquals(0, DurationFormat.combine(0, 0))
    }

    @Test
    fun `keeps the 24 hour cap`() {
        assertEquals(1440, DurationFormat.combine(24, 0))
        assertEquals(1440, DurationFormat.combine(25, 30))
    }

    @Test
    fun `formats durations for humans`() {
        assertEquals("1 h 30m", DurationFormat.format(90))
        assertEquals("1 h", DurationFormat.format(60))
        assertEquals("45 min", DurationFormat.format(45))
        assertEquals("0 min", DurationFormat.format(0))
        assertEquals("2 h 5m", DurationFormat.format(125))
    }
}
