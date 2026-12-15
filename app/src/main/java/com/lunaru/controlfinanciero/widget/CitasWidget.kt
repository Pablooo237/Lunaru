package com.lunaru.controlfinanciero.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Color as AndroidColor
import android.os.Build
import android.os.Bundle
import android.util.Log
import android.util.TypedValue
import android.view.View
import android.widget.RemoteViews
import androidx.compose.ui.graphics.toArgb
import androidx.core.content.edit
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.lunaru.controlfinanciero.MainActivity
import com.lunaru.controlfinanciero.R
import com.lunaru.controlfinanciero.data.Cita
import com.lunaru.controlfinanciero.data.StartupCache
import com.lunaru.controlfinanciero.ui.theme.AppAccent
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import org.json.JSONArray
import org.json.JSONObject

private const val TAG = "CitasWidget"

internal const val ACTION_REFRESH = "com.lunaru.controlfinanciero.widget.REFRESH"
internal const val ACTION_SELECT_DAY = "com.lunaru.controlfinanciero.widget.SELECT_DAY"
internal const val EXTRA_APPWIDGET_ID = "widget_appwidget_id"
internal const val EXTRA_SELECTED_DATE = "widget_selected_date"

private val COLOR_PRIMARY = 0xFFFAFAFA.toInt()
private val COLOR_SECONDARY = 0xFFA1A1AA.toInt()
private val COLOR_ACCENT_FALLBACK = 0xFFF472B6.toInt()

// --- Modelos ligeros del widget ---

internal data class WidgetCita(
    val fecha: String,
    val hora: String,
    val cliente: String,
    val servicio: String,
    val empleado: String,
)

internal data class WidgetData(
    val monthKey: String = "",
    val monthLabel: String = "",
    val firstDayOffset: Int = 0,
    val daysInMonth: Int = 0,
    val occupiedDates: Set<String> = emptySet(),
    val selectedDate: String = "",
    val selectedLabel: String = "HOY",
    val selectedDateFormatted: String = "",
    val dayCitas: List<WidgetCita> = emptyList(),
    val accent: AppAccent = AppAccent.default,
    val todayStr: String = "",
    val needsLogin: Boolean = false,
    val needsBusiness: Boolean = false,
    val offline: Boolean = false,
)

internal enum class WidgetScale(
    val paddingDp: Int,
    val monthSp: Float,
    val refreshSp: Float,
    val weekdaySp: Float,
    val selectedLabelSp: Float,
    val selectedDateSp: Float,
    val citaTitleSp: Float,
    val citaServiceSp: Float,
    val citaEmployeeSp: Float,
    val emptySp: Float,
    val moreSp: Float,
    val offlineSp: Float,
    val maxCitas: Int,
) {
    COMPACT(
        paddingDp = 7,
        monthSp = 14f,
        refreshSp = 17f,
        weekdaySp = 8f,
        selectedLabelSp = 10f,
        selectedDateSp = 8f,
        citaTitleSp = 10f,
        citaServiceSp = 9f,
        citaEmployeeSp = 9f,
        emptySp = 10f,
        moreSp = 8f,
        offlineSp = 8f,
        maxCitas = 2,
    ),
    MEDIUM(
        paddingDp = 8,
        monthSp = 15f,
        refreshSp = 19f,
        weekdaySp = 9f,
        selectedLabelSp = 11f,
        selectedDateSp = 9f,
        citaTitleSp = 11f,
        citaServiceSp = 10f,
        citaEmployeeSp = 10f,
        emptySp = 11f,
        moreSp = 9f,
        offlineSp = 9f,
        maxCitas = 2,
    ),
    LARGE(
        paddingDp = 10,
        monthSp = 16f,
        refreshSp = 21f,
        weekdaySp = 10f,
        selectedLabelSp = 12f,
        selectedDateSp = 10f,
        citaTitleSp = 12f,
        citaServiceSp = 11f,
        citaEmployeeSp = 11f,
        emptySp = 12f,
        moreSp = 10f,
        offlineSp = 9f,
        maxCitas = 3,
    );

    companion object {
        fun fromOrdinal(value: Int): WidgetScale =
            values().firstOrNull { it.ordinal == value } ?: MEDIUM

        fun fromHeight(heightDp: Int, rows: Int): WidgetScale {
            val safeRows = rows.coerceIn(4, 6)
            // Alto ocupado fuera de la grilla (padding, cabecera, semana y márgenes).
            val nonGridDp = mapOf(
                COMPACT to 58,
                MEDIUM to 61,
                LARGE to 66,
            )
            val rowDp = mapOf(
                COMPACT to 14,
                MEDIUM to 18,
                LARGE to (if (safeRows <= 5) 28 else 24),
            )
            fun fits(scale: WidgetScale): Boolean =
                heightDp >= nonGridDp.getValue(scale) + rowDp.getValue(scale) * safeRows
            return when {
                fits(LARGE) -> LARGE
                fits(MEDIUM) -> MEDIUM
                else -> COMPACT
            }
        }
    }
}

