package com.lunaru.controlfinanciero.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.lunaru.controlfinanciero.data.DayKey
import com.lunaru.controlfinanciero.data.Money
import com.lunaru.controlfinanciero.data.SemanaCaja
import com.lunaru.controlfinanciero.ui.components.AppCard
import com.lunaru.controlfinanciero.ui.theme.AppTheme
import com.lunaru.controlfinanciero.viewmodel.CajaVista
import com.lunaru.controlfinanciero.viewmodel.SaaSViewModel

@Composable
fun CajaSemanaView(
    viewModel: SaaSViewModel,
    fecha: String,
    modifier: Modifier = Modifier,
) {
    val semana by viewModel.cajaSemana.collectAsState()
    val formatter = rememberMoneyFormatter()

    val actual = semana
    if (actual == null || actual.inicio != DayKey.weekStart(fecha)) {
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
            WeekSummary(semana = actual, formatter = formatter)
        }

        if (actual.faltantes.isNotEmpty()) {
            item {
                WeekWarning(
                    title = "${actual.faltantes.size} ${if (actual.faltantes.size == 1) "día sin cierre" else "días sin cierre"}",
                    message = "Hay movimientos en días que todavía no tienen cierre. Tocá el día para cerralo.",
                )
            }
        }
        if (actual.desactualizados.isNotEmpty()) {
            item {
                WeekWarning(
                    title = "${actual.desactualizados.size} ${if (actual.desactualizados.size == 1) "cierre desactualizado" else "cierres desactualizados"}",
                    message = "Los movimientos cambiaron después de cerrar. Reabrí y volvé a cerrar esos días.",
                )
            }
        }

        item {
            Text(
                text = "Días de la semana",
                style = AppTheme.typography.sectionTitle,
                color = MaterialTheme.colorScheme.onSurface,
            )
        }

        items(actual.dias, key = { it.fecha }) { dia ->
            CajaDayRow(
                dia = dia,
                formatter = formatter,
                onClick = {
                    viewModel.setCajaFecha(dia.fecha)
                    viewModel.setCajaVista(CajaVista.DIA)
                },
            )
        }

        item { Spacer(modifier = Modifier.height(24.dp)) }
    }
}

@Composable
private fun WeekSummary(semana: SemanaCaja, formatter: java.text.NumberFormat) {
    AppCard {
        Text(
            text = "${DayKey.dayMonthLabel(semana.inicio)} – ${DayKey.dayMonthLabel(semana.fin)}",
            style = AppTheme.typography.sectionTitle,
            color = MaterialTheme.colorScheme.onSurface,
        )
        Spacer(modifier = Modifier.height(10.dp))
        CajaLine("Ingresos", formatCents(semana.totalIngresosCents, formatter), valueColor = AppTheme.colors.positive)
        CajaLine("Egresos", formatCents(semana.totalEgresosCents, formatter), valueColor = AppTheme.colors.negative)
        CajaDivider()
        CajaLine(
            label = "Neto total",
            value = formatCents(semana.totalIngresosCents - semana.totalEgresosCents, formatter),
            strong = true,
        )
        CajaLine(
            label = "Efectivo neto",
            value = formatCents(semana.efectivoIngresosCents - semana.efectivoEgresosCents, formatter),
            strong = true,
        )
        if (semana.cierresCount > 0) {
            val esperadoCerrados = semana.dias.sumOf { dia ->
                dia.cierre?.let { Money.toCents(it.esperado) } ?: 0L
            }
            val contadoCerrados = semana.dias.sumOf { dia ->
                dia.cierre?.let { Money.toCents(it.contado) } ?: 0L
            }
            val diferenciaCerrados = semana.dias.sumOf { dia ->
                dia.cierre?.let { Money.toCents(it.diferencia) } ?: 0L
            }
            CajaDivider()
            CajaLine("Esperado en cierres", formatCents(esperadoCerrados, formatter))
            CajaLine("Contado en cierres", formatCents(contadoCerrados, formatter))
            CajaLine(
                label = "Diferencia de cierres",
                value = formatCents(diferenciaCerrados, formatter),
                valueColor = when {
                    diferenciaCerrados > 0 -> AppTheme.colors.positive
                    diferenciaCerrados < 0 -> AppTheme.colors.negative
                    else -> MaterialTheme.colorScheme.onSurface
                },
                strong = true,
            )
        }
        CajaDivider()
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            WeekMetric(
                label = "Cierres",
                value = "${semana.cierresCount}/7",
                modifier = Modifier.weight(1f),
            )
            WeekMetric(
                label = "Faltantes",
                value = semana.faltantes.size.toString(),
                modifier = Modifier.weight(1f),
            )
            WeekMetric(
                label = "Diferencias",
                value = semana.diferencias.size.toString(),
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun WeekMetric(label: String, value: String, modifier: Modifier = Modifier) {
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
private fun WeekWarning(title: String, message: String) {
    AppCard {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(
                imageVector = Icons.Default.WarningAmber,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.error,
            )
            Text(
                text = title,
                style = AppTheme.typography.cardTitle,
                color = MaterialTheme.colorScheme.onSurface,
            )
        }
        Text(
            text = message,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 4.dp),
        )
    }
}
