package com.lunaru.controlfinanciero.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.core.net.toUri
import androidx.core.graphics.toColorInt
import android.content.res.Configuration
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Message
import androidx.compose.material.icons.automirrored.filled.*
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.TabRowDefaults.tabIndicatorOffset
import androidx.compose.material3.*
import androidx.compose.material3.MenuAnchorType
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.lunaru.controlfinanciero.data.*
import com.lunaru.controlfinanciero.ui.components.ConfirmDeleteDialog
import com.lunaru.controlfinanciero.ui.components.DatePickerDialogCustom
import com.lunaru.controlfinanciero.util.DurationFormat
import com.lunaru.controlfinanciero.ui.components.MonthCalendarGrid
import com.lunaru.controlfinanciero.ui.components.appTextFieldColors
import com.lunaru.controlfinanciero.viewmodel.SaaSViewModel
import kotlinx.coroutines.launch
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.*
import com.lunaru.controlfinanciero.ui.theme.AppTheme

@Composable
fun AppointmentCard(
    appointment: Cita,
    employees: List<Empleado>,
    cardBgColor: Color,
    borderColor: Color,
    mainTextColor: Color,
    secondaryTextColor: Color,
    localConfig: SaaSConfig,
    negocio: Negocio?,
    context: android.content.Context,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    readOnly: Boolean = false,
) {
    Box(modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)) {
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .testTag("appointment_card"),
            colors = CardDefaults.cardColors(containerColor = cardBgColor),
            border = BorderStroke(1.dp, borderColor),
            shape = RoundedCornerShape(24.dp)
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer,
                        shape = RoundedCornerShape(AppTheme.dimens.chipRadius)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.AccessTime,
                                contentDescription = "Hora",
                                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "${appointment.hora} (${DurationFormat.format(appointment.duracion)})",
                                style = AppTheme.typography.amountSmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        }
                    }

                    // Action bar icons (Delete, Edit) — hidden in admin review mode
                    if (!readOnly) {
                        Row {
                            IconButton(onClick = onEdit) {
                                Icon(
                                    imageVector = Icons.Default.Edit,
                                    contentDescription = "Editar Cita",
                                    tint = secondaryTextColor,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            IconButton(onClick = onDelete) {
                                Icon(
                                    imageVector = Icons.Default.Delete,
                                    contentDescription = "Eliminar Cita",
                                    tint = MaterialTheme.colorScheme.error,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }
                }

                Text(
                    text = appointment.clienteNombre,
                    style = AppTheme.typography.cardTitle,
                    color = mainTextColor,
                    modifier = Modifier.padding(top = 10.dp)
                )

                Text(
                    text = "Servicio: ${appointment.servicio}",
                    style = AppTheme.typography.meta,
                    color = secondaryTextColor,
                    modifier = Modifier.padding(top = 2.dp)
                )

                if (appointment.clienteCelular.isNotBlank()) {
                    Text(
                        text = "Celular: ${appointment.clienteCelular}",
                        style = AppTheme.typography.meta,
                        color = secondaryTextColor,
                        modifier = Modifier.padding(top = 2.dp)
                    )
                }

                if (appointment.empleadoNombre.isNotBlank()) {
                    val empColor = getEmployeeColor(appointment.empleadoId, employees)
                    Surface(
                        color = empColor.copy(alpha = 0.1f),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.padding(top = 8.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(8.dp)
                                    .clip(CircleShape)
                                    .background(empColor)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Atendido por: ${appointment.empleadoNombre}",
                                style = AppTheme.typography.badge,
                                color = empColor
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                // RECORDATORIO WHATSAPP BUTTON WITH INJECTED VARIABLES
                Button(
                    onClick = {
                        val template = localConfig.whatsappTemplate
                        val localName = negocio?.nombreLocal ?: "Salón de Estética"

                        val formattedDate = try {
                            val parsed = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).parse(appointment.fecha)
                            SimpleDateFormat("dd/MM/yyyy", Locale.getDefault()).format(parsed!!)
                        } catch (_: Exception) {
                            appointment.fecha
                        }

                        val formattedMsg = template
                            .replace("{nombre_del_local}", localName)
                            .replace("{fecha_cita}", formattedDate)
                            .replace("{hora_cita}", appointment.hora)

                        val encodedText = Uri.encode(formattedMsg)
                        val celularLimpio = appointment.clienteCelular.replace(" ", "").replace("-", "")

                        val intent = Intent(Intent.ACTION_VIEW).apply {
                            data = "https://wa.me/$celularLimpio?text=$encodedText".toUri()
                        }
                        context.startActivity(intent)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = AppTheme.colors.whatsapp),
                    shape = RoundedCornerShape(AppTheme.dimens.chipRadius),
                    contentPadding = PaddingValues(vertical = 12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.Message,
                        contentDescription = "WhatsApp"
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Enviar Recordatorio WhatsApp", style = AppTheme.typography.buttonLabel, color = Color.White)
                }
            }
        }
    }
}

data class AppointmentLayout(val cita: Cita, val column: Int, val totalColumns: Int)

fun computeLayout(appointments: List<Cita>): List<AppointmentLayout> {
    if (appointments.isEmpty()) return emptyList()

    val parsed = appointments.asSequence().map { cita ->
        val (h, m) = parseTime(cita.hora)
        val start = (h * 60) + m
        Triple(cita, start, start + cita.duracion)
    }.sortedBy { it.second }.toList()

    val layouts = mutableListOf<AppointmentLayout>()
    var currentCluster = mutableListOf<Triple<Cita, Int, Int>>()
    var clusterEnd = -1

    fun processCluster(cluster: List<Triple<Cita, Int, Int>>) {
        if (cluster.isEmpty()) return
        val columns = mutableListOf<Int>()
        val clusterLayouts = mutableListOf<Pair<Cita, Int>>()
        
        for (item in cluster) {
            var colIndex = -1
            for (i in columns.indices) {
                if (item.second >= columns[i]) {
                    colIndex = i
                    columns[i] = item.third
                    break
                }
            }
            if (colIndex == -1) {
                colIndex = columns.size
                columns.add(item.third)
            }
            clusterLayouts.add(item.first to colIndex)
        }
        
        val totalCols = columns.size
        clusterLayouts.forEach { (cita, col) ->
            layouts.add(AppointmentLayout(cita, col, totalCols))
        }
    }

    for (item in parsed) {
        if (item.second >= clusterEnd) {
            processCluster(currentCluster)
            currentCluster = mutableListOf(item)
            clusterEnd = item.third
        } else {
            currentCluster.add(item)
            clusterEnd = maxOf(clusterEnd, item.third)
        }
    }
    processCluster(currentCluster)

    return layouts
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun DayTimelineView(
    selectedDateStr: String,
    appointments: List<Cita>,
    employees: List<Empleado>,
    onDateSelected: (String) -> Unit,
    onEdit: (Cita) -> Unit,
    onDelete: (Cita) -> Unit,
    readOnly: Boolean = false,
) {
    val sdfDate = remember { SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()) }
    val hours = (7..22).toList() // From 7 AM to 10 PM
    
    val scrollState = rememberScrollState()
    val lazyRowState = rememberLazyListState()
    val layouts = remember(appointments) { computeLayout(appointments) }
    
    val mainTextColor = MaterialTheme.colorScheme.onSurface
    val secondaryTextColor = MaterialTheme.colorScheme.onSurfaceVariant

    // Auto-scroll to selected date in mini calendar
    LaunchedEffect(selectedDateStr) {
        val today = Calendar.getInstance()
        var selectedIndex = -1
        for (index in 0 until 30) {
            val day = (today.clone() as Calendar).apply { add(Calendar.DAY_OF_YEAR, index - 7) }
            if (sdfDate.format(day.time) == selectedDateStr) {
                selectedIndex = index
                break
            }
        }
        if (selectedIndex != -1) {
            lazyRowState.animateScrollToItem(selectedIndex, -100) // Offset to center it a bit
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        // Horizontal date selector (Mini Calendar)
        LazyRow(
            state = lazyRowState,
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 8.dp),
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            val today = Calendar.getInstance()
            items(30) { index ->
                val day = (today.clone() as Calendar).apply { add(Calendar.DAY_OF_YEAR, index - 7) }
                val dateStr = sdfDate.format(day.time)
                val isSelected = dateStr == selectedDateStr
                
                Column(
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .background(if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant)
                        .clickable { onDateSelected(dateStr) }
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = SimpleDateFormat("EEE", Locale("es", "ES")).format(day.time).uppercase(),
                        fontSize = 10.sp,
                        color = if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = day[Calendar.DAY_OF_MONTH].toString(),
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }

        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

        // Timeline
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .padding(bottom = 80.dp)
                .verticalScroll(scrollState)
        ) {
            val totalAvailableWidth = this.maxWidth - 70.dp - 24.dp
            val rowHeight = 40.dp // 15 min = 40dp (so 1 hour = 160dp)

            Column {
                hours.forEach { hour ->
                    for (minute in listOf(0, 15, 30, 45)) {
                        val displayHour = if (hour > 12) hour - 12 else if (hour == 0) 12 else hour
                        val amPm = if (hour >= 12) "PM" else "AM"
                        
                        Row(
                            modifier = Modifier
                                .height(rowHeight)
                                .fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = String.format(Locale.getDefault(), "%02d:%02d %s", displayHour, minute, amPm),
                                fontSize = 10.sp,
                                color = if (minute == 0) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                                modifier = Modifier
                                    .width(70.dp)
                                    .padding(start = 8.dp)
                            )
                            Box(
                                modifier = Modifier
                                    .fillMaxHeight()
                                    .weight(1f)
                                    .padding(end = 16.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                HorizontalDivider(
                                    color = if (minute == 0) MaterialTheme.colorScheme.outlineVariant else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.3f)
                                )
                            }
                        }
                    }
                }
            }

            // Appointments overlay
            layouts.forEach { layout ->
                val cita = layout.cita
                val (startHour, startMin) = parseTime(cita.hora)
                if (startHour in (7..22)) {
                    val pixelPerMinute = rowHeight.value / 15f
                    val topOffset = ((startHour - 7) * 60 + startMin) * pixelPerMinute + (rowHeight.value / 2)
                    val height = cita.duracion * pixelPerMinute

                    val cardWidth = totalAvailableWidth / layout.totalColumns
                    val xOffset = 70.dp + (cardWidth * layout.column)
                    
                    val empColor = remember(cita.empleadoId, employees) { getEmployeeColor(cita.empleadoId, employees) }

                    Card(
                        modifier = Modifier
                            .padding(end = 2.dp)
                            .offset(x = xOffset, y = topOffset.dp)
                            .height(height.dp)
                            .width(cardWidth)
                            .then(
                                if (readOnly) {
                                    Modifier
                                } else {
                                    Modifier.combinedClickable(
                                        onClick = { onEdit(cita) },
                                        onLongClick = { onDelete(cita) }
                                    )
                                }
                            ),
                        colors = CardDefaults.cardColors(
                            containerColor = empColor.copy(alpha = 0.2f)
                        ),
                        shape = RoundedCornerShape(8.dp),
                        border = BorderStroke(1.dp, empColor)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(horizontal = 8.dp, vertical = 6.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp, Alignment.Top)
                        ) {
                            Text(
                                text = cita.clienteNombre,
                                fontSize = if (cita.duracion >= 60) 16.sp else 13.sp,
                                fontWeight = FontWeight.Bold,
                                color = mainTextColor,
                                lineHeight = if (cita.duracion >= 60) 20.sp else 16.sp,
                                maxLines = if (cita.duracion >= 120) 4 else if (cita.duracion >= 60) 2 else 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = cita.servicio,
                                fontSize = if (cita.duracion >= 60) 14.sp else 11.sp,
                                color = secondaryTextColor,
                                lineHeight = if (cita.duracion >= 60) 18.sp else 14.sp,
                                maxLines = if (cita.duracion >= 120) 3 else if (cita.duracion >= 60) 2 else 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (cita.empleadoNombre.isNotBlank() && cita.duracion >= 30) {
                                Text(
                                    text = cita.empleadoNombre.uppercase(),
                                    fontSize = if (cita.duracion >= 60) 11.sp else 9.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = empColor,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun getEmployeeColor(employeeId: String, employees: List<Empleado>): Color {
    if (employeeId.isEmpty()) return Color(0xFF94A3B8) // Gray if none
    val emp = employees.find { it.id == employeeId }
    if (emp != null) {
        return try {
            Color(emp.color.toColorInt())
        } catch (e: Exception) {
            Color(0xFF2563EB)
        }
    }
    // Fallback hashing if not found
    val fallbackColors = listOf(
        Color(0xFF2563EB), Color(0xFF16A34A), Color(0xFF0D9488),
        Color(0xFF0891B2), Color(0xFF0284C7), Color(0xFF059669),
        Color(0xFF4F46E5), Color(0xFF7C3AED), Color(0xFF9333EA)
    )
    val index = kotlin.math.abs(employeeId.hashCode()) % fallbackColors.size
    return fallbackColors[index]
}

internal fun parseTime(timeStr: String): Pair<Int, Int> =
    com.lunaru.controlfinanciero.notification.NotificationScheduler.parseHourMinute(timeStr) ?: (10 to 0)