internal data class CalendarSnapshot(
    val monthKey: String = "",
    val firstDayOffset: Int = 0,
    val daysInMonth: Int = 0,
    val occupiedDates: Set<String> = emptySet(),
    val selectedDate: String = "",
    val todayStr: String = "",
    val accentArgb: Int = COLOR_ACCENT_FALLBACK,
    val scale: WidgetScale = WidgetScale.MEDIUM,
    // 0 = compacta, 1 = media, 2 = grande (6 semanas), 3 = extra grande (5 semanas)
    val cellSize: Int = 1,
)

// --- Estado persistido del widget ---

internal class WidgetStore(context: Context) {
    private val prefs = context.getSharedPreferences("lunaru_widget_prefs", Context.MODE_PRIVATE)

    init {
        // El widget anterior podía quedar marcado en un día viejo por acciones
        // que el launcher dejaba de disparar. Al pasar al widget nativo se
        // reinicia una vez para arrancar en hoy.
        if (!prefs.getBoolean("selection_v3_migrated", false)) {
            prefs.edit(commit = true) {
                putString("selected_date", "")
                putBoolean("selection_v3_migrated", true)
            }
        }
    }

    var selectedDate: String
        get() = prefs.getString("selected_date", "") ?: ""
        set(value) {
            prefs.edit(commit = true) { putString("selected_date", value) }
        }

    fun saveCache(negocioId: String, monthKey: String, citas: List<WidgetCita>) {
        val array = JSONArray()
        citas.forEach { cita ->
            array.put(
                JSONObject().apply {
                    put("fecha", cita.fecha)
                    put("hora", cita.hora)
                    put("cliente", cita.cliente)
                    put("servicio", cita.servicio)
                    put("empleado", cita.empleado)
                },
            )
        }
        prefs.edit(commit = true) {
            putString("cache_negocio", negocioId)
            putString("cache_month", monthKey)
            putString("cache_json", array.toString())
        }
    }

    fun loadCache(negocioId: String, monthKey: String): List<WidgetCita>? {
        if (prefs.getString("cache_negocio", null) != negocioId) return null
        if (prefs.getString("cache_month", null) != monthKey) return null
        val raw = prefs.getString("cache_json", null) ?: return null
        return try {
            val array = JSONArray(raw)
            buildList {
                for (index in 0 until array.length()) {
                    val item = array.optJSONObject(index) ?: continue
                    add(
                        WidgetCita(
                            fecha = item.optString("fecha"),
                            hora = item.optString("hora"),
                            cliente = item.optString("cliente"),
                            servicio = item.optString("servicio"),
                            empleado = item.optString("empleado"),
                        ),
                    )
                }
            }
        } catch (e: Exception) {
            Log.w(TAG, "Caché del widget inválida", e)
            null
        }
    }

    fun saveCalendarSnapshot(data: WidgetData, scale: WidgetScale, cellSize: Int) {
        prefs.edit(commit = true) {
            putString("cal_month_key", data.monthKey)
            putInt("cal_offset", data.firstDayOffset)
            putInt("cal_days", data.daysInMonth)
            putString("cal_occupied", data.occupiedDates.joinToString(","))
            putString("cal_selected", data.selectedDate)
            putString("cal_today", data.todayStr)
            putInt("cal_accent", data.accent.darkPrimary.toArgb())
            putInt("cal_scale", scale.ordinal)
            putInt("cal_cell_size", cellSize)
        }
    }

