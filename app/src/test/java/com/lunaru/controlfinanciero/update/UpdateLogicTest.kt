package com.lunaru.controlfinanciero.update

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class UpdateLogicTest {

    @Test
    fun `parseVersionCode accepts plain numeric tags`() {
        assertEquals(1, parseVersionCode("1"))
        assertEquals(42, parseVersionCode("42"))
    }

    @Test
    fun `parseVersionCode strips a leading v and trims`() {
        assertEquals(3, parseVersionCode("v3"))
        assertEquals(3, parseVersionCode("V3"))
        assertEquals(7, parseVersionCode("  7 "))
    }

    @Test
    fun `parseVersionCode rejects non numeric tags`() {
        assertNull(parseVersionCode(null))
        assertNull(parseVersionCode(""))
        assertNull(parseVersionCode("release"))
        assertNull(parseVersionCode("1.0.3"))
    }

    @Test
    fun `shouldBlock is true only while the update must be forced`() {
        val blocking = setOf(
            UpdatePhase.AVAILABLE,
            UpdatePhase.DOWNLOADING,
            UpdatePhase.AWAITING_PERMISSION,
            UpdatePhase.INSTALLING,
            UpdatePhase.ERROR,
        )
        val nonBlocking = setOf(UpdatePhase.IDLE, UpdatePhase.CHECKING)

        blocking.forEach { phase ->
            assertTrue("$phase should block", UpdateUiState(phase = phase).shouldBlock)
        }
        nonBlocking.forEach { phase ->
            assertFalse("$phase should not block", UpdateUiState(phase = phase).shouldBlock)
        }
    }
}
