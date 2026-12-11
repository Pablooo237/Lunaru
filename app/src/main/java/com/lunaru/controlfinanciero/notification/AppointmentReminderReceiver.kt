package com.lunaru.controlfinanciero.notification

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/** Muestra la notificación cuando AlarmManager dispara el recordatorio. */
class AppointmentReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val appointmentId = intent.getStringExtra(NotificationScheduler.EXTRA_ID) ?: return
        val title = intent.getStringExtra(NotificationScheduler.EXTRA_TITLE)
            ?: "Recordatorio de Cita"
        val message = intent.getStringExtra(NotificationScheduler.EXTRA_MESSAGE)
            ?: "Tienes una cita programada próximamente."

        NotificationHelper.show(context, title, message, appointmentId)
        NotificationStore(context).remove(appointmentId)
    }
}
