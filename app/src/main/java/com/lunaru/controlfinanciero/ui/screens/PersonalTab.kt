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
import com.lunaru.controlfinanciero.ui.components.appTextFieldColors
import com.lunaru.controlfinanciero.viewmodel.SaaSViewModel
import kotlinx.coroutines.launch
import java.text.NumberFormat
import java.util.*
import androidx.compose.foundation.isSystemInDarkTheme

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PersonalTabContent(viewModel: SaaSViewModel) {
    val employees by viewModel.empleados.collectAsState()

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
    val isDark = cardBgColor.luminance() < 0.5f
    val mainTextColor = MaterialTheme.colorScheme.onSurface
    val secondaryTextColor = MaterialTheme.colorScheme.onSurfaceVariant
    val borderColor = MaterialTheme.colorScheme.outlineVariant

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Personal Registrado", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = mainTextColor)
            Button(
                onClick = {
                    empName = ""
                    empLastName = ""
                    empCommission = "15.0"
                    empActive = true
                    empColor = "#FF2563EB"
                    showAddEmployeeDialog = true
                },
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                shape = RoundedCornerShape(12.dp)
            ) {
                Icon(Icons.Default.Add, "Agregar", tint = Color.White)
                Spacer(modifier = Modifier.width(4.dp))
                Text("Nuevo", color = Color.White)
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        if (employees.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text("No hay personal registrado.", color = secondaryTextColor)
            }
        } else {
            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                items(employees) { emp ->
                    Card(
                        shape = RoundedCornerShape(24.dp),
                        colors = CardDefaults.cardColors(containerColor = cardBgColor),
                        border = BorderStroke(1.dp, borderColor),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text(emp.fullName(), fontWeight = FontWeight.Bold, color = mainTextColor)
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.padding(top = 4.dp)
                                ) {
                                    Text("Comisión: ${emp.comision}%", fontSize = 12.sp, color = secondaryTextColor)
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Surface(
                                        color = if (emp.activa) Color(0xFFD1FAE5).copy(alpha = if (isDark) 0.15f else 1.0f) else Color(0xFFFEE2E2).copy(alpha = if (isDark) 0.15f else 1.0f),
                                        shape = RoundedCornerShape(4.dp)
                                    ) {
                                        Text(
                                            text = if (emp.activa) "ACTIVA" else "INACTIVA",
                                            color = if (emp.activa) Color(0xFF047857) else Color(0xFFB91C1C),
                                            fontSize = 9.sp,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp)
                                        )
                                    }
                                }
                            }

                            Row {
                                IconButton(onClick = {
                                    editTargetEmployee = emp
                                    empName = emp.nombre
                                    empLastName = emp.apellido
                                    empCommission = emp.comision.toString()
                                    empActive = emp.activa
                                    empColor = emp.color
                                }) {
                                    Icon(Icons.Default.Edit, "Editar", tint = secondaryTextColor)
                                }
                                IconButton(onClick = { employeeToDelete = emp }) {
                                    Icon(Icons.Default.Delete, "Eliminar", tint = Color(0xFFEF4444))
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    // Modal dialogs
    if (showAddEmployeeDialog || editTargetEmployee != null) {
        val isEditing = editTargetEmployee != null
        Dialog(onDismissRequest = {
            showAddEmployeeDialog = false
            editTargetEmployee = null
        }) {
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = cardBgColor),
                modifier = Modifier.fillMaxWidth()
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
                        colors = appTextFieldColors(),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    )

                    OutlinedTextField(
                        value = empLastName,
                        onValueChange = { empLastName = it },
                        label = { Text("Apellido") },
                        colors = appTextFieldColors(),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    )

                    OutlinedTextField(
                        value = empCommission,
                        onValueChange = { empCommission = it },
                        label = { Text("Porcentaje Comisión (%)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Done),
                        colors = appTextFieldColors(),
                        shape = RoundedCornerShape(10.dp),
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
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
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
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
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

                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                        TextButton(onClick = {
                            showAddEmployeeDialog = false
                            editTargetEmployee = null
                        }) {
                            Text("Cancelar", color = secondaryTextColor)
                        }
                        Spacer(modifier = Modifier.width(8.dp))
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
                            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary)
                        ) {
                            Text("Guardar", color = Color.White)
                        }
                    }
                }
            }
        }
    }

    if (employeeToDelete != null) {
        AlertDialog(
            onDismissRequest = { employeeToDelete = null },
            title = { Text("Confirmar Eliminación") },
            text = { Text("¿Deseas eliminar a ${employeeToDelete?.fullName()}?") },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.deleteEmpleado(employeeToDelete!!.id)
                        employeeToDelete = null
                    },
                    colors = ButtonDefaults.textButtonColors(contentColor = Color(0xFFEF4444))
                ) { Text("Eliminar") }
            },
            dismissButton = {
                TextButton(onClick = { employeeToDelete = null }) { Text("Cancelar") }
            }
        )
    }
}
