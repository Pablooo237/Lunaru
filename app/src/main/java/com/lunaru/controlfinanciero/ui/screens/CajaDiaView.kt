package com.lunaru.controlfinanciero.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.lunaru.controlfinanciero.data.AperturaCaja
import com.lunaru.controlfinanciero.data.Caja
import com.lunaru.controlfinanciero.data.CierreCaja
import com.lunaru.controlfinanciero.data.DayKey
import com.lunaru.controlfinanciero.data.Money
import com.lunaru.controlfinanciero.data.Pagos
import com.lunaru.controlfinanciero.data.Transaccion
import com.lunaru.controlfinanciero.ui.components.AppCard
import com.lunaru.controlfinanciero.ui.components.BadgeTone
import com.lunaru.controlfinanciero.ui.components.StatusBadge
import com.lunaru.controlfinanciero.ui.components.appTextFieldColors
import com.lunaru.controlfinanciero.ui.components.pressScale
import com.lunaru.controlfinanciero.ui.theme.AppTheme
import com.lunaru.controlfinanciero.viewmodel.SaaSViewModel
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun CajaDiaView(
    viewModel: SaaSViewModel,
    fecha: String,
    isAdmin: Boolean,
    modifier: Modifier = Modifier,
) {
    val dia by viewModel.cajaDia.collectAsState()
    val config by viewModel.config.collectAsState()
    val formatter = rememberMoneyFormatter()

    val diaActual = dia
    if (diaActual == null || diaActual.fecha != fecha) {
        Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator()
        }
        return
    }

    val esFuturo = fecha > DayKey.current()
    val cierre = diaActual.cierre
    val apertura = diaActual.apertura
    val resumen = diaActual.resumen

    var aperturaText by rememberSaveable(fecha) { mutableStateOf("") }
    var showEditApertura by rememberSaveable(fecha) { mutableStateOf(false) }
    var editAperturaText by rememberSaveable(fecha) { mutableStateOf("") }
    var contadoText by rememberSaveable(fecha) {
        mutableStateOf(cierre?.let { formatInput(it.contado) } ?: "")
    }
    var notas by rememberSaveable(fecha) {
        mutableStateOf(cierre?.notas ?: "")
    }
    var showConfirmClose by rememberSaveable(fecha) { mutableStateOf(false) }
    var showConfirmReopen by rememberSaveable(fecha) { mutableStateOf(false) }
    // Evita que una rotación vuelva a cargar el cierre y borre lo que la
    // persona estaba escribiendo (conteo/notas). Solo recarga si el cierre
    // de este día realmente cambió.
    var lastCloseKey by rememberSaveable(fecha) { mutableStateOf(cierre?.cerradoEn ?: 0L) }

    LaunchedEffect(fecha, cierre?.cerradoEn) {
        val key = cierre?.cerradoEn ?: 0L
        if (lastCloseKey == key) return@LaunchedEffect
        if (cierre != null) {
            contadoText = formatInput(cierre.contado)
            notas = cierre.notas
        } else {
            contadoText = ""
            notas = ""
        }
        lastCloseKey = key
    }

    val aperturaParsed = Caja.parseMonto(aperturaText)
    val contadoParsed = Caja.parseMonto(contadoText)
    // El fondo inicial sale de la apertura; los cierres viejos sin apertura
    // conservan el saldo que tenían guardado.
    val saldoBaseCents = apertura?.let { Money.toCents(it.montoInicial) }
        ?: cierre?.let { Money.toCents(it.saldoInicial) }
        ?: 0L
    val esperadoLiveCents = Caja.esperadoCents(resumen, saldoBaseCents)
    val esperadoCents = cierre?.let { Money.toCents(it.esperado) } ?: esperadoLiveCents
    val diferenciaLiveCents = contadoParsed?.let {
        Caja.diferenciaCents(Money.toCents(it), esperadoLiveCents)
    }
    val desactualizado = cierre != null && Caja.cierreDesactualizado(cierre, resumen)

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            CajaHero(
                esperadoCents = esperadoCents,
                netoCents = resumen.netoCents,
                ingresosCents = resumen.totalIngresosCents,
                egresosCents = resumen.totalEgresosCents,
                formatter = formatter,
            )
        }

        if (esFuturo) {
            item {
                InfoCard(
                    icon = Icons.Outlined.Info,
                    title = "Día futuro",
                    message = "Todavía no se puede cerrar este día. Elegí hoy o una fecha anterior.",
                )
            }
        }

        if (desactualizado) {
            item {
                WarningCard(
                    title = "Los movimientos cambiaron desde el cierre",
                    message = "El cierre guardado ya no coincide con el historial. Reabrí el cierre para volver a contar.",
                    actionLabel = if (isAdmin) null else "Reabrir cierre",
                    onAction = if (isAdmin) null else ({ showConfirmReopen = true }),
                )
            }
        }

        if (cierre != null) {
            item {
                ClosedSummary(
                    cierre = cierre,
                    formatter = formatter,
                    desactualizado = desactualizado,
                    esperadoActualCents = esperadoLiveCents,
                    isAdmin = isAdmin,
                    onReopen = { showConfirmReopen = true },
                )
            }
        }

        if (!esFuturo && cierre == null) {
            if (apertura == null) {
                item {
                    AperturaCard(
                        montoText = aperturaText,
                        onMontoChange = { aperturaText = filterMoneyInput(it) },
                        readOnly = isAdmin,
                        canOpen = aperturaParsed != null,
                        onOpen = {
                            aperturaParsed?.let { monto -> viewModel.abrirCaja(fecha, monto) }
                        },
                    )
                }
            } else {
                item {
                    CajaAbiertaCard(
                        apertura = apertura,
                        formatter = formatter,
                        isAdmin = isAdmin,
                        onEdit = {
                            editAperturaText = formatInput(apertura.montoInicial)
                            showEditApertura = true
                        },
                    )
                }

                item {
                    ConteoCard(
                        contadoText = contadoText,
                        onContadoChange = { contadoText = filterMoneyInput(it) },
                        esperadoCents = esperadoLiveCents,
                        diferenciaCents = diferenciaLiveCents,
                        formatter = formatter,
                        readOnly = isAdmin,
                        cashMethodsEmpty = config.cashMethods.isEmpty() ||
                            config.paymentMethods.none { pm ->
                                config.cashMethods.any { it.equals(pm, ignoreCase = true) }
                            },
                    )
                }

                if (!isAdmin) {
                    item {
                        OutlinedTextField(
                            value = notas,
                            onValueChange = { notas = it.take(1000) },
                            label = { Text("Notas del cierre (opcional)") },
                            placeholder = { Text("Ej.: se dejó cambio, faltó un vuelto, etc.") },
                            minLines = 2,
                            maxLines = 4,
                            keyboardOptions = KeyboardOptions(
                                capitalization = KeyboardCapitalization.Sentences,
                                imeAction = ImeAction.Default,
                            ),
                            colors = appTextFieldColors(),
                            shape = RoundedCornerShape(AppTheme.dimens.fieldRadius),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("caja_notes_input"),
                        )
                    }

                    item {
                        val closeInteraction = remember { MutableInteractionSource() }
                        Button(
                            onClick = { showConfirmClose = true },
                            enabled = contadoParsed != null,
                            interactionSource = closeInteraction,
                            modifier = Modifier
                                .pressScale(closeInteraction, enabled = contadoParsed != null)
                                .fillMaxWidth()
                                .height(AppTheme.dimens.buttonHeight)
                                .testTag("caja_close_button"),
                            shape = RoundedCornerShape(AppTheme.dimens.chipRadius),
                        ) {
                            Text(
                                text = "Cerrar caja del día",
                                style = AppTheme.typography.buttonLabel,
                            )
                        }
                    }
                }
            }
        }

        item {
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "Desglose por método de pago",
                style = AppTheme.typography.sectionTitle,
                color = MaterialTheme.colorScheme.onSurface,
            )
        }

        if (resumen.metodos.isEmpty()) {
            item {
                AppCard {
                    Text(
                        text = "No hay movimientos registrados para este día.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        } else {
            item {
                AppCard {
                    resumen.metodos.forEachIndexed { index, metodo ->
                        CajaMetodoRow(metodo = metodo, formatter = formatter)
                        if (index != resumen.metodos.lastIndex) CajaDivider()
                    }
                    CajaDivider()
                    CajaLine(
                        label = "Total ingresos / egresos",
                        value = "${formatCents(resumen.totalIngresosCents, formatter)} / ${formatCents(resumen.totalEgresosCents, formatter)}",
                        strong = false,
                    )
                }
            }
        }

        item {
            Text(
                text = "Movimientos del día",
                style = AppTheme.typography.sectionTitle,
                color = MaterialTheme.colorScheme.onSurface,
            )
        }

        if (resumen.movimientos.isEmpty()) {
            item {
                AppCard {
                    Text(
                        text = "Sin ingresos ni egresos este día.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        } else {
            items(resumen.movimientos, key = { it.id.ifBlank { "${it.timestamp}-${it.concepto}" } }) { trans ->
                MovimientoRow(trans = trans, formatter = formatter)
            }
        }

        item {
            Spacer(modifier = Modifier.height(24.dp))
        }
    }

    if (showConfirmClose) {
        val contado = contadoParsed ?: 0.0
        ConfirmCloseDialog(
            fecha = fecha,
            saldoInicialCents = saldoBaseCents,
            esperadoCents = esperadoLiveCents,
            contadoCents = Money.toCents(contado),
            diferenciaCents = Caja.diferenciaCents(Money.toCents(contado), esperadoLiveCents),
            notas = notas,
            formatter = formatter,
            onConfirm = {
                showConfirmClose = false
                viewModel.cerrarCaja(fecha, contado, notas)
            },
            onDismiss = { showConfirmClose = false },
        )
    }

    if (showEditApertura && apertura != null) {
        val editParsed = Caja.parseMonto(editAperturaText)
        AlertDialog(
            onDismissRequest = { showEditApertura = false },
            title = { Text("Editar apertura") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Monto con el que se abrió la caja del ${DayKey.longLabel(fecha)}.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    OutlinedTextField(
                        value = editAperturaText,
                        onValueChange = { editAperturaText = filterMoneyInput(it) },
                        label = { Text("Fondo inicial") },
                        prefix = { Text("$") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Decimal,
                            imeAction = ImeAction.Done,
                        ),
                        colors = appTextFieldColors(),
                        shape = RoundedCornerShape(AppTheme.dimens.fieldRadius),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("caja_edit_apertura_input"),
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        editParsed?.let { monto ->
                            showEditApertura = false
                            viewModel.actualizarApertura(fecha, monto)
                        }
                    },
                    enabled = editParsed != null,
                ) {
                    Text("Guardar")
                }
            },
            dismissButton = {
                TextButton(onClick = { showEditApertura = false }) {
                    Text("Cancelar")
                }
            },
        )
    }

    if (showConfirmReopen) {
        AlertDialog(
            onDismissRequest = { showConfirmReopen = false },
            title = { Text("Reabrir cierre") },
            text = {
                Text(
                    "Se borrará el cierre del ${DayKey.longLabel(fecha)} y la caja quedará abierta " +
                        "con el mismo fondo inicial. El conteo y las notas guardadas se perderán. ¿Continuar?",
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showConfirmReopen = false
                        viewModel.reabrirCaja(fecha)
                    },
                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
                ) {
                    Text("Reabrir")
                }
            },
            dismissButton = {
                TextButton(onClick = { showConfirmReopen = false }) {
                    Text("Cancelar")
                }
            },
        )
    }

    // El botón de reabrir vive en ClosedSummary y abre el diálogo de confirmación.
}

@Composable
private fun AperturaCard(
    montoText: String,
    onMontoChange: (String) -> Unit,
    readOnly: Boolean,
    canOpen: Boolean,
    onOpen: () -> Unit,
) {
    AppCard {
        Text(
            text = "Apertura de caja",
            style = AppTheme.typography.sectionTitle,
            color = MaterialTheme.colorScheme.onSurface,
        )
        Text(
            text = "Ingresá con cuánto efectivo abrís la caja. Ese monto será el fondo inicial del cierre.",
            style = AppTheme.typography.meta,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(modifier = Modifier.height(12.dp))

        if (readOnly) {
            Text(
                text = "La caja de este día todavía no fue abierta.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        } else {
            OutlinedTextField(
                value = montoText,
                onValueChange = onMontoChange,
                label = { Text("Fondo inicial") },
                placeholder = { Text("Con cuánto abrís la caja") },
                prefix = { Text("$") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Decimal,
                    imeAction = ImeAction.Done,
                ),
                colors = appTextFieldColors(),
                shape = RoundedCornerShape(AppTheme.dimens.fieldRadius),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("caja_apertura_input"),
            )
            Spacer(modifier = Modifier.height(12.dp))
            val openInteraction = remember { MutableInteractionSource() }
            Button(
                onClick = onOpen,
                enabled = canOpen,
                interactionSource = openInteraction,
                modifier = Modifier
                    .pressScale(openInteraction, enabled = canOpen)
                    .fillMaxWidth()
                    .height(AppTheme.dimens.buttonHeight)
                    .testTag("caja_open_button"),
                shape = RoundedCornerShape(AppTheme.dimens.chipRadius),
            ) {
                Text(
                    text = "Abrir caja",
                    style = AppTheme.typography.buttonLabel,
                )
            }
        }
    }
}

@Composable
private fun CajaAbiertaCard(
    apertura: AperturaCaja,
    formatter: NumberFormat,
    isAdmin: Boolean,
    onEdit: () -> Unit,
) {
    AppCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "Caja abierta",
                style = AppTheme.typography.sectionTitle,
                color = MaterialTheme.colorScheme.onSurface,
            )
            StatusBadge(text = "ABIERTA", tone = BadgeTone.Positive)
        }
        Spacer(modifier = Modifier.height(8.dp))
        CajaLine("Fondo inicial", formatMonto(apertura.montoInicial, formatter), strong = true)
        if (apertura.abiertoEn > 0L) {
            val sdf = remember { SimpleDateFormat("d MMM yyyy · HH:mm", Locale("es", "ES")) }
            Text(
                text = "Abierta el ${sdf.format(Date(apertura.abiertoEn))}",
                style = AppTheme.typography.meta,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (!isAdmin) {
            Spacer(modifier = Modifier.height(10.dp))
            val editInteraction = remember { MutableInteractionSource() }
            OutlinedButton(
                onClick = onEdit,
                interactionSource = editInteraction,
                modifier = Modifier
                    .pressScale(editInteraction)
                    .fillMaxWidth()
                    .testTag("caja_edit_apertura_button"),
                shape = RoundedCornerShape(AppTheme.dimens.chipRadius),
            ) {
                Text("Editar fondo inicial")
            }
        }
    }
}

@Composable
private fun ConteoCard(
    contadoText: String,
    onContadoChange: (String) -> Unit,
    esperadoCents: Long,
    diferenciaCents: Long?,
    formatter: NumberFormat,
    readOnly: Boolean,
    cashMethodsEmpty: Boolean,
) {
    AppCard {
        Text(
            text = "Conteo de caja",
            style = AppTheme.typography.sectionTitle,
            color = MaterialTheme.colorScheme.onSurface,
        )
        Text(
            text = "Solo el efectivo entra en el arqueo.",
            style = AppTheme.typography.meta,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(modifier = Modifier.height(12.dp))

        if (cashMethodsEmpty) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Icon(
                    imageVector = Icons.Default.WarningAmber,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.error,
                )
                Text(
                    text = "No hay métodos marcados como efectivo. Configuralos en Opciones → Pagos.",
                    style = AppTheme.typography.meta,
                    color = MaterialTheme.colorScheme.error,
                )
            }
            Spacer(modifier = Modifier.height(10.dp))
        }

        CajaLine(
            label = "Debería haber",
            value = formatCents(esperadoCents, formatter),
            strong = true,
        )
        Spacer(modifier = Modifier.height(8.dp))

        OutlinedTextField(
            value = contadoText,
            onValueChange = onContadoChange,
            label = { Text("Efectivo contado") },
            prefix = { Text("$") },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Done),
            colors = appTextFieldColors(),
            shape = RoundedCornerShape(AppTheme.dimens.fieldRadius),
            enabled = !readOnly,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("caja_contado_input"),
        )

        Spacer(modifier = Modifier.height(10.dp))

        if (diferenciaCents == null) {
            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant,
                shape = RoundedCornerShape(AppTheme.dimens.chipRadius),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = "Escribí el conteo para ver si la caja cuadra.",
                    style = AppTheme.typography.meta,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(12.dp),
                )
            }
        } else {
            CajaDiferenciaCard(diferenciaCents = diferenciaCents, formatter = formatter)
        }
    }
}

