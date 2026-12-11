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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.lunaru.controlfinanciero.data.*
import com.lunaru.controlfinanciero.ui.components.ConfirmDeleteDialog
import com.lunaru.controlfinanciero.ui.components.EmptyState
import com.lunaru.controlfinanciero.ui.components.ListRow
import com.lunaru.controlfinanciero.ui.components.SectionHeader
import com.lunaru.controlfinanciero.ui.components.StatusBadge
import com.lunaru.controlfinanciero.ui.components.BadgeTone
import com.lunaru.controlfinanciero.ui.components.appTextFieldColors
import com.lunaru.controlfinanciero.viewmodel.SaaSViewModel
import kotlinx.coroutines.launch
import java.text.NumberFormat
import java.util.*
import androidx.compose.foundation.isSystemInDarkTheme
import com.lunaru.controlfinanciero.ui.theme.AppTheme
import com.lunaru.controlfinanciero.ui.components.AppDialog
import com.lunaru.controlfinanciero.ui.components.ShimmerList

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PersonalTabContent(viewModel: SaaSViewModel) {
    val employees by viewModel.empleados.collectAsState()
    val isLoadingData by viewModel.isLoadingData.collectAsState()
    val isAdmin by viewModel.isAdmin.collectAsState()

    var showAddEmployeeDialog by remember { mutableStateOf(value = false) }
    var editTargetEmployee by remember { mutableStateOf<Empleado?>(null) }
    var employeeToDelete by remember { mutableStateOf<Empleado?>(null) }

    // Employee Inputs
    var empName by remember { mutableStateOf("") }
    var empLastName by remember { mutableStateOf("") }
    var empCommission by remember { mutableStateOf("15.0") }
    var empActive by remember { mutableStateOf(true) }
    var empColor by remember { mutableStateOf("#FF2563EB") }

    val safeColors = listOf(
        "#FF2563EB", // Blue
        "#FF16A34A", // Green
        "#FF0D9488", // Teal
        "#FF0891B2", // Cyan
        "#FF0284C7", // Sky Blue
        "#FF059669", // Emerald
        "#FF4F46E5", // Indigo
        "#FF7C3AED", // Violet
        "#FF9333EA", // Purple
        "#FF475569", // Slate
        "#FF84CC16", // Lime
    )

    val cardBgColor = MaterialTheme.colorScheme.surface
    val mainTextColor = MaterialTheme.colorScheme.onSurface
    val secondaryTextColor = MaterialTheme.colorScheme.onSurfaceVariant
    val borderColor = MaterialTheme.colorScheme.outlineVariant

    Column(modifier = Modifier.fillMaxSize()) {
        SectionHeader(
            title = "Personal Registrado",
            subtitle = "Total: ${employees.size}",
            actionLabel = if (isAdmin) null else "Nuevo",
            onAction = {
                empName = ""
                empLastName = ""
                empCommission = "15.0"
                empActive = true
                empColor = "#FF2563EB"
                showAddEmployeeDialog = true
            },
        )

        Spacer(modifier = Modifier.height(AppTheme.dimens.itemSpacing))

        if (employees.isEmpty()) {
            if (isLoadingData) {
                ShimmerList()
            } else {
                EmptyState(
                    icon = Icons.Outlined.Person,
                    message = "No hay personal registrado.\nAgrega a tu equipo con el botón “Nuevo”.",
                )
            }
        } else {
            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(AppTheme.dimens.itemSpacing),
                modifier = Modifier.fillMaxSize()
            ) {
                items(employees) { emp ->
                    ListRow(
                        modifier = Modifier.animateItem(),
                        title = emp.fullName(),
                        subtitle = {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(top = 4.dp)
                            ) {
                                Text(
                                    "Comisión: ${emp.comision}%",
                                    style = AppTheme.typography.meta,
                                    color = secondaryTextColor
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                StatusBadge(
                                    text = if (emp.activa) "ACTIVA" else "INACTIVA",
                                    tone = if (emp.activa) BadgeTone.Positive else BadgeTone.Negative
                                )
                            }
                        },
                        onEdit = {
                            editTargetEmployee = emp
                            empName = emp.nombre
                            empLastName = emp.apellido
                            empCommission = emp.comision.toString()
                            empActive = emp.activa
                            empColor = emp.color
                        },
                        onDelete = { employeeToDelete = emp },
                        readOnly = isAdmin,
                    )
                }
            }
        }
    }

    // Modal dialogs
    if (showAddEmployeeDialog || editTargetEmployee != null) {
        val isEditing = editTargetEmployee != null
        AppDialog(onDismissRequest = {
            showAddEmployeeDialog = false
            editTargetEmployee = null
        }) {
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
                        text = if (isEditing) "Editar Empleada" else "Agregar Nueva Empleada",
                        fontWeight = FontWeight.Bold,
                        fontSize = 16.sp,
                        color = mainTextColor
                    )

                    OutlinedTextField(
                        value = empName,
                        onValueChange = { empName = it },
                        label = { Text("Nombre") },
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
                        value = empLastName,
                        onValueChange = { empLastName = it },
                        label = { Text("Apellido") },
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
                        value = empCommission,
                        onValueChange = { empCommission = it },
                        label = { Text("Porcentaje Comisión (%)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Done),
                        colors = appTextFieldColors(),
                        shape = RoundedCornerShape(AppTheme.dimens.fieldRadius),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Estado Activa:", fontSize = 14.sp, color = mainTextColor)
                        Switch(checked = empActive, onCheckedChange = { empActive = it })
                    }

                    Text("Color Distintivo:", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = mainTextColor)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        safeColors.take(6).forEach { colorHex ->
                            val color = Color(colorHex.toColorInt())
                            Box(
                                modifier = Modifier
                                    .size(32.dp)
                                    .clip(CircleShape)
                                    .background(color)
                                    .border(
                                        width = if (empColor == colorHex) 3.dp else 0.dp,
                                        color = if (empColor == colorHex) mainTextColor else Color.Transparent,
                                        shape = CircleShape
                                    )
                                    .clickable { empColor = colorHex }
                            )
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        safeColors.drop(6).forEach { colorHex ->
                            val color = Color(colorHex.toColorInt())
                            Box(
                                modifier = Modifier
                                    .size(32.dp)
                                    .clip(CircleShape)
                                    .background(color)
                                    .border(
                                        width = if (empColor == colorHex) 3.dp else 0.dp,
                                        color = if (empColor == colorHex) mainTextColor else Color.Transparent,
                                        shape = CircleShape
                                    )
                                    .clickable { empColor = colorHex }
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        OutlinedButton(
                            onClick = {
                                showAddEmployeeDialog = false
                                editTargetEmployee = null
                            },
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
                                val commVal = empCommission.toDoubleOrNull() ?: 15.0
                                if (empName.isNotBlank() && empLastName.isNotBlank()) {
                                    if (isEditing) {
                                        viewModel.updateEmpleado(editTargetEmployee!!.copy(nombre = empName, apellido = empLastName, comision = commVal, activa = empActive, color = empColor))
                                    } else {
                                        viewModel.saveEmpleado(empName, empLastName, commVal, empActive, empColor)
                                    }
                                    showAddEmployeeDialog = false
                                    editTargetEmployee = null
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

    if (employeeToDelete != null) {
        ConfirmDeleteDialog(
            message = "¿Deseas eliminar a ${employeeToDelete?.fullName()}?",
            onConfirm = {
                viewModel.deleteEmpleado(employeeToDelete!!.id)
                employeeToDelete = null
            },
            onDismiss = { employeeToDelete = null }
        )
    }
}