    fun loadCalendarSnapshot(): CalendarSnapshot? {
        val monthKey = prefs.getString("cal_month_key", null) ?: return null
        val days = prefs.getInt("cal_days", 0)
        if (days <= 0) return null
        val occupied = prefs.getString("cal_occupied", "")
            .orEmpty()
            .split(',')
            .filter { it.isNotBlank() }
            .toSet()
        return CalendarSnapshot(
            monthKey = monthKey,
            firstDayOffset = prefs.getInt("cal_offset", 0),
            daysInMonth = days,
            occupiedDates = occupied,
            selectedDate = prefs.getString("cal_selected", "").orEmpty(),
            todayStr = prefs.getString("cal_today", "").orEmpty(),
            accentArgb = prefs.getInt("cal_accent", COLOR_ACCENT_FALLBACK),
            scale = WidgetScale.fromOrdinal(
                prefs.getInt("cal_scale", WidgetScale.MEDIUM.ordinal),
            ),
            cellSize = prefs.getInt("cal_cell_size", 1).coerceIn(0, 3),
        )
    }
}

// --- App Widget nativo ---

class CitasWidgetReceiver : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray,
    ) {
        if (appWidgetIds.isEmpty()) return
        val pendingResult = goAsync()
        MainScope().launch {
            try {
                val data = loadWidgetData(context)
                appWidgetIds.forEach { appWidgetId ->
                    updateWidget(context, appWidgetManager, appWidgetId, data)
                }
            } catch (e: Exception) {
                Log.e(TAG, "No se pudo actualizar el widget", e)
            } finally {
                pendingResult.finish()
            }
        }
    }

    override fun onAppWidgetOptionsChanged(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetId: Int,
        newOptions: Bundle,
    ) {
        val pendingResult = goAsync()
        MainScope().launch {
            try {
                val data = loadWidgetData(context, cacheOnly = true)
                updateWidget(context, appWidgetManager, appWidgetId, data)
            } catch (e: Exception) {
                Log.e(TAG, "No se pudo actualizar el tamaño del widget", e)
            } finally {
                pendingResult.finish()
            }
        }
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        when (intent.action) {
            ACTION_SELECT_DAY -> handleSelectDay(context, intent)
            ACTION_REFRESH -> handleRefresh(context, intent)
            Intent.ACTION_DATE_CHANGED,
            Intent.ACTION_TIME_CHANGED,
            Intent.ACTION_TIMEZONE_CHANGED,
            Intent.ACTION_BOOT_COMPLETED -> handleSystemRefresh(
                context = context,
                clearSelection = intent.action == Intent.ACTION_DATE_CHANGED,
            )
        }
    }

    private fun handleSelectDay(context: Context, intent: Intent) {
        val date = intent.getStringExtra(EXTRA_SELECTED_DATE) ?: return
        val appWidgetId = intent.getIntExtra(EXTRA_APPWIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID)
        if (appWidgetId == AppWidgetManager.INVALID_APPWIDGET_ID) return

        Log.d(TAG, "Día seleccionado: $date (widget $appWidgetId)")
        WidgetStore(context).selectedDate = date
        val manager = AppWidgetManager.getInstance(context)
        val ids = manager.getAppWidgetIds(ComponentName(context, CitasWidgetReceiver::class.java))
        if (ids.isEmpty()) return

        val pendingResult = goAsync()
        MainScope().launch {
            try {
                // Tocar un día solo re-renderiza con la caché del mes: no
                // vuelve a consultar Firestore y el cambio es inmediato.
                val data = loadWidgetData(context, cacheOnly = true)
                ids.forEach { id -> updateWidget(context, manager, id, data) }
            } catch (e: Exception) {
                Log.e(TAG, "No se pudo cambiar el día del widget", e)
            } finally {
                pendingResult.finish()
            }
        }
    }

    private fun handleRefresh(context: Context, intent: Intent) {
        val requestedId = intent.getIntExtra(EXTRA_APPWIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID)
        val manager = AppWidgetManager.getInstance(context)
        val ids = if (requestedId != AppWidgetManager.INVALID_APPWIDGET_ID) {
            intArrayOf(requestedId)
        } else {
            manager.getAppWidgetIds(ComponentName(context, CitasWidgetReceiver::class.java))
        }
        if (ids.isEmpty()) return

        val pendingResult = goAsync()
        MainScope().launch {
            try {
                val data = loadWidgetData(context)
                ids.forEach { id -> updateWidget(context, manager, id, data) }
            } catch (e: Exception) {
                Log.e(TAG, "No se pudo refrescar el widget", e)
            } finally {
                pendingResult.finish()
            }
        }
    }

    private fun handleSystemRefresh(context: Context, clearSelection: Boolean) {
        if (clearSelection) {
            WidgetStore(context).selectedDate = ""
        }
        val manager = AppWidgetManager.getInstance(context)
        val ids = manager.getAppWidgetIds(ComponentName(context, CitasWidgetReceiver::class.java))
        if (ids.isEmpty()) return

        val pendingResult = goAsync()
        MainScope().launch {
            try {
                val data = loadWidgetData(context)
                ids.forEach { id -> updateWidget(context, manager, id, data) }
            } catch (e: Exception) {
                Log.e(TAG, "No se pudo actualizar el widget", e)
            } finally {
                pendingResult.finish()
            }
        }
    }
}

