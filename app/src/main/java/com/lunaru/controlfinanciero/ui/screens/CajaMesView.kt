package com.lunaru.controlfinanciero.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.lunaru.controlfinanciero.data.DayKey
import com.lunaru.controlfinanciero.data.DiaCaja
import com.lunaru.controlfinanciero.data.EstadoDia
import com.lunaru.controlfinanciero.data.MesCaja
import com.lunaru.controlfinanciero.ui.components.AppCard
import com.lunaru.controlfinanciero.ui.theme.AppTheme
import com.lunaru.controlfinanciero.viewmodel.CajaVista
import com.lunaru.controlfinanciero.viewmodel.SaaSViewModel
import java.text.NumberFormat

@Composable
fun CajaMesView(
    viewModel: SaaSViewModel,
    fecha: String,
    modifier: Modifier = Modifier,
) {
    val mes by viewModel.cajaMes.collectAsState()
    val formatter = rememberMoneyFormatter()

    val actual = mes
    if (actual == null || actual.mes != DayKey.month(fecha)) {
        Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator()
        }
        return
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            MonthSummary(mes = actual, formatter = formatter)
        }

        item {
            MonthCalendar(
                dias = actual.dias,
                selectedDate = fecha,
                onSelect = { dia ->
                    viewModel.setCajaFecha(dia)
                    viewModel.setCajaVista(CajaVista.DIA)
                },
            )
        }

        item {
            MonthLegend()
        }

        if (actual.faltantes.isNotEmpty()) {
            item {
                Text(
                    text = "Días sin cierre",
                    style = AppTheme.typography.sectionTitle,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }
            items(actual.faltantes, key = { "falta-${it.fecha}" }) { dia ->
                MonthAlertRow(
                    dia = dia,
                    formatter = formatter,
                    onClick = {
                        viewModel.setCajaFecha(dia.fecha)
                        viewModel.setCajaVista(CajaVista.DIA)
                    },
                )
            }
        }

        if (actual.diferencias.isNotEmpty()) {
            item {
                Text(
                    text = "Cierres con diferencia",
                    style = AppTheme.typography.sectionTitle,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }
            items(actual.diferencias, key = { "dif-${it.fecha}" }) { dia ->
                MonthAlertRow(
                    dia = dia,
                    formatter = formatter,
                    onClick = {
                        viewModel.setCajaFecha(dia.fecha)
                        viewModel.setCajaVista(CajaVista.DIA)
                    },
                )
            }
        }

        if (actual.desactualizados.isNotEmpty()) {
            item {
                Text(
                    text = "Cierres desactualizados",
                    style = AppTheme.typography.sectionTitle,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }
            items(actual.desactualizados, key = { "des-${it.fecha}" }) { dia ->
                MonthAlertRow(
                    dia = dia,
                    formatter = formatter,
                    onClick = {
                        viewModel.setCajaFecha(dia.fecha)
                        viewModel.setCajaVista(CajaVista.DIA)
                    },
                )
            }
        }

        if (actual.faltantes.isEmpty() && actual.diferencias.isEmpty() && actual.desactualizados.isEmpty()) {
            item {
                AppCard {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Default.CheckCircle,
                            contentDescription = null,
                            tint = AppTheme.colors.positive,
                        )
                        Text(
                            text = "Sin novedades este mes",
                            style = AppTheme.typography.cardTitle,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                    Text(
                        text = "No hay días con movimientos sin cierre ni cierres con diferencia.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        item { Spacer(modifier = Modifier.height(24.dp)) }
    }
}

@Composable
private fun MonthSummary(mes: MesCaja, formatter: NumberFormat) {
    AppCard {
        Text(
            text = DayKey.monthLabel(mes.mes),
            style = AppTheme.typography.sectionTitle,
            color = MaterialTheme.colorScheme.onSurface,
        )
        Spacer(modifier = Modifier.height(10.dp))
        CajaLine("Ingresos", formatCents(mes.totalIngresosCents, formatter), valueColor = AppTheme.colors.positive)
        CajaLine("Egresos", formatCents(mes.totalEgresosCents, formatter), valueColor = AppTheme.colors.negative)
        CajaDivider()
        CajaLine(
            label = "Neto total",
            value = formatCents(mes.totalIngresosCents - mes.totalEgresosCents, formatter),
            strong = true,
        )
        CajaLine(
            label = "Efectivo neto",
            value = formatCents(mes.efectivoIngresosCents - mes.efectivoEgresosCents, formatter),
            strong = true,
        )
        CajaDivider()
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            MonthMetric("Días cerrados", mes.cierresCount.toString(), Modifier.weight(1f))
            MonthMetric("Faltantes", mes.faltantes.size.toString(), Modifier.weight(1f))
            MonthMetric("Diferencias", mes.diferencias.size.toString(), Modifier.weight(1f))
        }
        if (mes.diferenciaTotalCents != 0L) {
            Spacer(modifier = Modifier.height(8.dp))
            CajaLine(
                label = "Diferencia acumulada",
                value = formatCents(mes.diferenciaTotalCents, formatter),
                valueColor = if (mes.diferenciaTotalCents > 0) AppTheme.colors.positive else AppTheme.colors.negative,
                strong = true,
            )
        }
    }
}

@Composable
private fun MonthMetric(label: String, value: String, modifier: Modifier = Modifier) {
    Column(modifier = modifier) {
        Text(
            text = label,
            style = AppTheme.typography.meta,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            text = value,
            style = AppTheme.typography.amountMedium,
            color = MaterialTheme.colorScheme.onSurface,
        )
    }
}

@Composable
private fun MonthCalendar(
    dias: List<DiaCaja>,
    selectedDate: String,
    onSelect: (String) -> Unit,
) {
    val first = dias.firstOrNull() ?: return
    val leadingBlanks = DayKey.weekdayIndex(first.fecha) // 0 = lunes
    val cells: List<DiaCaja?> = List(leadingBlanks) { null } + dias
    val weeks = cells.chunked(7)
    val dayHeaders = listOf("L", "M", "X", "J", "V", "S", "D")

    AppCard {
        Row(modifier = Modifier.fillMaxWidth()) {
            dayHeaders.forEach { header ->
                Text(
                    text = header,
                    style = AppTheme.typography.meta,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.weight(1f),
                )
            }
        }
        Spacer(modifier = Modifier.height(6.dp))
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            weeks.forEach { week ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    week.forEach { dia ->
                        if (dia == null) {
                            Box(modifier = Modifier.weight(1f).aspectRatio(1f))
                        } else {
                            MonthDayCell(
                                dia = dia,
                                selected = dia.fecha == selectedDate,
                                onClick = { onSelect(dia.fecha) },
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                    repeat(7 - week.size) {
                        Box(modifier = Modifier.weight(1f).aspectRatio(1f))
                    }
                }
            }
        }
    }
}

@Composable
private fun MonthDayCell(
    dia: DiaCaja,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val (container, content) = when (dia.estado) {
        EstadoDia.CERRADO_CUADRADO -> AppTheme.colors.positiveContainer to AppTheme.colors.onPositiveContainer
        EstadoDia.CERRADO_CON_DIFERENCIA -> AppTheme.colors.negativeContainer to AppTheme.colors.onNegativeContainer
        EstadoDia.CERRADO_DESACTUALIZADO -> MaterialTheme.colorScheme.primaryContainer to MaterialTheme.colorScheme.onPrimaryContainer
        EstadoDia.SIN_CIERRE_CON_MOVIMIENTO -> MaterialTheme.colorScheme.errorContainer to MaterialTheme.colorScheme.onErrorContainer
        EstadoDia.SIN_MOVIMIENTO -> MaterialTheme.colorScheme.surfaceVariant to MaterialTheme.colorScheme.onSurfaceVariant
        EstadoDia.FUTURO -> Color.Transparent to MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
    }
    val esHoy = dia.fecha == DayKey.current()
    val dayNumber = dia.fecha.takeLast(2).trimStart('0').ifBlank { "0" }

    Box(
        modifier = modifier
            .aspectRatio(1f)
            .background(container, RoundedCornerShape(10.dp))
            .then(
                if (selected || esHoy) {
                    Modifier.border(
                        BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary),
                        RoundedCornerShape(10.dp),
                    )
                } else Modifier
            )
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = dayNumber,
                style = AppTheme.typography.meta,
                fontWeight = if (esHoy) FontWeight.Bold else FontWeight.Medium,
                color = content,
            )
            if (dia.estado == EstadoDia.CERRADO_CON_DIFERENCIA ||
                dia.estado == EstadoDia.SIN_CIERRE_CON_MOVIMIENTO
            ) {
                Box(
                    modifier = Modifier
                        .padding(top = 2.dp)
                        .size(4.dp)
                        .background(content, CircleShape),
                )
            }
        }
    }
}

@Composable
private fun MonthLegend() {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            CajaLegendDot(AppTheme.colors.positive, "Cuadra")
            CajaLegendDot(AppTheme.colors.negative, "Diferencia")
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            CajaLegendDot(MaterialTheme.colorScheme.primary, "Desactualizado")
            CajaLegendDot(MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f), "Sin movimientos")
        }
    }
}

@Composable
private fun MonthAlertRow(dia: DiaCaja, formatter: NumberFormat, onClick: () -> Unit) {
    AppCard(modifier = Modifier.clickable(onClick = onClick)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column {
                Text(
                    text = DayKey.shortLabel(dia.fecha),
                    style = AppTheme.typography.cardTitle,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = if (dia.cierre != null) {
                        "Contado ${formatCents(com.lunaru.controlfinanciero.data.Money.toCents(dia.cierre.contado), formatter)} · " +
                            "Dif. ${formatCents(dia.diferenciaCents, formatter)}"
                    } else {
                        "Esperado ${formatCents(dia.esperadoCents, formatter)}"
                    },
                    style = AppTheme.typography.meta,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            CajaStatusChip(estado = dia.estado, esHoy = dia.fecha == DayKey.current())
        }
    }
}
