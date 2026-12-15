package com.lunaru.controlfinanciero.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.lunaru.controlfinanciero.data.Caja
import com.lunaru.controlfinanciero.data.DayKey
import com.lunaru.controlfinanciero.data.DiaCaja
import com.lunaru.controlfinanciero.data.EstadoDia
import com.lunaru.controlfinanciero.data.EstadoDiferencia
import com.lunaru.controlfinanciero.data.MetodoResumen
import com.lunaru.controlfinanciero.data.Money
import com.lunaru.controlfinanciero.ui.components.AnimatedMoneyText
import com.lunaru.controlfinanciero.ui.components.BadgeTone
import com.lunaru.controlfinanciero.ui.components.StatusBadge
import com.lunaru.controlfinanciero.ui.theme.AppTheme
import com.lunaru.controlfinanciero.viewmodel.CajaVista
import java.text.NumberFormat
import java.util.Locale

@Composable
fun rememberMoneyFormatter(): NumberFormat = remember {
    NumberFormat.getCurrencyInstance(Locale.US).apply {
        minimumFractionDigits = 2
        maximumFractionDigits = 2
    }
}

fun formatCents(cents: Long, formatter: NumberFormat): String =
    formatter.format(Money.fromCents(cents))

fun formatMonto(value: Double, formatter: NumberFormat): String = formatter.format(value)

@Composable
fun CajaModeSelector(
    vista: CajaVista,
    onVista: (CajaVista) -> Unit,
    modifier: Modifier = Modifier,
) {
    val options = listOf(
        CajaVista.DIA to "Día",
        CajaVista.SEMANA to "Semana",
        CajaVista.MES to "Mes",
    )
    SingleChoiceSegmentedButtonRow(modifier = modifier.fillMaxWidth()) {
        options.forEachIndexed { index, (value, label) ->
            SegmentedButton(
                selected = vista == value,
                onClick = { onVista(value) },
                modifier = Modifier.testTag("caja_tab_${value.name.lowercase()}"),
                shape = SegmentedButtonDefaults.itemShape(index = index, count = options.size),
                colors = SegmentedButtonDefaults.colors(
                    activeContainerColor = MaterialTheme.colorScheme.primaryContainer,
                    activeContentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                ),
                label = {
                    Text(
                        text = label,
                        style = AppTheme.typography.buttonLabel,
                    )
                },
            )
        }
    }
}

