package com.lunaru.controlfinanciero.ui.theme

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AppAccentTest {

    @Test
    fun `unknown or blank keys fall back to emerald`() {
        assertEquals(AppAccent.EMERALD, AppAccent.fromKey(null))
        assertEquals(AppAccent.EMERALD, AppAccent.fromKey(""))
        assertEquals(AppAccent.EMERALD, AppAccent.fromKey("NO_EXISTE"))
    }

    @Test
    fun `keys are stable and case insensitive`() {
        AppAccent.entries.forEach { accent ->
            assertEquals(accent, AppAccent.fromKey(accent.key))
            assertEquals(accent, AppAccent.fromKey("  ${accent.key.lowercase()}  "))
        }
    }

    @Test
    fun `all accents have unique keys and swatches`() {
        val keys = AppAccent.entries.map { it.key }
        assertEquals(keys.size, keys.toSet().size)

        val swatches = AppAccent.entries.map { it.swatch.value }
        assertEquals(swatches.size, swatches.toSet().size)
    }

    @Test
    fun `light and dark primary colors are defined for every accent`() {
        AppAccent.entries.forEach { accent ->
            assertNotEquals(0UL, accent.lightPrimary.value)
            assertNotEquals(0UL, accent.darkPrimary.value)
            assertTrue(accent.label.isNotBlank())
            assertTrue(accent.hint.isNotBlank())
        }
    }
}
