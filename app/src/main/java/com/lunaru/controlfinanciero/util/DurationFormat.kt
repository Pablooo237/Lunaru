package com.lunaru.controlfinanciero.util

/**
 * Convierte entre la duración total en minutos (como se guarda en Firestore) y
 * los campos de horas/minutos que ve el usuario.
 */
object DurationFormat {

    /** Separa un total de minutos en horas y minutos restantes (0..59). */
    fun split(totalMinutes: Int): Pair<Int, Int> {
        val total = totalMinutes.coerceAtLeast(0)
        return total / 60 to total % 60
    }

    /** Une horas y minutos en un total de minutos, con tope de 24 horas. */
    fun combine(hours: Int, minutes: Int): Int {
        val h = hours.coerceAtLeast(0)
        val m = minutes.coerceAtLeast(0)
        return (h * 60 + m).coerceIn(0, 1440)
    }

    /** Texto legible: "1 h", "1 h 30m", "45 min", "0 min". */
    fun format(totalMinutes: Int): String {
        val total = totalMinutes.coerceAtLeast(0)
        val (hours, minutes) = split(total)
        return when {
            total == 0 -> "0 min"
            hours == 0 -> "$minutes min"
            minutes == 0 -> "$hours h"
            else -> "$hours h ${minutes}m"
        }
    }
}