/** Pide al launcher que agregue el widget (Android 8+). */
fun requestPinCitasWidget(context: Context): Boolean {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return false
    val manager = AppWidgetManager.getInstance(context)
    if (!manager.isRequestPinAppWidgetSupported) return false
    return manager.requestPinAppWidget(
        ComponentName(context, CitasWidgetReceiver::class.java),
        null,
        null,
    )
}

/** Refresca el widget desde la app (al guardar/editar/borrar citas o cambiar tema). */
suspend fun updateCitasWidget(context: Context) {
    try {
        val manager = AppWidgetManager.getInstance(context)
        val ids = manager.getAppWidgetIds(ComponentName(context, CitasWidgetReceiver::class.java))
        if (ids.isEmpty()) return
        val data = loadWidgetData(context)
        ids.forEach { appWidgetId -> updateWidget(context, manager, appWidgetId, data) }
    } catch (e: Exception) {
        Log.w(TAG, "No se pudo refrescar el widget", e)
    }
}

// --- Renderizado con RemoteViews ---

private fun updateWidget(
    context: Context,
    manager: AppWidgetManager,
    appWidgetId: Int,
    data: WidgetData,
) {
    val rows = if (data.daysInMonth > 0) {
        (data.firstDayOffset + data.daysInMonth + 6) / 7
    } else {
        6
    }
    val scale = widgetScale(manager, appWidgetId, rows)
    val cellSize = when (scale) {
        WidgetScale.COMPACT -> 0
        WidgetScale.MEDIUM -> 1
        WidgetScale.LARGE -> if (rows <= 5) 3 else 2
    }
    WidgetStore(context).saveCalendarSnapshot(data, scale, cellSize)

    val views = RemoteViews(context.packageName, R.layout.citas_widget)
    val accent = data.accent.darkPrimary.toArgb()
    val sp = TypedValue.COMPLEX_UNIT_SP
    val padPx = (scale.paddingDp * context.resources.displayMetrics.density).toInt()
    views.setViewPadding(R.id.widget_root, padPx, padPx, padPx, padPx)

    views.setTextViewTextSize(R.id.widget_month_label, sp, scale.monthSp)
    views.setTextViewTextSize(R.id.widget_refresh, sp, scale.refreshSp)
    intArrayOf(
        R.id.widget_weekday_1,
        R.id.widget_weekday_2,
        R.id.widget_weekday_3,
        R.id.widget_weekday_4,
        R.id.widget_weekday_5,
        R.id.widget_weekday_6,
        R.id.widget_weekday_7,
    ).forEach { views.setTextViewTextSize(it, sp, scale.weekdaySp) }

    views.setTextViewTextSize(R.id.widget_selected_label, sp, scale.selectedLabelSp)
    views.setTextViewTextSize(R.id.widget_selected_date, sp, scale.selectedDateSp)
    views.setTextViewTextSize(R.id.widget_empty, sp, scale.emptySp)
    views.setTextViewTextSize(R.id.widget_more, sp, scale.moreSp)
    views.setTextViewTextSize(R.id.widget_offline, sp, scale.offlineSp)

    views.setTextViewText(R.id.widget_month_label, data.monthLabel)
    views.setTextColor(R.id.widget_month_label, COLOR_PRIMARY)
    views.setTextColor(R.id.widget_refresh, accent)
    views.setTextColor(R.id.widget_selected_label, accent)
    views.setTextColor(R.id.widget_selected_date, COLOR_SECONDARY)
    views.setTextViewText(R.id.widget_selected_label, data.selectedLabel)
    views.setTextViewText(R.id.widget_selected_date, data.selectedDateFormatted)

    views.setOnClickPendingIntent(
        R.id.widget_month_label,
        openAgendaPendingIntent(context, appWidgetId),
    )
    views.setOnClickPendingIntent(
        R.id.widget_refresh,
        refreshPendingIntent(context, appWidgetId),
    )

    val blocks = listOf(
        Triple(R.id.widget_cita1_title, R.id.widget_cita1_service, R.id.widget_cita1_employee),
        Triple(R.id.widget_cita2_title, R.id.widget_cita2_service, R.id.widget_cita2_employee),
        Triple(R.id.widget_cita3_title, R.id.widget_cita3_service, R.id.widget_cita3_employee),
    )
    blocks.forEach { (titleId, serviceId, employeeId) ->
        views.setViewVisibility(titleId, View.GONE)
        views.setViewVisibility(serviceId, View.GONE)
        views.setViewVisibility(employeeId, View.GONE)
        views.setTextColor(titleId, COLOR_PRIMARY)
        views.setTextColor(serviceId, accent)
        views.setTextColor(employeeId, COLOR_SECONDARY)
        views.setTextViewTextSize(titleId, sp, scale.citaTitleSp)
        views.setTextViewTextSize(serviceId, sp, scale.citaServiceSp)
        views.setTextViewTextSize(employeeId, sp, scale.citaEmployeeSp)
    }
    views.setViewVisibility(R.id.widget_empty, View.GONE)
    views.setViewVisibility(R.id.widget_more, View.GONE)
    views.setViewVisibility(
        R.id.widget_offline,
        if (data.offline) View.VISIBLE else View.GONE,
    )

    when {
        data.needsLogin -> {
            views.setTextViewText(
                R.id.widget_empty,
                "Abrí Lunaru para iniciar sesión.",
            )
            views.setTextColor(R.id.widget_empty, COLOR_SECONDARY)
            views.setViewVisibility(R.id.widget_empty, View.VISIBLE)
            views.setOnClickPendingIntent(
                R.id.widget_empty,
                openAppPendingIntent(context, appWidgetId),
            )
        }
        data.needsBusiness -> {
            views.setTextViewText(
                R.id.widget_empty,
                "Elegí un negocio en Lunaru para ver su agenda.",
            )
            views.setTextColor(R.id.widget_empty, COLOR_SECONDARY)
            views.setViewVisibility(R.id.widget_empty, View.VISIBLE)
            views.setOnClickPendingIntent(
                R.id.widget_empty,
                openAppPendingIntent(context, appWidgetId),
            )
        }
        data.dayCitas.isEmpty() -> {
            views.setTextViewText(R.id.widget_empty, "Sin citas")
            views.setTextColor(R.id.widget_empty, COLOR_SECONDARY)
            views.setViewVisibility(R.id.widget_empty, View.VISIBLE)
        }
        else -> {
            val maxCitas = scale.maxCitas
            val shown = data.dayCitas.take(maxCitas)
            shown.forEachIndexed { index, cita ->
                val (titleId, serviceId, employeeId) = blocks[index]
                views.setTextViewText(titleId, "${cita.hora} · ${cita.cliente}")
                views.setTextViewText(serviceId, cita.servicio)
                views.setTextViewText(employeeId, cita.empleado.ifBlank { "Sin asignar" })
                views.setViewVisibility(titleId, View.VISIBLE)
                views.setViewVisibility(serviceId, View.VISIBLE)
                views.setViewVisibility(employeeId, View.VISIBLE)
            }
            if (data.dayCitas.size > maxCitas) {
                views.setTextViewText(
                    R.id.widget_more,
                    "+${data.dayCitas.size - maxCitas} más",
                )
                views.setTextColor(R.id.widget_more, COLOR_SECONDARY)
                views.setViewVisibility(R.id.widget_more, View.VISIBLE)
            }
        }
    }

    // La grilla se llena desde un RemoteViewsService para que el launcher no
    // tenga que manejar una acción separada por cada fecha.
    val serviceIntent = Intent(context, CitasCalendarService::class.java).apply {
        putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
    }
    views.setRemoteAdapter(R.id.widget_calendar_grid, serviceIntent)
    views.setPendingIntentTemplate(
        R.id.widget_calendar_grid,
        selectDayTemplate(context, appWidgetId),
    )

    manager.updateAppWidget(appWidgetId, views)
    manager.notifyAppWidgetViewDataChanged(appWidgetId, R.id.widget_calendar_grid)
}

