package com.lunaru.controlfinanciero.notification

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import android.util.Log
import androidx.work.WorkManager
import com.lunaru.controlfinanciero.data.Cita
import com.lunaru.controlfinanciero.data.SaaSConfig
import java.util.Calendar

object NotificationScheduler {
    private const val TAG = "NotificationScheduler"

    internal const val ACTION_APPOINTMENT_REMINDER =
        "com.lunaru.controlfinanciero.APPOINTMENT_REMINDER"
    internal const val EXTRA_ID = "appointment_id"
    internal const val EXTRA_TITLE = "title"
    internal const val EXTRA_MESSAGE = "message"

    /**
     * Programa una alarma exacta para la cita. A diferencia de WorkManager, una
     * alarma exacta no queda esperando a que la app se abra.
     */
    fun scheduleNotification(context: Context, cita: Cita, config: SaaSConfig) {
        val now = System.currentTimeMillis()
        val targetTimeMs = resolveTargetTime(cita.fecha, cita.hora, config, now)
        if (targetTimeMs == null) {
            Log.d(TAG, "Notification window already passed for appointment ${cita.id}. Skipping.")
            cancelNotification(context, cita.id)
            return
        }

        val entry = NotificationEntry(
            id = cita.id,
            fecha = cita.fecha,
            hora = cita.hora,
            title = "Cita Programada",
            message = "Tienes una cita de ${cita.servicio} con ${cita.clienteNombre} a las ${cita.hora}",
            corteHour = config.corteHour,
            nightNotifyHour = config.nightNotifyHour,
            hoursAhead = config.hoursAhead,
        )
        NotificationStore(context).save(entry)
        scheduleAlarm(context, entry, targetTimeMs)

        // Los trabajos viejos de WorkManager se cancelan para no duplicar avisos.
        runCatching { WorkManager.getInstance(context).cancelUniqueWork(cita.id) }

        val delayMs = targetTimeMs - now
        Log.d(TAG, "Scheduling appointment ${cita.id} in ${delayMs / 60000} minutes")
    }

    /**
     * Cancela el recordatorio de una cita (alarma, store y trabajo viejo).
     */
    fun cancelNotification(context: Context, appointmentId: String) {
        cancelAlarm(context, appointmentId)
        NotificationStore(context).remove(appointmentId)
        runCatching { WorkManager.getInstance(context).cancelUniqueWork(appointmentId) }
        Log.d(TAG, "Cancelled notifications for appointment: $appointmentId")
    }

    /**
     * Vuelve a programar todos los recordatorios guardados. Se usa al reiniciar
     * el teléfono, cambiar la hora/zona horaria o actualizar la app.
     */
    fun rescheduleAll(context: Context) {
        val store = NotificationStore(context)
        val now = System.currentTimeMillis()
        store.all().forEach { entry ->
            val config = SaaSConfig(
                corteHour = entry.corteHour,
                nightNotifyHour = entry.nightNotifyHour,
                hoursAhead = entry.hoursAhead,
            )
            val targetTimeMs = resolveTargetTime(entry.fecha, entry.hora, config, now)
            if (targetTimeMs == null) {
                cancelAlarm(context, entry.id)
                store.remove(entry.id)
            } else {
                scheduleAlarm(context, entry, targetTimeMs)
            }
        }
    }

    /** Cancela todos los recordatorios; se usa al cerrar sesión o cambiar de negocio. */
    fun cancelAll(context: Context) {
        val store = NotificationStore(context)
        store.all().forEach { entry -> cancelAlarm(context, entry.id) }
        store.clear()
        runCatching { WorkManager.getInstance(context).cancelAllWork() }
    }

    /** Borra recordatorios de citas que ya no existen o quedaron en el pasado. */
    fun retainOnly(context: Context, validIds: Set<String>) {
        val store = NotificationStore(context)
        store.all().filter { it.id !in validIds }.forEach { entry ->
            cancelAlarm(context, entry.id)
            store.remove(entry.id)
        }
    }

    /** Cancela trabajos viejos de WorkManager de versiones anteriores. */
    fun cancelLegacyWork(context: Context) {
        runCatching { WorkManager.getInstance(context).cancelAllWork() }
    }

    private fun resolveTargetTime(
        fecha: String,
        hora: String,
        config: SaaSConfig,
        now: Long,
    ): Long? {
        val appointmentMs = parseCitaDateTime(fecha, hora) ?: return null
        var targetTimeMs = calculateNotificationTime(fecha, hora, config)

        // Si la regla ya pasó (por ejemplo, cita cargada el mismo día después de
        // la ventana nocturna), usar hoursAhead antes de la cita como respaldo.
        if (targetTimeMs <= now) {
            val fallback = appointmentMs - (config.hoursAhead * 60L * 60L * 1000L)
            targetTimeMs = if (fallback > now) fallback else return null
        }
        return targetTimeMs
    }

