package com.lunaru.controlfinanciero.notification

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/**
 * Vuelve a programar los recordatorios cuando el teléfono se reinicia, cambia
 * la hora/zona horaria o la app se actualiza. AlarmManager no conserva alarmas
 * entre reinicios, por eso el store local es la fuente de verdad.
 */
class NotificationRescheduleReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            Intent.ACTION_BOOT_COMPLETED,
            Intent.ACTION_TIME_CHANGED,
            Intent.ACTION_TIMEZONE_CHANGED,
            Intent.ACTION_MY_PACKAGE_REPLACED -> NotificationScheduler.rescheduleAll(context)
        }
    }
}