private fun widgetScale(manager: AppWidgetManager, appWidgetId: Int, rows: Int): WidgetScale {
    val options = manager.getAppWidgetOptions(appWidgetId)
    val minHeight = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, 0)
    val maxHeight = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, 0)
    Log.d(
        TAG,
        "Opciones widget $appWidgetId: " +
            options.keySet().joinToString { "$it=${options.get(it)}" },
    )
    val heightDp = when {
        maxHeight > 0 -> maxHeight
        minHeight > 0 -> minHeight
        else -> 170
    }
    return WidgetScale.fromHeight(heightDp, rows)
}

private fun openAgendaPendingIntent(context: Context, appWidgetId: Int): PendingIntent {
    val intent = Intent(context, MainActivity::class.java).apply {
        flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        putExtra("navigate_to", "citas")
    }
    return PendingIntent.getActivity(
        context,
        appWidgetId + 1000,
        intent,
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )
}

private fun openAppPendingIntent(context: Context, appWidgetId: Int): PendingIntent {
    val intent = Intent(context, MainActivity::class.java).apply {
        flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
    }
    return PendingIntent.getActivity(
        context,
        appWidgetId + 1500,
        intent,
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )
}

private fun refreshPendingIntent(context: Context, appWidgetId: Int): PendingIntent {
    val intent = Intent(context, CitasWidgetReceiver::class.java).apply {
        action = ACTION_REFRESH
        putExtra(EXTRA_APPWIDGET_ID, appWidgetId)
    }
    return PendingIntent.getBroadcast(
        context,
        appWidgetId + 2000,
        intent,
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )
}

