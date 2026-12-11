package com.lunaru.controlfinanciero.notification

import android.content.Context
import android.util.Log
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters

/**
 * Worker legado de versiones anteriores. Los recordatorios nuevos usan
 * AlarmManager; este worker se conserva solo para trabajos ya encolados antes
 * de la actualización.
 */
class AppointmentNotificationWorker(
    private val context: Context,
    workerParams: WorkerParameters,
) : CoroutineWorker(context, workerParams) {

    override suspend fun doWork(): Result {
        val title = inputData.getString("title") ?: "Recordatorio de Cita"
        val message = inputData.getString("message") ?: "Tienes una cita programada próximamente."
        val appointmentId = inputData.getString("appointment_id") ?: ""

        Log.d("NotificationWorker", "Triggered notification for appointment: $appointmentId")
        NotificationHelper.show(context, title, message, appointmentId)

        return Result.success()
    }
}
