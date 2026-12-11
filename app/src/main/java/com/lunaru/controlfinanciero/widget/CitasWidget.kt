package com.lunaru.controlfinanciero.widget

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Build
import android.util.Log
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.edit
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.LocalSize
import androidx.glance.action.ActionParameters
import androidx.glance.action.actionParametersOf
import androidx.glance.action.actionStartActivity
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.action.ActionCallback
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.appwidget.updateAll
import androidx.glance.background
import androidx.glance.layout.*
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextAlign
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.lunaru.controlfinanciero.MainActivity
import com.lunaru.controlfinanciero.data.Cita
import com.lunaru.controlfinanciero.data.StartupCache
import com.lunaru.controlfinanciero.ui.theme.AppAccent
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import org.json.JSONArray
import org.json.JSONObject

private const val TAG = "CitasWidget"
private const val KEY_DATE = "date"
private const val KEY_DELTA = "delta"

// --- Modelos ligeros del widget ---

private data class WidgetCita(
    val fecha: String,
    val hora: String,
    val cliente: String,
    val servicio: String,
    val empleado: String,
)

private data class WidgetData(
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

// --- Estado persistido del widget ---

private class WidgetStore(context: Context) {
    private val prefs = context.getSharedPreferences("lunaru_widget_prefs", Context.MODE_PRIVATE)

    var monthOffset: Int
        get() = prefs.getInt("month_offset", 0)
        set(value) {
            prefs.edit { putInt("month_offset", value) }
        }

    var selectedDate: String
        get() = prefs.getString("selected_date", "") ?: ""
        set(value) {
            prefs.edit { putString("selected_date", value) }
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
        prefs.edit {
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

}

// --- Widget ---

class CitasWidget : GlanceAppWidget() {
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val data = loadWidgetData(context)
        provideContent {
            WidgetContent(data)
        }
    }
}

class CitasWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = CitasWidget()

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        val shouldRefresh = intent.action in setOf(
            Intent.ACTION_DATE_CHANGED,
            Intent.ACTION_TIME_CHANGED,
            Intent.ACTION_TIMEZONE_CHANGED,
            Intent.ACTION_BOOT_COMPLETED,
        )
        if (!shouldRefresh) return
        if (intent.action == Intent.ACTION_DATE_CHANGED) {
            // Al cambiar el día, el widget vuelve a mostrar "hoy" si estaba en
            // el mes actual. Si el usuario estaba mirando otro mes, se elige el
            // primer día de ese mes.
            WidgetStore(context).selectedDate = ""
        }
        val pendingResult = goAsync()
        MainScope().launch {
            try {
                CitasWidget().updateAll(context)
            } catch (e: Exception) {
                Log.e(TAG, "No se pudo actualizar el widget", e)
            } finally {
                pendingResult.finish()
            }
        }
    }
}

class RefreshCitasWidgetCallback : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        // Siempre se intenta leer de Firestore; si falla, loadWidgetData usa la
        // caché del mes que ya estaba guardada.
        CitasWidget().updateAll(context)
    }
}

class ChangeMonthCallback : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        val delta = parameters[ActionParameters.Key<Int>(KEY_DELTA)] ?: 1
        val store = WidgetStore(context)
        store.monthOffset = store.monthOffset + delta
        store.selectedDate = ""
        CitasWidget().updateAll(context)
    }
}

class SelectDayCallback : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        val date = parameters[ActionParameters.Key<String>(KEY_DATE)] ?: return
        WidgetStore(context).selectedDate = date
        CitasWidget().updateAll(context)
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
        CitasWidget().updateAll(context)
    } catch (e: Exception) {
        Log.w(TAG, "No se pudo refrescar el widget", e)
    }
}

// --- Carga de datos ---