private fun selectDayTemplate(context: Context, appWidgetId: Int): PendingIntent {
    val intent = Intent(context, CitasWidgetReceiver::class.java).apply {
        action = ACTION_SELECT_DAY
        putExtra(EXTRA_APPWIDGET_ID, appWidgetId)
    }
    val mutableFlag = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        PendingIntent.FLAG_MUTABLE
    } else {
        0
    }
    return PendingIntent.getBroadcast(
        context,
        appWidgetId + 3000,
        intent,
        PendingIntent.FLAG_UPDATE_CURRENT or mutableFlag,
    )
}

// --- Carga de datos ---

private suspend fun loadWidgetData(
    context: Context,
    cacheOnly: Boolean = false,
): WidgetData {
    val store = WidgetStore(context)
    val startupCache = StartupCache(context)
    // Local formatters: SimpleDateFormat no es thread-safe y el widget puede
    // actualizarse desde más de un hilo.
    val sdfMonthKey = SimpleDateFormat("yyyy-MM", Locale.US)
    val sdfDate = SimpleDateFormat("yyyy-MM-dd", Locale.US)
    val sdfMonthLabel = SimpleDateFormat("MMMM yyyy", Locale("es", "ES"))
    val sdfDayLabel = SimpleDateFormat("EEE d MMM", Locale("es", "ES"))
    val sdfLongDate = SimpleDateFormat("d 'de' MMMM", Locale("es", "ES"))
    val todayCal = Calendar.getInstance()
    val monthKey = sdfMonthKey.format(todayCal.time)
    val shownCal = (todayCal.clone() as Calendar).apply { set(Calendar.DAY_OF_MONTH, 1) }
    val monthLabel = sdfMonthLabel.format(shownCal.time).replaceFirstChar { it.uppercase() }
    val todayStr = sdfDate.format(todayCal.time)
    // 0 = lunes ... 6 = domingo, igual que el calendario de la app.
    val firstDayOffset = (shownCal.get(Calendar.DAY_OF_WEEK) - Calendar.MONDAY + 7) % 7
    val daysInMonth = shownCal.getActualMaximum(Calendar.DAY_OF_MONTH)

    var selectedDate = store.selectedDate.takeIf { it.startsWith("$monthKey-") } ?: todayStr
    if (runCatching { sdfDate.parse(selectedDate) }.getOrNull() == null) {
        selectedDate = todayStr
    }
    val selectedDateValue = runCatching { sdfDate.parse(selectedDate) }.getOrNull() ?: todayCal.time
    val selectedLabel = if (selectedDate == todayStr) {
        "HOY"
    } else {
        sdfDayLabel.format(selectedDateValue).uppercase(Locale("es", "ES"))
    }
    val selectedDateFormatted = sdfLongDate.format(selectedDateValue).replaceFirstChar { it.uppercase() }

    val baseData = WidgetData(
        monthKey = monthKey,
        monthLabel = monthLabel,
        firstDayOffset = firstDayOffset,
        daysInMonth = daysInMonth,
        selectedDate = selectedDate,
        selectedLabel = selectedLabel,
        selectedDateFormatted = selectedDateFormatted,
        accent = AppAccent.fromKey(startupCache.lastAccent()),
        todayStr = todayStr,
    )

    val user = try {
        FirebaseAuth.getInstance().currentUser
    } catch (e: Exception) {
        Log.w(TAG, "Firebase Auth no disponible", e)
        null
    }
    if (user == null) {
        return baseData.copy(needsLogin = true)
    }

    val isAdmin = startupCache.role(user.uid) == "admin"
    val negocioId = if (isAdmin) startupCache.lastNegocioId() else user.uid
    if (negocioId.isNullOrBlank()) {
        return baseData.copy(needsBusiness = true)
    }

    var citas: List<WidgetCita> = emptyList()
    var accentKey = startupCache.accent(negocioId) ?: startupCache.lastAccent()
    var offline = false

    if (cacheOnly) {
        val cached = store.loadCache(negocioId, monthKey)
        if (cached != null) {
            return baseData.copy(
                occupiedDates = cached.map { it.fecha }.toSet(),
                dayCitas = cached
                    .filter { it.fecha == selectedDate }
                    .sortedBy { horaEnMinutos(it.hora) },
                accent = AppAccent.fromKey(accentKey),
            )
        }
    }

    try {
        val firestore = FirebaseFirestore.getInstance()
        val start = "$monthKey-01"
        val endCal = (shownCal.clone() as Calendar).apply {
            add(Calendar.MONTH, 1)
            set(Calendar.DAY_OF_MONTH, 1)
        }
        val end = sdfDate.format(endCal.time)

        val snapshot = firestore
            .collection("negocios")
            .document(negocioId)
            .collection("citas")
            .whereGreaterThanOrEqualTo("fecha", start)
            .whereLessThan("fecha", end)
            .get()
            .await()

        citas = snapshot.documents.mapNotNull { doc ->
            doc.toObject(Cita::class.java)?.let { cita ->
                WidgetCita(
                    fecha = cita.fecha,
                    hora = cita.hora,
                    cliente = cita.clienteNombre,
                    servicio = cita.servicio,
                    empleado = cita.empleadoNombre,
                )
            }
        }

        // El acento viaja en la configuración para que el widget también lo
        // reciba si el color se cambió desde otro teléfono del negocio.
        val configDoc = firestore
            .collection("negocios")
            .document(negocioId)
            .collection("configuracion")
            .document("notificaciones")
            .get()
            .await()
        configDoc.getString("themeAccent")?.takeIf { it.isNotBlank() }?.let { key ->
            accentKey = key
            startupCache.saveAccent(negocioId, key)
        }

        store.saveCache(negocioId, monthKey, citas)
    } catch (e: Exception) {
        Log.w(TAG, "No se pudo cargar el widget; usando caché", e)
        offline = true
        citas = store.loadCache(negocioId, monthKey) ?: emptyList()
    }

    return baseData.copy(
        occupiedDates = citas.map { it.fecha }.toSet(),
        dayCitas = citas
            .filter { it.fecha == selectedDate }
            .sortedBy { horaEnMinutos(it.hora) },
        accent = AppAccent.fromKey(accentKey),
        offline = offline,
    )
}

// --- Utilidades ---

internal fun contrastingTextColor(argb: Int): Int {
    val luminance = AndroidColor.luminance(argb)
    val whiteContrast = 1.05f / (luminance + 0.05f)
    val blackContrast = (luminance + 0.05f) / 0.05f
    return if (whiteContrast >= blackContrast) {
        AndroidColor.WHITE
    } else {
        AndroidColor.BLACK
    }
}

internal fun horaEnMinutos(hora: String): Int {
    val isPm = hora.contains("PM", ignoreCase = true)
    val cleanTime = hora.replace("AM", "", ignoreCase = true)
        .replace("PM", "", ignoreCase = true)
        .trim()
    val parts = cleanTime.split(":")
    val h = parts.getOrNull(0)?.toIntOrNull() ?: 0
    val m = parts.getOrNull(1)?.toIntOrNull() ?: 0
    val absoluteHour = if (isPm) {
        if (h == 12) 12 else h + 12
    } else {
        if (h == 12) 0 else h
    }
    return (absoluteHour * 60) + m
}