@Composable
private fun ClosedSummary(
    cierre: CierreCaja,
    formatter: NumberFormat,
    desactualizado: Boolean,
    esperadoActualCents: Long,
    isAdmin: Boolean,
    onReopen: () -> Unit,
) {
    AppCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "Cierre guardado",
                style = AppTheme.typography.sectionTitle,
                color = MaterialTheme.colorScheme.onSurface,
            )
            StatusBadge(
                text = if (desactualizado) "DESACTUALIZADO" else "CERRADO",
                tone = if (desactualizado) BadgeTone.Primary else BadgeTone.Positive,
            )
        }
        Spacer(modifier = Modifier.height(10.dp))
        CajaLine("Fondo inicial", formatMonto(cierre.saldoInicial, formatter))
        CajaLine("Ingresos en efectivo", formatMonto(cierre.efectivoIngresos, formatter), valueColor = AppTheme.colors.positive)
        CajaLine("Egresos en efectivo", formatMonto(cierre.efectivoEgresos, formatter), valueColor = AppTheme.colors.negative)
        CajaDivider()
        CajaLine("Esperado al cerrar", formatMonto(cierre.esperado, formatter), strong = true)
        CajaLine("Contado", formatMonto(cierre.contado, formatter), strong = true)
        CajaLine(
            label = "Diferencia",
            value = formatMonto(cierre.diferencia, formatter),
            valueColor = when {
                Money.toCents(cierre.diferencia) > 0 -> AppTheme.colors.positive
                Money.toCents(cierre.diferencia) < 0 -> AppTheme.colors.negative
                else -> MaterialTheme.colorScheme.onSurface
            },
            strong = true,
        )
        if (desactualizado) {
            Spacer(modifier = Modifier.height(8.dp))
            CajaLine(
                label = "Esperado con los movimientos actuales",
                value = formatCents(esperadoActualCents, formatter),
                valueColor = MaterialTheme.colorScheme.error,
            )
        }
        Spacer(modifier = Modifier.height(8.dp))
        val sdf = remember { SimpleDateFormat("d MMM yyyy · HH:mm", Locale("es", "ES")) }
        Text(
            text = "Cerrado el ${sdf.format(Date(cierre.cerradoEn))}",
            style = AppTheme.typography.meta,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (cierre.notas.isNotBlank()) {
            Spacer(modifier = Modifier.height(10.dp))
            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant,
                shape = RoundedCornerShape(AppTheme.dimens.chipRadius),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = cierre.notas,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.padding(12.dp),
                )
            }
        }
        if (!isAdmin) {
            Spacer(modifier = Modifier.height(12.dp))
            OutlinedButton(
                onClick = onReopen,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("caja_reopen_button"),
                shape = RoundedCornerShape(AppTheme.dimens.chipRadius),
            ) {
                Text("Reabrir cierre")
            }
        }
    }
}

