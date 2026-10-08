package com.example.notification

import android.content.Context
import android.util.Log
import androidx.work.Data
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import com.example.data.Cita
import com.example.data.SaaSConfig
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

        val targetTimeMs = calculateNotificationTime(cita.fecha, cita.hora, config)
        val currentTimeMs = System.currentTimeMillis()

        // If the notification time has already passed, skip scheduling entirely
        if (targetTimeMs <= currentTimeMs) {
            Log.d(TAG, "Notification time already passed for appointment ${cita.id}. Skipping scheduling.")
            return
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
            .addTag(cita.id) // Easy to cancel
            .build()

        workManager.enqueue(notificationWork)
    }

    /**
     * Cancels a scheduled notification for a specific appointment ID.
     */
    fun cancelNotification(context: Context, appointmentId: String) {
        val workManager = WorkManager.getInstance(context)
        workManager.cancelAllWorkByTag(appointmentId)
        Log.d(TAG, "Cancelled notifications for appointment tag: $appointmentId")
    }

    /**
     * Logic for notification timing:
     * - If appointment time is before the corteHour (e.g. 11:00 AM), trigger night before at nightNotifyHour (e.g. 7:00 PM / 19:00).
     * - If appointment time is equal or after the corteHour, trigger hoursAhead (e.g. 2 hours) before.
     */
    fun calculateNotificationTime(fechaStr: String, horaStr: String, config: SaaSConfig): Long {
        val calendar = Calendar.getInstance()

        try {
            // Parse date (Format expected: YYYY-MM-DD)
            val dateParts = fechaStr.split("-")
            val year = dateParts[0].toInt()
            val month = dateParts[1].toInt() - 1 // Calendar months are 0-indexed
            val day = dateParts[2].toInt()

            calendar.apply {
                set(Calendar.YEAR, year)
                set(Calendar.MONTH, month)
                set(Calendar.DAY_OF_MONTH, day)
            }

            // Parse time (Format expected: e.g., "09:30 AM" or "02:15 PM" or "14:30")
            val hour: Int
            val minute: Int
            var isPm = false
            var is12Hour = false

            if (horaStr.contains("AM", ignoreCase = true) || horaStr.contains("PM", ignoreCase = true)) {
                is12Hour = true
                val cleanTime = horaStr.replace("AM", "", ignoreCase = true).replace("PM", "", ignoreCase = true).trim()
                val parts = cleanTime.split(":")
                hour = parts[0].toInt()
                minute = parts[1].toInt()
                if (horaStr.contains("PM", ignoreCase = true)) {
                    isPm = true
                }
            } else {
                val parts = horaStr.split(":")
                hour = parts[0].toInt()
                minute = parts[1].toInt()
            }

            if (is12Hour) {
                calendar[Calendar.HOUR] = if (hour == 12) 0 else hour
                calendar[Calendar.AM_PM] = if (isPm) Calendar.PM else Calendar.AM
            } else {
                calendar[Calendar.HOUR_OF_DAY] = hour
            }
            calendar[Calendar.MINUTE] = minute
            calendar[Calendar.SECOND] = 0
            calendar[Calendar.MILLISECOND] = 0

            // Calculate appointment hour of day to apply the rules
            val appointmentHour24 = calendar[Calendar.HOUR_OF_DAY]

            val notificationCalendar = Calendar.getInstance().apply {
                timeInMillis = calendar.timeInMillis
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
        } catch (e: Exception) {
            Log.e(TAG, "Error parsing date ($fechaStr) or time ($horaStr)", e)
            // Default fallback: 1 hour in future if error
            return System.currentTimeMillis() + (60 * 60 * 1000)
        }
    }
}
