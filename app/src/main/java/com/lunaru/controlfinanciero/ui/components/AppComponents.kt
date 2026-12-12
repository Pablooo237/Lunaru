package com.lunaru.controlfinanciero.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

/** Shared OutlinedTextField colors (theme-based). */
@Composable
fun appTextFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedTextColor = MaterialTheme.colorScheme.onSurface,
    unfocusedTextColor = MaterialTheme.colorScheme.onSurface,
    focusedBorderColor = MaterialTheme.colorScheme.primary,
    unfocusedBorderColor = MaterialTheme.colorScheme.outline
)

/** Shared destructive-confirmation dialog (delete flows). */
@Composable
fun ConfirmDeleteDialog(
    message: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Confirmar Eliminación") },
        text = { Text(message) },
        confirmButton = {
            TextButton(
                onClick = onConfirm,
                colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)
            ) {
                Text("Eliminar")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancelar")
            }
        }
    )
}

/** Month calendar picker grid (days of month, with optional appointment dots). */
@Composable
fun MonthCalendarGrid(
    selectedDateStr: String,
    onDateSelected: (String) -> Unit,
    hasAppointmentsForDate: (String) -> Boolean,
    modifier: Modifier = Modifier,
) {
    val textMain = MaterialTheme.colorScheme.onSurface
    val textSecondary = MaterialTheme.colorScheme.onSurfaceVariant

    var currentCalendar by remember(selectedDateStr) {
        mutableStateOf(
            Calendar.getInstance().apply {
                runCatching {
                    SimpleDateFormat("yyyy-MM-dd", Locale.getDefault())
                        .parse(selectedDateStr)
                        ?.let { time = it }
                }
            }
        )
    }
    val sdfMonthName = remember { SimpleDateFormat("MMMM yyyy", Locale("es", "ES")) }
    val sdfDate = remember { SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()) }
    val todayStr = sdfDate.format(Date())

    val daysOfWeek = listOf("Lu", "Ma", "Mi", "Ju", "Vi", "Sá", "Do")

    // Generate days of month
    val daysInMonth = remember(currentCalendar.timeInMillis) {
        val list = mutableListOf<Date?>()
        val tempCal = currentCalendar.clone() as Calendar
        tempCal[Calendar.DAY_OF_MONTH] = 1
        // 0 = lunes ... 6 = domingo, para que la semana empiece en lunes.
        val offset = (tempCal.get(Calendar.DAY_OF_WEEK) - Calendar.MONDAY + 7) % 7

        // Add empty slots before start of month
        repeat(offset) {
            list.add(null)
        }

        val totalDays = tempCal.getActualMaximum(Calendar.DAY_OF_MONTH)
        for (day in 1..totalDays) {
            tempCal[Calendar.DAY_OF_MONTH] = day
            list.add(tempCal.time)
        }
        list
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 6.dp)
    ) {
        // Calendar Header: Month Name + Navigation Arrows
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = sdfMonthName.format(currentCalendar.time).replaceFirstChar { it.uppercase() },
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
                color = textMain
            )

            Row {
                IconButton(onClick = {
                    val newCal = currentCalendar.clone() as Calendar
                    newCal.add(Calendar.MONTH, -1)
                    currentCalendar = newCal
                }) {
                    Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = "Mes Anterior", tint = textSecondary)
                }
                IconButton(onClick = {
                    val newCal = currentCalendar.clone() as Calendar
                    newCal.add(Calendar.MONTH, 1)
                    currentCalendar = newCal
                }) {
                    Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = "Siguiente Mes", tint = textSecondary)
                }
            }
        }

        Spacer(modifier = Modifier.height(4.dp))

        // Weekdays row
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            daysOfWeek.forEach { day ->
                Text(
                    text = day,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    color = textSecondary,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        Spacer(modifier = Modifier.height(6.dp))

        // Month Days grid (6 rows max)
        val rows = daysInMonth.chunked(7)
        rows.forEach { week ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                week.forEach { date ->
                    if (date != null) {
                        val dateStr = sdfDate.format(date)
                        val isSelected = dateStr == selectedDateStr
                        val isToday = dateStr == todayStr
                        val hasAppointments = hasAppointmentsForDate(dateStr)

                        val dayCal = Calendar.getInstance().apply { time = date }
                        val dayNumStr = dayCal[Calendar.DAY_OF_MONTH].toString()

                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .aspectRatio(1f)
                                .padding(2.dp)
                                .clip(CircleShape)
                                .background(
                                    if (isSelected) MaterialTheme.colorScheme.primary else Color.Transparent
                                )
                                .then(
                                    if (isToday && !isSelected) {
                                        Modifier.border(
                                            1.5.dp,
                                            MaterialTheme.colorScheme.primary,
                                            CircleShape,
                                        )
                                    } else {
                                        Modifier
                                    }
                                )
                                .clickable { onDateSelected(dateStr) },
                            contentAlignment = Alignment.Center
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(
                                    text = dayNumStr,
                                    fontSize = 13.sp,
                                    fontWeight = if (isSelected || isToday) FontWeight.Bold else FontWeight.Normal,
                                    color = when {
                                        isSelected -> MaterialTheme.colorScheme.onPrimary
                                        isToday -> MaterialTheme.colorScheme.primary
                                        else -> textMain
                                    }
                                )
                                if (hasAppointments) {
                                    Box(
                                        modifier = Modifier
                                            .size(4.dp)
                                            .background(if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.primary, CircleShape)
                                            .padding(top = 1.dp)
                                    )
                                }
                            }
                        }
                    } else {
                        Spacer(modifier = Modifier.weight(1f))
                    }
                }
                // Fill up missing columns if row is short
                if (week.size < 7) {
                    for (i in week.size until 7) {
                        Spacer(modifier = Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

/** Dialog that wraps [MonthCalendarGrid] to pick a date (yyyy-MM-dd). */
@Composable
fun DatePickerDialogCustom(
    initialDateStr: String,
    onDateSelected: (String) -> Unit,
    onDismiss: () -> Unit
) {
    AppDialog(onDismissRequest = onDismiss) {
        Card(
            shape = RoundedCornerShape(24.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            modifier = Modifier
                .widthIn(max = 450.dp)
                .fillMaxWidth()
                .padding(16.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = "Seleccionar Fecha",
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.padding(bottom = 8.dp)
                )

                MonthCalendarGrid(
                    selectedDateStr = initialDateStr,
                    onDateSelected = onDateSelected,
                    hasAppointmentsForDate = { false },
                    modifier = Modifier.widthIn(max = 400.dp)
                )

                Spacer(modifier = Modifier.height(16.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    TextButton(onClick = onDismiss) {
                        Text("Cerrar", color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}
