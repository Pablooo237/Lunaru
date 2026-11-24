package com.lunaru.controlfinanciero.data

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

/**
 * Claves de fecha compartidas por Caja: días `yyyy-MM-dd`, meses `yyyy-MM` y
 * semanas que empiezan en lunes. Se usan formatos con [Locale.US] para que la
 * clave no dependa del idioma del dispositivo (solo se muestran con Locale es).
 */
object DayKey {
    private val format = ThreadLocal.withInitial {
        SimpleDateFormat("yyyy-MM-dd", Locale.US)
    }

    fun of(timestamp: Long): String = format.get()!!.format(Date(timestamp))

    fun current(): String = of(System.currentTimeMillis())

    fun parse(fecha: String): Date? = try {
        format.get()!!.parse(fecha)
    } catch (_: Exception) {
        null
    }

    fun matches(timestamp: Long, fecha: String): Boolean = of(timestamp) == fecha

    fun month(fecha: String): String =
        if (fecha.length >= 7) fecha.substring(0, 7) else fecha

    fun monthOf(timestamp: Long): String = month(of(timestamp))

    fun isFuture(fecha: String): Boolean = fecha > current()

    fun daysInMonth(fecha: String): Int {
        val cal = calendar(fecha) ?: return 0
        return cal.getActualMaximum(Calendar.DAY_OF_MONTH)
    }

    fun datesOfMonth(fecha: String): List<String> {
        val cal = calendar(fecha) ?: return emptyList()
        cal.set(Calendar.DAY_OF_MONTH, 1)
        val total = cal.getActualMaximum(Calendar.DAY_OF_MONTH)
        return (1..total).map { day ->
            cal.set(Calendar.DAY_OF_MONTH, day)
            format.get()!!.format(cal.time)
        }
    }

    /** Primer día (lunes) de la semana que contiene [fecha]. */
    fun weekStart(fecha: String): String {
        val cal = calendar(fecha) ?: return fecha
        val dayOfWeek = cal.get(Calendar.DAY_OF_WEEK) // Sunday = 1, Monday = 2
        val daysSinceMonday = (dayOfWeek + 5) % 7
        cal.add(Calendar.DAY_OF_MONTH, -daysSinceMonday)
        return format.get()!!.format(cal.time)
    }

    fun weekDates(fecha: String): List<String> {
        val start = calendar(weekStart(fecha)) ?: return emptyList()
        return (0..6).map { offset ->
            val cal = start.clone() as Calendar
            cal.add(Calendar.DAY_OF_MONTH, offset)
            format.get()!!.format(cal.time)
        }
    }

    fun plusDays(fecha: String, days: Int): String {
        val cal = calendar(fecha) ?: return fecha
        cal.add(Calendar.DAY_OF_MONTH, days)
        return format.get()!!.format(cal.time)
    }

    fun plusMonths(fecha: String, months: Int): String {
        val cal = calendar(fecha) ?: return fecha
        val day = cal.get(Calendar.DAY_OF_MONTH)
        cal.set(Calendar.DAY_OF_MONTH, 1)
        cal.add(Calendar.MONTH, months)
        val maxDay = cal.getActualMaximum(Calendar.DAY_OF_MONTH)
        cal.set(Calendar.DAY_OF_MONTH, day.coerceAtMost(maxDay))
        return format.get()!!.format(cal.time)
    }

    fun weekdayIndex(fecha: String): Int {
        val cal = calendar(fecha) ?: return 0
        // 0 = lunes ... 6 = domingo
        return (cal.get(Calendar.DAY_OF_WEEK) + 5) % 7
    }

    /** Etiqueta corta en español, p. ej. "Lun 17 nov". */
    fun shortLabel(fecha: String): String {
        val date = parse(fecha) ?: return fecha
        return SimpleDateFormat("EEE d MMM", Locale("es", "ES"))
            .format(date)
            .replaceFirstChar { it.uppercase() }
    }

    /** Día y mes, p. ej. "17 nov". */
    fun dayMonthLabel(fecha: String): String {
        val date = parse(fecha) ?: return fecha
        return SimpleDateFormat("d MMM", Locale("es", "ES"))
            .format(date)
            .replaceFirstChar { it.uppercase() }
    }

    /** Día de la semana, p. ej. "Lunes". */
    fun weekdayLabel(fecha: String): String {
        val date = parse(fecha) ?: return fecha
        return SimpleDateFormat("EEEE", Locale("es", "ES"))
            .format(date)
            .replaceFirstChar { it.uppercase() }
    }

    /** Etiqueta larga, p. ej. "17 de noviembre de 2026". */
    fun longLabel(fecha: String): String {
        val date = parse(fecha) ?: return fecha
        return SimpleDateFormat("d 'de' MMMM 'de' yyyy", Locale("es", "ES")).format(date)
    }

    /** Nombre del mes, p. ej. "Noviembre 2026". */
    fun monthLabel(monthKey: String): String {
        val date = parse("$monthKey-01") ?: return monthKey
        return SimpleDateFormat("MMMM yyyy", Locale("es", "ES"))
            .format(date)
            .replaceFirstChar { it.uppercase() }
    }

    private fun calendar(fecha: String): Calendar? {
        val date = parse(fecha) ?: return null
        return Calendar.getInstance().apply {
            time = date
            firstDayOfWeek = Calendar.MONDAY
            minimalDaysInFirstWeek = 4
        }
    }
}