@Composable
fun CajaPeriodNavigator(
    vista: CajaVista,
    fecha: String,
    onPrev: () -> Unit,
    onNext: () -> Unit,
    onToday: () -> Unit,
    onPickDate: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val hoy = DayKey.current()
    val periodoActual = when (vista) {
        CajaVista.DIA -> fecha == hoy
        CajaVista.SEMANA -> DayKey.weekStart(fecha) == DayKey.weekStart(hoy)
        CajaVista.MES -> DayKey.month(fecha) == DayKey.month(hoy)
    }
    val titulo = when (vista) {
        CajaVista.DIA -> if (fecha == hoy) "Hoy · ${DayKey.shortLabel(fecha)}" else DayKey.shortLabel(fecha)
        CajaVista.SEMANA -> "${DayKey.dayMonthLabel(DayKey.weekStart(fecha))} – ${DayKey.dayMonthLabel(DayKey.plusDays(DayKey.weekStart(fecha), 6))}"
        CajaVista.MES -> DayKey.monthLabel(DayKey.month(fecha))
    }

    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        IconButton(onClick = onPrev) {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                contentDescription = "Anterior",
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .weight(1f)
                .clickable(onClick = onPickDate),
        ) {
            Text(
                text = titulo,
                style = AppTheme.typography.sectionTitle,
                color = MaterialTheme.colorScheme.onSurface,
            )
            if (!periodoActual) {
                TextButton(onClick = onToday) {
                    Text(
                        text = "Volver a hoy",
                        style = AppTheme.typography.meta,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
            }
        }
        IconButton(onClick = onNext) {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = "Siguiente",
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
fun CajaHero(
    esperadoCents: Long,
    netoCents: Long,
    ingresosCents: Long,
    egresosCents: Long,
    formatter: NumberFormat,
    modifier: Modifier = Modifier,
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(AppTheme.dimens.cardRadius),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.primaryContainer,
        ),
    ) {
        Column(modifier = Modifier.padding(AppTheme.dimens.cardPadding)) {
            Text(
                text = "DEBERÍA HABER EN CAJA · EFECTIVO",
                style = AppTheme.typography.eyebrow,
                color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f),
            )
            Spacer(modifier = Modifier.height(4.dp))
            AnimatedMoneyText(
                value = esperadoCents / 100.0,
                style = AppTheme.typography.amountLarge,
                color = MaterialTheme.colorScheme.onPrimaryContainer,
                formatter = formatter,
                modifier = Modifier.testTag("caja_expected_amount"),
            )
            Text(
                text = "Solo efectivo. El neto incluye todos los métodos.",
                style = AppTheme.typography.meta,
                color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.7f),
            )
            Spacer(modifier = Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                CajaHeroMetric(
                    label = "Ingresos",
                    cents = ingresosCents,
                    formatter = formatter,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.weight(1f),
                )
                CajaHeroMetric(
                    label = "Egresos",
                    cents = egresosCents,
                    formatter = formatter,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.weight(1f),
                )
                CajaHeroMetric(
                    label = "Neto total",
                    cents = netoCents,
                    formatter = formatter,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@Composable
private fun CajaHeroMetric(
    label: String,
    cents: Long,
    formatter: NumberFormat,
    color: Color,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier) {
        Text(
            text = label,
            style = AppTheme.typography.meta,
            color = color.copy(alpha = 0.75f),
        )
        AnimatedMoneyText(
            value = cents / 100.0,
            style = AppTheme.typography.amountSmall,
            color = color,
            formatter = formatter,
        )
    }
}

@Composable
fun CajaStatusChip(
    estado: EstadoDia,
    modifier: Modifier = Modifier,
    esHoy: Boolean = false,
) {
    val (text, tone) = when (estado) {
        EstadoDia.CERRADO_CUADRADO -> "Cerrado · Cuadra" to BadgeTone.Positive
        EstadoDia.CERRADO_CON_DIFERENCIA -> "Cerrado · Diferencia" to BadgeTone.Negative
        EstadoDia.CERRADO_DESACTUALIZADO -> "Desactualizado" to BadgeTone.Primary
        EstadoDia.SIN_CIERRE_CON_MOVIMIENTO ->
            (if (esHoy) "Pendiente" else "Sin cierre") to BadgeTone.Negative
        EstadoDia.SIN_MOVIMIENTO -> "Sin movimientos" to BadgeTone.Neutral
        EstadoDia.FUTURO -> "Futuro" to BadgeTone.Neutral
    }
    StatusBadge(text = text, tone = tone, modifier = modifier)
}

@Composable
fun CajaMetodoRow(
    metodo: MetodoResumen,
    formatter: NumberFormat,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(
                    text = metodo.metodo,
                    style = AppTheme.typography.cardTitle,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                if (metodo.esEfectivo) {
                    StatusBadge(text = "EFECTIVO", tone = BadgeTone.Primary)
                }
            }
            Text(
                text = "${metodo.cantidad} ${if (metodo.cantidad == 1) "movimiento" else "movimientos"}",
                style = AppTheme.typography.meta,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Column(horizontalAlignment = Alignment.End) {
            if (metodo.ingresosCents > 0) {
                Text(
                    text = "+ ${formatCents(metodo.ingresosCents, formatter)}",
                    style = AppTheme.typography.amountSmall,
                    color = AppTheme.colors.positive,
                )
            }
            if (metodo.egresosCents > 0) {
                Text(
                    text = "− ${formatCents(metodo.egresosCents, formatter)}",
                    style = AppTheme.typography.amountSmall,
                    color = AppTheme.colors.negative,
                )
            }
        }
    }
}

@Composable
fun CajaDayRow(
    dia: DiaCaja,
    formatter: NumberFormat,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val esHoy = dia.fecha == DayKey.current()
    Card(
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(AppTheme.dimens.cardRadius),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(modifier = Modifier.padding(AppTheme.dimens.compactPadding)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column {
                    Text(
                        text = if (esHoy) "Hoy · ${DayKey.shortLabel(dia.fecha)}" else DayKey.shortLabel(dia.fecha),
                        style = AppTheme.typography.cardTitle,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = if (dia.cierre != null) {
                            "Contado ${formatCents(Money.toCents(dia.cierre.contado), formatter)}"
                        } else {
                            "Esperado ${formatCents(dia.esperadoCents, formatter)}"
                        },
                        style = AppTheme.typography.meta,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                CajaStatusChip(estado = dia.estado, esHoy = esHoy)
            }
            Spacer(modifier = Modifier.height(6.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(
                    text = "↑ ${formatCents(dia.resumen.totalIngresosCents, formatter)}",
                    style = AppTheme.typography.meta,
                    color = AppTheme.colors.positive,
                )
                Text(
                    text = "↓ ${formatCents(dia.resumen.totalEgresosCents, formatter)}",
                    style = AppTheme.typography.meta,
                    color = AppTheme.colors.negative,
                )
                if (dia.cierre != null && dia.diferenciaCents != 0L) {
                    Text(
                        text = "Dif. ${formatCents(dia.diferenciaCents, formatter)}",
                        style = AppTheme.typography.meta,
                        color = if (dia.diferenciaCents > 0) AppTheme.colors.positive else AppTheme.colors.negative,
                    )
                }
            }
        }
    }
}

@Composable
fun CajaDiferenciaCard(
    diferenciaCents: Long,
    formatter: NumberFormat,
    modifier: Modifier = Modifier,
) {
    val estado = Caja.estadoDiferencia(diferenciaCents)
    val (title, container, content) = when (estado) {
        EstadoDiferencia.CUADRA -> Triple(
            "La caja cuadra",
            AppTheme.colors.positiveContainer,
            AppTheme.colors.onPositiveContainer,
        )
        EstadoDiferencia.SOBRA -> Triple(
            "Sobra ${formatCents(diferenciaCents, formatter)}",
            AppTheme.colors.positiveContainer,
            AppTheme.colors.onPositiveContainer,
        )
        EstadoDiferencia.FALTA -> Triple(
            "Falta ${formatCents(-diferenciaCents, formatter)}",
            AppTheme.colors.negativeContainer,
            AppTheme.colors.onNegativeContainer,
        )
    }
    Surface(
        color = container,
        shape = RoundedCornerShape(AppTheme.dimens.cardRadius),
        modifier = modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier.padding(AppTheme.dimens.cardPadding),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            if (estado == EstadoDiferencia.CUADRA) {
                Icon(
                    imageVector = Icons.Default.CheckCircle,
                    contentDescription = null,
                    tint = content,
                )
            }
            Column {
                Text(
                    text = title,
                    style = AppTheme.typography.cardTitle,
                    color = content,
                )
                Text(
                    text = when (estado) {
                        EstadoDiferencia.CUADRA -> "El conteo coincide con lo esperado."
                        EstadoDiferencia.SOBRA -> "Hay más efectivo del esperado."
                        EstadoDiferencia.FALTA -> "Hay menos efectivo del esperado."
                    },
                    style = AppTheme.typography.meta,
                    color = content.copy(alpha = 0.8f),
                )
            }
        }
    }
}

@Composable
fun CajaLine(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    valueColor: Color = MaterialTheme.colorScheme.onSurface,
    strong: Boolean = false,
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            style = if (strong) AppTheme.typography.cardTitle else MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            text = value,
            style = if (strong) AppTheme.typography.amountMedium else AppTheme.typography.amountSmall,
            color = valueColor,
            fontWeight = if (strong) FontWeight.Bold else FontWeight.SemiBold,
        )
    }
}

@Composable
fun CajaDivider(modifier: Modifier = Modifier) {
    HorizontalDivider(
        modifier = modifier.padding(vertical = 8.dp),
        color = MaterialTheme.colorScheme.outlineVariant,
    )
}

@Composable
fun CajaSectionLabel(text: String, modifier: Modifier = Modifier) {
    Text(
        text = text,
        style = AppTheme.typography.eyebrow,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = modifier,
    )
}

@Composable
fun CajaLegendDot(color: Color, label: String, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        Box(
            modifier = Modifier
                .size(9.dp)
                .background(color, RoundedCornerShape(50)),
        )
        Text(
            text = label,
            style = AppTheme.typography.meta,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