@Composable
private fun MovimientoRow(trans: Transaccion, formatter: NumberFormat) {
    val esIngreso = trans.tipo == "INGRESOS"
    val sdfHora = remember { SimpleDateFormat("HH:mm", Locale.getDefault()) }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(
                MaterialTheme.colorScheme.surface,
                RoundedCornerShape(AppTheme.dimens.cardRadius),
            )
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = trans.concepto,
                style = AppTheme.typography.cardTitle,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = "${Pagos.resumenCorto(trans)} · ${sdfHora.format(Date(trans.timestamp))}",
                style = AppTheme.typography.meta,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Text(
            text = (if (esIngreso) "+ " else "− ") + formatCents(
                if (esIngreso) Money.incomeCents(trans) else Money.expenseCents(trans),
                formatter,
            ),
            style = AppTheme.typography.amountSmall,
            color = if (esIngreso) AppTheme.colors.positive else AppTheme.colors.negative,
            maxLines = 1,
        )
    }
}

@Composable
private fun ConfirmCloseDialog(
    fecha: String,
    saldoInicialCents: Long,
    esperadoCents: Long,
    contadoCents: Long,
    diferenciaCents: Long,
    notas: String,
    formatter: NumberFormat,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    val diferencia = Caja.estadoDiferencia(diferenciaCents)
    val diferenciaTexto = when (diferencia) {
        com.lunaru.controlfinanciero.data.EstadoDiferencia.CUADRA -> "Cuadra"
        com.lunaru.controlfinanciero.data.EstadoDiferencia.SOBRA -> "Sobra ${formatCents(diferenciaCents, formatter)}"
        com.lunaru.controlfinanciero.data.EstadoDiferencia.FALTA -> "Falta ${formatCents(-diferenciaCents, formatter)}"
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Confirmar cierre de caja") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = DayKey.longLabel(fecha),
                    style = AppTheme.typography.cardTitle,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                CajaLine("Fondo inicial", formatCents(saldoInicialCents, formatter))
                CajaLine("Esperado", formatCents(esperadoCents, formatter))
                CajaLine("Contado", formatCents(contadoCents, formatter))
                CajaLine(
                    label = "Resultado",
                    value = diferenciaTexto,
                    valueColor = when (diferencia) {
                        com.lunaru.controlfinanciero.data.EstadoDiferencia.CUADRA -> AppTheme.colors.positive
                        com.lunaru.controlfinanciero.data.EstadoDiferencia.SOBRA -> AppTheme.colors.positive
                        com.lunaru.controlfinanciero.data.EstadoDiferencia.FALTA -> AppTheme.colors.negative
                    },
                    strong = true,
                )
                if (notas.isNotBlank()) {
                    Text(
                        text = "Notas: $notas",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onConfirm) {
                Text("Cerrar caja")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancelar")
            }
        },
    )
}

