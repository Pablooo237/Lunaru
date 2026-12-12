package com.lunaru.controlfinanciero.ui.screens

import androidx.compose.animation.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.*
import androidx.compose.material.icons.filled.*
import androidx.core.graphics.toColorInt
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.lunaru.controlfinanciero.data.*
import com.lunaru.controlfinanciero.ui.components.BadgeTone
import com.lunaru.controlfinanciero.ui.components.ConfirmDeleteDialog
import com.lunaru.controlfinanciero.ui.components.EmptyState
import com.lunaru.controlfinanciero.ui.components.ListRow
import com.lunaru.controlfinanciero.ui.components.SectionHeader
import com.lunaru.controlfinanciero.ui.components.StatusBadge
import com.lunaru.controlfinanciero.ui.components.appTextFieldColors
import com.lunaru.controlfinanciero.ui.theme.AppTheme
import com.lunaru.controlfinanciero.util.DurationFormat
import com.lunaru.controlfinanciero.viewmodel.SaaSViewModel
import com.lunaru.controlfinanciero.ui.components.AppDialog
import com.lunaru.controlfinanciero.ui.components.ShimmerList
import kotlinx.coroutines.launch
import java.text.NumberFormat
import java.util.*
import androidx.compose.foundation.isSystemInDarkTheme

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ServiciosTabContent(viewModel: SaaSViewModel) {
    val servicios by viewModel.servicios.collectAsState(initial = emptyList())
    val isLoadingData by viewModel.isLoadingData.collectAsState()
    val isAdmin by viewModel.isAdmin.collectAsState()
    var showAddDialog by remember { mutableStateOf(false) }
    var editTarget by remember { mutableStateOf<Servicio?>(null) }
    var serviceToDelete by remember { mutableStateOf<Servicio?>(null) }

    var name by remember { mutableStateOf("") }
    var price by remember { mutableStateOf("") }
    var duracionHoras by remember { mutableStateOf("") }
    var duracionMinutos by remember { mutableStateOf("") }
    var desc by remember { mutableStateOf("") }
    var isExtra by remember { mutableStateOf(false) }

    val horasInt = duracionHoras.toIntOrNull() ?: 0
    val minutosInt = duracionMinutos.toIntOrNull() ?: 0
    val duracionTotal = horasInt * 60 + minutosInt
    val duracionInvalida = minutosInt > 59 || duracionTotal > 1440

    val cardBgColor = MaterialTheme.colorScheme.surface
    val isDark = cardBgColor.luminance() < 0.5f
    val mainTextColor = MaterialTheme.colorScheme.onSurface
    val secondaryTextColor = MaterialTheme.colorScheme.onSurfaceVariant
    val borderColor = MaterialTheme.colorScheme.outlineVariant

    Column(modifier = Modifier.fillMaxSize()) {
        SectionHeader(
            title = "Servicios Ofrecidos",
            subtitle = "Total: ${servicios.size}",
            actionLabel = if (isAdmin) null else "Nuevo",
            onAction = {
                name = ""
                price = ""
                duracionHoras = ""
                duracionMinutos = ""
                desc = ""
                isExtra = false
                editTarget = null
                showAddDialog = true
            },
        )

        Spacer(modifier = Modifier.height(AppTheme.dimens.itemSpacing))

        if (servicios.isEmpty()) {
            if (isLoadingData) {
                ShimmerList()
            } else {
                EmptyState(
                    icon = Icons.Outlined.ContentCut,
                    message = "No hay servicios registrados.\nCrea tu catálogo con el botón “Nuevo”.",
                )
            }
        } else {
            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(AppTheme.dimens.itemSpacing),
                modifier = Modifier.fillMaxSize()
            ) {
                items(servicios) { serv ->
                    ListRow(
                        modifier = Modifier.animateItem(),
                        title = serv.nombre,
                        titleTrailing = {
                            if (serv.esExtra) StatusBadge(text = "EXTRA", tone = BadgeTone.Primary)
                        },
                        subtitle = {
                            Column {
                                if (serv.descripcion.isNotBlank()) {
                                    Text(
                                        serv.descripcion,
                                        style = AppTheme.typography.meta,
                                        color = secondaryTextColor,
                                        modifier = Modifier.padding(top = 2.dp)
                                    )
                                }
                                Text(
                                    "Costo: $${serv.precio}",
                                    style = AppTheme.typography.amountSmall,
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.padding(top = 4.dp)
                                )
                            }
                        },
                        onEdit = {
                            editTarget = serv
                            name = serv.nombre
                            price = serv.precio.toString()
                            val (horas, minutos) = DurationFormat.split(serv.duracionMin)
                            duracionHoras = horas.takeIf { it > 0 }?.toString().orEmpty()
                            duracionMinutos = minutos.takeIf { it > 0 }?.toString().orEmpty()
                            desc = serv.descripcion
                            isExtra = serv.esExtra
                            showAddDialog = true
                        },
                        onDelete = { serviceToDelete = serv },
                        readOnly = isAdmin,
                    )
                }
            }
        }
    }

    if (showAddDialog) {
        AppDialog(onDismissRequest = { showAddDialog = false }) {
            Card(
                shape = RoundedCornerShape(AppTheme.dimens.dialogRadius),
                colors = CardDefaults.cardColors(containerColor = cardBgColor),
                modifier = Modifier
                    .widthIn(max = 520.dp)
                    .fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = if (editTarget != null) "Editar Servicio" else "Agregar Servicio",
                        fontWeight = FontWeight.Bold,
                        fontSize = 16.sp,
                        color = mainTextColor
                    )

                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it },
                        label = { Text("Nombre del Servicio") },
                        keyboardOptions = KeyboardOptions(
                            capitalization = KeyboardCapitalization.Words,
                            imeAction = ImeAction.Next,
                        ),
                        colors = appTextFieldColors(),
                        shape = RoundedCornerShape(AppTheme.dimens.fieldRadius),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    OutlinedTextField(
                        value = price,
                        onValueChange = { price = it },
                        label = { Text("Precio ($)") },
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Decimal,
                            imeAction = ImeAction.Next,
                        ),
                        colors = appTextFieldColors(),
                        shape = RoundedCornerShape(AppTheme.dimens.fieldRadius),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        OutlinedTextField(
                            value = duracionHoras,
                            onValueChange = { value ->
                                duracionHoras = value.filter { it.isDigit() }.take(2)
                            },
                            label = { Text("Horas") },
                            placeholder = { Text("0") },
                            suffix = { Text("h") },
                            keyboardOptions = KeyboardOptions(
                                keyboardType = KeyboardType.Number,
                                imeAction = ImeAction.Next,
                            ),
                            colors = appTextFieldColors(),
                            shape = RoundedCornerShape(AppTheme.dimens.fieldRadius),
                            singleLine = true,
                            modifier = Modifier.weight(1f),
                        )
                        OutlinedTextField(
                            value = duracionMinutos,
                            onValueChange = { value ->
                                duracionMinutos = value.filter { it.isDigit() }.take(2)
                            },
                            label = { Text("Minutos") },
                            placeholder = { Text("00") },
                            suffix = { Text("min") },
                            isError = duracionInvalida,
                            keyboardOptions = KeyboardOptions(
                                keyboardType = KeyboardType.Number,
                                imeAction = ImeAction.Done,
                            ),
                            colors = appTextFieldColors(),
                            shape = RoundedCornerShape(AppTheme.dimens.fieldRadius),
                            singleLine = true,
                            modifier = Modifier.weight(1f),
                        )
                    }
                    if (duracionInvalida) {
                        Text(
                            text = "La duración máxima es 24 horas (máximo 59 minutos).",
                            color = MaterialTheme.colorScheme.error,
                            fontSize = 11.sp,
                            modifier = Modifier.padding(top = 4.dp),
                        )
                    }

                    OutlinedTextField(
                        value = desc,
                        onValueChange = { desc = it },
                        label = { Text("Descripción") },
                        keyboardOptions = KeyboardOptions(
                            capitalization = KeyboardCapitalization.Sentences,
                            imeAction = ImeAction.Done,
                        ),
                        colors = appTextFieldColors(),
                        shape = RoundedCornerShape(AppTheme.dimens.fieldRadius),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { isExtra = !isExtra }
                            .padding(vertical = 4.dp)
                    ) {
                        Checkbox(
                            checked = isExtra,
                            onCheckedChange = { isExtra = it },
                            colors = CheckboxDefaults.colors(checkedColor = MaterialTheme.colorScheme.primary)
                        )
                        Text("¿Es un servicio Extra?", fontSize = 14.sp, color = mainTextColor)
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        OutlinedButton(
                            onClick = { showAddDialog = false },
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = secondaryTextColor),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp),
                        ) {
                            Text("Cancelar")
                        }
                        Button(
                            onClick = {
                                val pVal = price.toDoubleOrNull() ?: 0.0
                                val durVal = DurationFormat.combine(horasInt, minutosInt)
                                if (name.isNotBlank() && !duracionInvalida) {
                                    if (editTarget != null) {
                                        viewModel.updateServicio(
                                            editTarget!!.copy(
                                                nombre = name,
                                                precio = pVal,
                                                descripcion = desc,
                                                esExtra = isExtra,
                                                duracionMin = durVal,
                                            ),
                                        )
                                    } else {
                                        viewModel.saveServicio(name, pVal, desc, isExtra, durVal)
                                    }
                                    showAddDialog = false
                                }
                            },
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                            modifier = Modifier
                                .weight(1.2f)
                                .height(48.dp),
                        ) {
                            Text("Guardar", color = MaterialTheme.colorScheme.onPrimary)
                        }
                    }
                }
            }
        }
    }

    if (serviceToDelete != null) {
        ConfirmDeleteDialog(
            message = "¿Deseas eliminar el servicio ${serviceToDelete?.nombre}?",
            onConfirm = {
                viewModel.deleteServicio(serviceToDelete!!.id)
                serviceToDelete = null
            },
            onDismiss = { serviceToDelete = null }
        )
    }
}
