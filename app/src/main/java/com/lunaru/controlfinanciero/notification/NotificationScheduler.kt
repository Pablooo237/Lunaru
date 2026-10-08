package com.lunaru.controlfinanciero.notification

import android.content.Context
import android.util.Log
import androidx.work.Data
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import com.lunaru.controlfinanciero.data.Cita
import com.lunaru.controlfinanciero.data.SaaSConfig
import java.util.Calendar
import java.util.concurrent.TimeUnit

object NotificationScheduler {
    private const val TAG = "NotificationScheduler"

    /**
     * Schedules a local push notification for an appointment using WorkManager.
     */
    fun scheduleNotification(context: Context, cita: Cita, config: SaaSConfig) {
        val workManager = WorkManager.getInstance(context)

        // Cancel any existing work for this appointment
        cancelNotification(context, cita.id)

        val appointmentMs = parseCitaDateTime(cita.fecha, cita.hora)
        if (appointmentMs == null) {
            Log.e(TAG, "Cannot schedule notification: unparseable date/time for ${cita.id}")
            return
        }

        val currentTimeMs = System.currentTimeMillis()
        var targetTimeMs = calculateNotificationTime(cita.fecha, cita.hora, config)

        // If the rule-based time already passed (e.g. appointment created the same day
        // after the night-before window), fall back to hoursAhead before the appointment.
        if (targetTimeMs <= currentTimeMs) {
            val fallback = appointmentMs - (config.hoursAhead * 60L * 60L * 1000L)
            if (fallback > currentTimeMs) {
                Log.d(TAG, "Rule-based time passed for ${cita.id}; using hoursAhead fallback.")
                targetTimeMs = fallback
            } else {
                Log.d(TAG, "Notification window already passed for appointment ${cita.id}. Skipping.")
                return
            }
        }

        val delayMs = targetTimeMs - currentTimeMs

        Log.d(TAG, "Scheduling appointment ${cita.id} to trigger in ${delayMs / 1000}s (${delayMs / 60000} minutes)")

        val inputData = Data.Builder()
            .putString("title", "Cita Programada")
            .putString("message", "Tienes una cita de ${cita.servicio} con ${cita.clienteNombre} a las ${cita.hora}")
            .putString("appointment_id", cita.id)
            .build()

        val notificationWork = OneTimeWorkRequestBuilder<AppointmentNotificationWorker>()
            .setInitialDelay(delayMs, TimeUnit.MILLISECONDS)
            .setInputData(inputData)
            .build()

        // Unique work per appointment: avoids ID collisions and duplicated reminders.
        workManager.enqueueUniqueWork(cita.id, ExistingWorkPolicy.REPLACE, notificationWork)
    }

    /**
     * Cancels a scheduled notification for a specific appointment ID.
     */
    fun cancelNotification(context: Context, appointmentId: String) {
        val workManager = WorkManager.getInstance(context)
        workManager.cancelUniqueWork(appointmentId)
        Log.d(TAG, "Cancelled notifications for appointment: $appointmentId")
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