@Composable
private fun InfoCard(icon: androidx.compose.ui.graphics.vector.ImageVector, title: String, message: String) {
    AppCard {
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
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
        )
    }
}

@Composable
private fun WarningCard(
    title: String,
    message: String,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer),
        shape = RoundedCornerShape(AppTheme.dimens.cardRadius),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(AppTheme.dimens.cardPadding)) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    imageVector = Icons.Default.WarningAmber,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onErrorContainer,
                )
                Text(
                    text = title,
                    style = AppTheme.typography.cardTitle,
                    color = MaterialTheme.colorScheme.onErrorContainer,
                )
            }
            Text(
                text = message,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onErrorContainer,
            )
            if (actionLabel != null && onAction != null) {
                TextButton(onClick = onAction) {
                    Text(
                        text = actionLabel,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }
        }
    }
}

private fun filterMoneyInput(raw: String): String {
    val filtered = raw.filter { it.isDigit() || it == '.' || it == ',' }
    val separatorIndex = filtered.indexOfFirst { it == '.' || it == ',' }
    if (separatorIndex < 0) return filtered.take(12)
    val integerPart = filtered.substring(0, separatorIndex).take(9)
    val decimalPart = filtered.substring(separatorIndex + 1).filter { it.isDigit() }.take(2)
    return "$integerPart.$decimalPart"
}

private fun formatInput(value: Double): String =
    String.format(Locale.US, "%.2f", value)
