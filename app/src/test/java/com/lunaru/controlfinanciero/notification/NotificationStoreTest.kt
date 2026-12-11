package com.lunaru.controlfinanciero.notification

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class NotificationStoreTest {

    private val context: Context = ApplicationProvider.getApplicationContext()

    @Before
    fun cleanStore() {
        NotificationStore(context).clear()
    }

    @Test
    fun `saves and replaces reminders by appointment id`() {
        val store = NotificationStore(context)
        store.save(entry(id = "cita-1", title = "Primero"))
        store.save(entry(id = "cita-2", title = "Segunda"))
        store.save(entry(id = "cita-1", title = "Actualizada"))

        val all = store.all()
        assertEquals(2, all.size)
        assertEquals("Actualizada", all.first { it.id == "cita-1" }.title)
        assertEquals("Segunda", all.first { it.id == "cita-2" }.title)
    }

    @Test
    fun `removes a specific reminder and clears all`() {
        val store = NotificationStore(context)
        store.save(entry(id = "cita-1"))
        store.save(entry(id = "cita-2"))

        store.remove("cita-1")
        assertEquals(listOf("cita-2"), store.all().map { it.id })

        store.clear()
        assertTrue(store.all().isEmpty())
    }

    private fun entry(id: String, title: String = "Cita") = NotificationEntry(
        id = id,
        fecha = "2026-12-20",
        hora = "10:00 AM",
        title = title,
        message = "Mensaje",
        corteHour = 11,
        nightNotifyHour = 19,
        hoursAhead = 2,
    )
}
