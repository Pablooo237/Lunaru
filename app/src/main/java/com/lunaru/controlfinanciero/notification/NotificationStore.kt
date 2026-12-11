package com.lunaru.controlfinanciero.notification

import android.content.Context
import androidx.core.content.edit
import org.json.JSONArray
import org.json.JSONObject

/** Recordatorio pendiente, guardado para poder reprogramarlo tras un reinicio. */
internal data class NotificationEntry(
    val id: String,
    val fecha: String,
    val hora: String,
    val title: String,
    val message: String,
    val corteHour: Int,
    val nightNotifyHour: Int,
    val hoursAhead: Int,
)

/**
 * Persistencia local de recordatorios. AlarmManager pierde las alarmas al
 * reiniciar el teléfono; este store permite volver a programarlas desde el
 * receptor de BOOT_COMPLETED sin depender de Firestore.
 */
internal class NotificationStore(context: Context) {
    private val prefs = context.getSharedPreferences("lunaru_notification_reminders", Context.MODE_PRIVATE)

    fun all(): List<NotificationEntry> {
        val raw = prefs.getString(KEY_ENTRIES, null) ?: return emptyList()
        return try {
            val array = JSONArray(raw)
            buildList {
                for (index in 0 until array.length()) {
                    val item = array.optJSONObject(index) ?: continue
                    val id = item.optString("id")
                    if (id.isBlank()) continue
                    add(
                        NotificationEntry(
                            id = id,
                            fecha = item.optString("fecha"),
                            hora = item.optString("hora"),
                            title = item.optString("title"),
                            message = item.optString("message"),
                            corteHour = item.optInt("corteHour", 11),
                            nightNotifyHour = item.optInt("nightNotifyHour", 19),
                            hoursAhead = item.optInt("hoursAhead", 2),
                        ),
                    )
                }
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun save(entry: NotificationEntry) = synchronized(LOCK) {
        write(all().filterNot { it.id == entry.id } + entry)
    }

    fun remove(id: String) = synchronized(LOCK) {
        write(all().filterNot { it.id == id })
    }

    fun clear() = synchronized(LOCK) {
        prefs.edit(commit = true) { remove(KEY_ENTRIES) }
    }

    private fun write(entries: List<NotificationEntry>) {
        val array = JSONArray()
        entries.forEach { entry ->
            array.put(
                JSONObject().apply {
                    put("id", entry.id)
                    put("fecha", entry.fecha)
                    put("hora", entry.hora)
                    put("title", entry.title)
                    put("message", entry.message)
                    put("corteHour", entry.corteHour)
                    put("nightNotifyHour", entry.nightNotifyHour)
                    put("hoursAhead", entry.hoursAhead)
                },
            )
        }
        prefs.edit(commit = true) { putString(KEY_ENTRIES, array.toString()) }
    }

    private companion object {
        const val KEY_ENTRIES = "entries"
        val LOCK = Any()
    }
}