private suspend fun loadWidgetData(context: Context): WidgetData {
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
    val shownCal = (todayCal.clone() as Calendar).apply { add(Calendar.MONTH, store.monthOffset) }
    val monthKey = sdfMonthKey.format(shownCal.time)
    val monthLabel = sdfMonthLabel.format(shownCal.time).replaceFirstChar { it.uppercase() }
    val todayStr = sdfDate.format(todayCal.time)
    val firstDayOffset = (shownCal.clone() as Calendar).apply {
        set(Calendar.DAY_OF_MONTH, 1)
    }.get(Calendar.DAY_OF_WEEK) - 1
    val daysInMonth = shownCal.getActualMaximum(Calendar.DAY_OF_MONTH)
    val currentMonthKey = sdfMonthKey.format(todayCal.time)

    var selectedDate = store.selectedDate
    if (selectedDate.isBlank() || !selectedDate.startsWith(monthKey)) {
        selectedDate = if (monthKey == currentMonthKey) todayStr else "$monthKey-01"
        store.selectedDate = selectedDate
    }
    val selectedCal = runCatching { sdfDate.parse(selectedDate) }.getOrNull() ?: Date()
    val selectedLabel = if (selectedDate == todayStr) "HOY" else sdfDayLabel.format(selectedCal).uppercase()
    val selectedDateFormatted = sdfLongDate.format(selectedCal).replaceFirstChar { it.uppercase() }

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

// --- Interfaz del widget ---

@androidx.compose.runtime.Composable
private fun WidgetContent(data: WidgetData) {
    // El widget siempre usa fondo oscuro, así que tomamos la variante brillante
    // del acento (la misma que usa el tema oscuro de la app).
    val accentColor = data.accent.darkPrimary
    val accentTextColor = contrastingTextColor(accentColor)
    val background = androidx.compose.ui.graphics.Color(0xFF171717)
    val primaryText = androidx.compose.ui.graphics.Color(0xFFFAFAFA)
    val secondaryText = androidx.compose.ui.graphics.Color(0xFFA1A1AA)
    val divider = androidx.compose.ui.graphics.Color(0xFF3F3F46)

    // En 4x2 mostramos 2 citas; si el launcher lo agranda, damos espacio a 3.
    val maxCitas = if (LocalSize.current.height >= 170.dp) 3 else 2

    Column(
        modifier = GlanceModifier
            .fillMaxSize()
            .background(ColorProvider(background))
            .cornerRadius(24.dp)
            .padding(8.dp),
    ) {
        Row(
            modifier = GlanceModifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                modifier = GlanceModifier.defaultWeight(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "‹",
                    modifier = GlanceModifier
                        .clickable(
                            actionRunCallback<ChangeMonthCallback>(
                                actionParametersOf(ActionParameters.Key<Int>(KEY_DELTA) to -1),
                            ),
                        )
                        .padding(horizontal = 4.dp),
                    style = TextStyle(color = ColorProvider(secondaryText), fontSize = 16.sp, fontWeight = FontWeight.Bold),
                )
                Text(
                    text = data.monthLabel,
                    modifier = GlanceModifier
                        .clickable(actionStartActivity<MainActivity>())
                        .padding(horizontal = 2.dp),
                    style = TextStyle(color = ColorProvider(primaryText), fontSize = 13.sp, fontWeight = FontWeight.Bold),
                    maxLines = 1,
                )
                Text(
                    text = "›",
                    modifier = GlanceModifier
                        .clickable(
                            actionRunCallback<ChangeMonthCallback>(
                                actionParametersOf(ActionParameters.Key<Int>(KEY_DELTA) to 1),
                            ),
                        )
                        .padding(horizontal = 4.dp),
                    style = TextStyle(color = ColorProvider(secondaryText), fontSize = 16.sp, fontWeight = FontWeight.Bold),
                )
            }
            Text(
                text = "↻",
                modifier = GlanceModifier
                    .clickable(actionRunCallback<RefreshCitasWidgetCallback>())
                    .padding(3.dp),
                style = TextStyle(color = ColorProvider(accentColor), fontSize = 16.sp, fontWeight = FontWeight.Bold),
            )
        }

        Spacer(modifier = GlanceModifier.height(4.dp))

        Row(modifier = GlanceModifier.fillMaxWidth()) {
            Column(modifier = GlanceModifier.defaultWeight()) {
                Row(modifier = GlanceModifier.fillMaxWidth()) {
                    listOf("Do", "Lu", "Ma", "Mi", "Ju", "Vi", "Sá").forEach { day ->
                        Text(
                            text = day,
                            modifier = GlanceModifier.defaultWeight(),
                            style = TextStyle(
                                color = ColorProvider(secondaryText),
                                fontSize = 8.sp,
                                fontWeight = FontWeight.Medium,
                                textAlign = TextAlign.Center,
                            ),
                            maxLines = 1,
                        )
                    }
                }
                Spacer(modifier = GlanceModifier.height(1.dp))

                val cells: List<Int?> = buildList {
                    repeat(data.firstDayOffset) { add(null) }
                    for (day in 1..data.daysInMonth) add(day)
                }.let { all ->
                    val remainder = all.size % 7
                    if (remainder == 0) all else all + List(7 - remainder) { null }
                }

                cells.chunked(7).forEach { week ->
                    Row(modifier = GlanceModifier.fillMaxWidth()) {
                        week.forEach { day ->
                            if (day == null) {
                                Spacer(modifier = GlanceModifier.defaultWeight())
                            } else {
                                val dateKey = String.format(Locale.US, "%s-%02d", data.monthKey, day)
                                val isSelected = dateKey == data.selectedDate
                                val isToday = dateKey == data.todayStr
                                val hasCita = dateKey in data.occupiedDates
                                val textColor = when {
                                    isSelected -> accentTextColor
                                    isToday -> accentColor
                                    hasCita -> primaryText
                                    else -> secondaryText
                                }

                                var cellModifier = GlanceModifier
                                    .defaultWeight()
                                    .padding(horizontal = 1.dp)
                                    .clickable(
                                        actionRunCallback<SelectDayCallback>(
                                            actionParametersOf(ActionParameters.Key<String>(KEY_DATE) to dateKey),
                                        ),
                                    )
                                if (isSelected) {
                                    cellModifier = cellModifier.background(ColorProvider(accentColor)).cornerRadius(5.dp)
                                }

                                Column(
                                    modifier = cellModifier,
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                ) {
                                    Text(
                                        text = day.toString(),
                                        style = TextStyle(
                                            color = ColorProvider(textColor),
                                            fontSize = 10.sp,
                                            fontWeight = if (isSelected || isToday || hasCita) FontWeight.Bold else FontWeight.Normal,
                                            textAlign = TextAlign.Center,
                                        ),
                                        maxLines = 1,
                                    )
                                    if (hasCita) {
                                        Box(
                                            modifier = GlanceModifier
                                                .size(2.dp)
                                                .background(
                                                    ColorProvider(
                                                        if (isSelected) accentTextColor else accentColor,
                                                    ),
                                                )
                                                .cornerRadius(1.dp),
                                        ) {}
                                    }
                                }
                            }
                        }
                    }
                }
            }

            Box(
                modifier = GlanceModifier
                    .width(1.dp)
                    .fillMaxHeight()
                    .background(ColorProvider(divider)),
            ) {}

            Column(
                modifier = GlanceModifier
                    .defaultWeight()
                    .fillMaxHeight()
                    .padding(start = 8.dp),
            ) {
                Text(
                    text = data.selectedLabel,
                    style = TextStyle(
                        color = ColorProvider(accentColor),
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                    ),
                    maxLines = 1,
                )
                Text(
                    text = data.selectedDateFormatted,
                    style = TextStyle(color = ColorProvider(secondaryText), fontSize = 8.sp),
                    maxLines = 1,
                )
                Spacer(modifier = GlanceModifier.height(3.dp))

                when {
                    data.needsLogin -> Text(
                        text = "Abrí Lunaru para iniciar sesión.",
                        modifier = GlanceModifier.clickable(actionStartActivity<MainActivity>()),
                        style = TextStyle(color = ColorProvider(secondaryText), fontSize = 10.sp),
                        maxLines = 3,
                    )
                    data.needsBusiness -> Text(
                        text = "Elegí un negocio en Lunaru para ver su agenda.",
                        modifier = GlanceModifier.clickable(actionStartActivity<MainActivity>()),
                        style = TextStyle(color = ColorProvider(secondaryText), fontSize = 10.sp),
                        maxLines = 3,
                    )
                    data.dayCitas.isEmpty() -> Text(
                        text = "Sin citas",
                        style = TextStyle(color = ColorProvider(secondaryText), fontSize = 10.sp),
                        maxLines = 1,
                    )
                    else -> {
                        data.dayCitas.take(maxCitas).forEach { cita ->
                            Column(modifier = GlanceModifier.padding(bottom = 3.dp)) {
                                Text(
                                    text = "${cita.hora} · ${cita.cliente}",
                                    style = TextStyle(
                                        color = ColorProvider(primaryText),
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold,
                                    ),
                                    maxLines = 1,
                                )
                                Text(
                                    text = cita.servicio,
                                    style = TextStyle(color = ColorProvider(accentColor), fontSize = 9.sp),
                                    maxLines = 1,
                                )
                                Text(
                                    text = cita.empleado.ifBlank { "Sin asignar" },
                                    style = TextStyle(color = ColorProvider(secondaryText), fontSize = 9.sp),
                                    maxLines = 1,
                                )
                            }
                        }
                        if (data.dayCitas.size > maxCitas) {
                            Text(
                                text = "+${data.dayCitas.size - maxCitas} más",
                                style = TextStyle(color = ColorProvider(secondaryText), fontSize = 9.sp),
                                maxLines = 1,
                            )
                        }
                    }
                }

                if (data.offline) {
                    Spacer(modifier = GlanceModifier.height(2.dp))
                    Text(
                        text = "Sin conexión",
                        style = TextStyle(color = ColorProvider(secondaryText), fontSize = 8.sp),
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

// --- Utilidades ---

private fun contrastingTextColor(background: androidx.compose.ui.graphics.Color): androidx.compose.ui.graphics.Color {
    val luminance = background.luminance()
    val whiteContrast = 1.05f / (luminance + 0.05f)
    val blackContrast = (luminance + 0.05f) / 0.05f
    return if (whiteContrast >= blackContrast) {
        androidx.compose.ui.graphics.Color.White
    } else {
        androidx.compose.ui.graphics.Color.Black
    }
}

private fun horaEnMinutos(hora: String): Int {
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
