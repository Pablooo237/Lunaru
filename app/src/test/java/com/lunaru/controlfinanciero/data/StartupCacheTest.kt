package com.lunaru.controlfinanciero.data

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import java.util.Date
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class StartupCacheTest {

    private val context: Context = ApplicationProvider.getApplicationContext()

    @Test
    fun `roles are stored per user`() {
        val cache = StartupCache(context)
        cache.saveRole("uid-owner", isAdmin = false)
        cache.saveRole("uid-admin", isAdmin = true)

        assertEquals("owner", cache.role("uid-owner"))
        assertEquals("admin", cache.role("uid-admin"))
        assertNull(cache.role("uid-unknown"))
    }

    @Test
    fun `license round trip keeps expiry and marks the cache as fresh`() {
        val cache = StartupCache(context)
        val negocio = Negocio(
            nombreLocal = "Salón Luna",
            dueno = "Dueña",
            estadoLicencia = "ACTIVO",
            fechaVencimiento = Date(System.currentTimeMillis() + 86_400_000L),
        )

        cache.saveLicense("negocio-test", negocio)

        val loaded = cache.license("negocio-test")
        assertEquals("Salón Luna", loaded?.nombreLocal)
        assertEquals("ACTIVO", loaded?.estadoLicencia)
        assertEquals(negocio.fechaVencimiento.time, loaded?.fechaVencimiento?.time)
        assertTrue(cache.isLicenseCacheFresh("negocio-test"))
        assertFalse(cache.isLicenseCacheFresh("negocio-unknown"))
    }

    @Test
    fun `accent is remembered per business and globally`() {
        val cache = StartupCache(context)
        cache.saveAccent("negocio-rosa", "ROSE")
        cache.saveLastAccent("AQUA")

        assertEquals("ROSE", cache.accent("negocio-rosa"))
        assertEquals("AQUA", cache.lastAccent())
        assertNull(cache.accent("negocio-sin-tema"))
    }

    @Test
    fun `last widget business can be cleared`() {
        val cache = StartupCache(context)
        cache.saveLastNegocioId("negocio-1")
        assertEquals("negocio-1", cache.lastNegocioId())

        cache.saveLastNegocioId(null)
        assertNull(cache.lastNegocioId())
    }
}
