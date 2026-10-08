package com.lunaru.controlfinanciero.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PhoneTest {

    @Test
    fun `blank input returns empty string`() {
        assertEquals("", Phone.normalizeEcuadorPhone(""))
        assertEquals("", Phone.normalizeEcuadorPhone("   "))
        assertEquals("", Phone.normalizeEcuadorPhone("+++"))
    }

    @Test
    fun `local format with leading zero is normalized`() {
        assertEquals("+593981234567", Phone.normalizeEcuadorPhone("0981234567"))
    }

    @Test
    fun `national format without leading zero is normalized`() {
        assertEquals("+593981234567", Phone.normalizeEcuadorPhone("981234567"))
    }

    @Test
    fun `full international format is preserved`() {
        assertEquals("+593981234567", Phone.normalizeEcuadorPhone("593981234567"))
    }

    @Test
    fun `formatting characters are stripped`() {
        assertEquals("+593981234567", Phone.normalizeEcuadorPhone("+593 981 234 567"))
        assertEquals("+593981234567", Phone.normalizeEcuadorPhone("(098) 123-4567"))
    }

    @Test
    fun `too short input is invalid`() {
        assertNull(Phone.normalizeEcuadorPhone("12345"))
        assertNull(Phone.normalizeEcuadorPhone("1234567"))
    }

    @Test
    fun `other international numbers with enough digits are accepted with plus`() {
        // Not Ecuadorian, but long enough to be a plausible international number.
        assertEquals("+14155552671", Phone.normalizeEcuadorPhone("14155552671"))
    }
}