    private fun scheduleAlarm(context: Context, entry: NotificationEntry, triggerAt: Long) {
        val manager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val pendingIntent = reminderPendingIntent(context, entry.id, entry.title, entry.message)
        manager.cancel(pendingIntent)

        val canScheduleExact = Build.VERSION.SDK_INT < Build.VERSION_CODES.S ||
            manager.canScheduleExactAlarms()
        try {
            if (canScheduleExact) {
                manager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pendingIntent)
            } else {
                manager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pendingIntent)
            }
        } catch (e: SecurityException) {
            Log.w(TAG, "Exact alarm not allowed; using inexact fallback", e)
            manager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pendingIntent)
        }
    }

    private fun cancelAlarm(context: Context, appointmentId: String) {
        val manager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        manager.cancel(reminderPendingIntent(context, appointmentId, null, null))
    }

    private fun reminderPendingIntent(
        context: Context,
        appointmentId: String,
        title: String?,
        message: String?,
    ): PendingIntent {
        val intent = Intent(context, AppointmentReminderReceiver::class.java).apply {
            action = ACTION_APPOINTMENT_REMINDER
            putExtra(EXTRA_ID, appointmentId)
            if (title != null) putExtra(EXTRA_TITLE, title)
            if (message != null) putExtra(EXTRA_MESSAGE, message)
        }
        return PendingIntent.getBroadcast(
            context,
            appointmentId.hashCode(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    /**
     * Parses "YYYY-MM-DD" + "HH:MM AM/PM" (or 24h) into epoch millis, or null on error.
     */
    fun parseCitaDateTime(fechaStr: String, horaStr: String): Long? {
        val calendar = Calendar.getInstance()
        try {
            val dateParts = fechaStr.split("-")
            val year = dateParts[0].toInt()
            val month = dateParts[1].toInt() - 1 // Calendar months are 0-indexed
            val day = dateParts[2].toInt()

            val parsedTime = parseHourMinute(horaStr) ?: return null

            calendar.set(Calendar.YEAR, year)
            calendar.set(Calendar.MONTH, month)
            calendar.set(Calendar.DAY_OF_MONTH, day)
            calendar[Calendar.HOUR_OF_DAY] = parsedTime.first
            calendar[Calendar.MINUTE] = parsedTime.second
            calendar[Calendar.SECOND] = 0
            calendar[Calendar.MILLISECOND] = 0
            return calendar.timeInMillis
        } catch (e: Exception) {
            Log.e(TAG, "Error parsing date ($fechaStr) or time ($horaStr)", e)
            return null
        }
    }

    /**
     * Parses "09:30 AM", "02:15 PM" or "14:30" into 24h (hour, minute); null on error.
     */
    fun parseHourMinute(horaStr: String): Pair<Int, Int>? {
        return try {
            var hour: Int
            val minute: Int
            if (horaStr.contains("AM", ignoreCase = true) || horaStr.contains("PM", ignoreCase = true)) {
                val isPm = horaStr.contains("PM", ignoreCase = true)
                val cleanTime = horaStr.replace("AM", "", ignoreCase = true).replace("PM", "", ignoreCase = true).trim()
                val parts = cleanTime.split(":")
                hour = parts[0].toInt()
                minute = parts[1].toInt()
                if (hour !in 1..12 || minute !in 0..59) return null
                if (isPm && hour < 12) hour += 12
                if (!isPm && hour == 12) hour = 0
            } else {
                val parts = horaStr.split(":")
                hour = parts[0].toInt()
                minute = parts[1].toInt()
                if (hour !in 0..23 || minute !in 0..59) return null
            }
            hour to minute
        } catch (e: Exception) {
            null
        }
    }

    /**
     * Logic for notification timing:
     * - If appointment time is before the corteHour (e.g. 11:00 AM), trigger night before at nightNotifyHour (e.g. 7:00 PM / 19:00).
     * - If appointment time is equal or after the corteHour, trigger hoursAhead (e.g. 2 hours) before.
     */
    fun calculateNotificationTime(fechaStr: String, horaStr: String, config: SaaSConfig): Long {
        val appointmentMs = parseCitaDateTime(fechaStr, horaStr)
            // Default fallback: 1 hour in future if error
            ?: return System.currentTimeMillis() + (60 * 60 * 1000)

        val appointmentCalendar = Calendar.getInstance().apply { timeInMillis = appointmentMs }
        val appointmentHour24 = appointmentCalendar[Calendar.HOUR_OF_DAY]

        val notificationCalendar = Calendar.getInstance().apply {
            timeInMillis = appointmentMs
        }

        if (appointmentHour24 < config.corteHour) {
            // RULE 1: Before cut-off hour -> night before at nightNotifyHour (e.g., 7:00 PM)
            notificationCalendar.add(Calendar.DAY_OF_MONTH, -1)
            notificationCalendar[Calendar.HOUR_OF_DAY] = config.nightNotifyHour
            notificationCalendar[Calendar.MINUTE] = 0
        } else {
            // RULE 2: Equal or after cut-off hour -> exactly hoursAhead before
            notificationCalendar.add(Calendar.HOUR_OF_DAY, -config.hoursAhead)
        }

        return notificationCalendar.timeInMillis
    }
}
