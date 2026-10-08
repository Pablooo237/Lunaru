package com.example.ui.screens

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
import com.example.data.*
import com.example.viewmodel.SaaSViewModel
import kotlinx.coroutines.launch
import java.text.NumberFormat
import java.util.*
import androidx.compose.foundation.isSystemInDarkTheme

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ConfiguracionScreen(
    viewModel: SaaSViewModel,
    modifier: Modifier = Modifier
) {
    var selectedSettingTab by rememberSaveable { mutableIntStateOf(0) }
    val settingTabs = listOf(
        "Personal" to Icons.Default.People,
        "Clientes" to Icons.Default.Face,
        "Servicios" to Icons.AutoMirrored.Filled.ListAlt,
        "Pagos" to Icons.Default.Payment,
        "Gastos" to Icons.AutoMirrored.Filled.TrendingDown,
        "Notificaciones" to Icons.Default.Notifications
    )

    val bgColor = MaterialTheme.colorScheme.background
    val mainTextColor = MaterialTheme.colorScheme.onSurface
    val secondaryTextColor = MaterialTheme.colorScheme.onSurfaceVariant

    val snackbarHostState = remember { SnackbarHostState() }
    var showLogoutDialog by remember { mutableStateOf(false) }

    // Surface confirmed write results (success + error) from the ViewModel.
    LaunchedEffect(Unit) {
        viewModel.events.collect { event ->
            val msg = when (event) {
                is com.example.viewmodel.AppEvent.Success -> event.message
                is com.example.viewmodel.AppEvent.Error -> event.message
            }
            snackbarHostState.showSnackbar(msg)
        }
    }

    if (showLogoutDialog) {
        AlertDialog(
            onDismissRequest = { showLogoutDialog = false },
            title = { Text("Cerrar Sesión") },
            text = { Text("¿Estás segura de que deseas cerrar sesión?") },
            confirmButton = {
                TextButton(
                    onClick = {
                        showLogoutDialog = false
                        viewModel.logout()
                    },
                    colors = ButtonDefaults.textButtonColors(contentColor = Color(0xFFEF4444))
                ) {
                    Text("Cerrar Sesión")
                }
            },
            dismissButton = {
                TextButton(onClick = { showLogoutDialog = false }) {
                    Text("Cancelar")
                }
            }
        )
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = bgColor,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            Surface(
                color = bgColor,
                tonalElevation = 2.dp
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .statusBarsPadding()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "LUNARU",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = MaterialTheme.colorScheme.primary,
                            letterSpacing = 1.5.sp
                        )
                        Text(
                            text = "Panel de Gestión",
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold,
                            color = mainTextColor
                        )
                    }
                    TextButton(onClick = { showLogoutDialog = true }) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ExitToApp,
                            contentDescription = "Cerrar sesión",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Salir",
                            fontSize = 13.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(bgColor)
                .padding(innerPadding)
        ) {
            // Horizontal tabs selector
            ScrollableTabRow(
                selectedTabIndex = selectedSettingTab,
                containerColor = bgColor,
                contentColor = MaterialTheme.colorScheme.primary,
                edgePadding = 16.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                settingTabs.forEachIndexed { index, (label, icon) ->
                    Tab(
                        selected = selectedSettingTab == index,
                        onClick = { selectedSettingTab = index },
                        text = { Text(label, fontWeight = FontWeight.Bold, fontSize = 12.sp, color = if (selectedSettingTab == index) MaterialTheme.colorScheme.primary else secondaryTextColor) },
                        icon = { Icon(icon, contentDescription = label, tint = if (selectedSettingTab == index) MaterialTheme.colorScheme.primary else secondaryTextColor, modifier = Modifier.size(18.dp)) }
                    )
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .padding(16.dp)
            ) {
                when (selectedSettingTab) {
                    0 -> PersonalTabContent(viewModel)
                    1 -> ClientesTabContent(viewModel)
                    2 -> ServiciosTabContent(viewModel)
                    3 -> PagosTabContent(viewModel)
                    4 -> GastosTabContent(viewModel)
                    5 -> NotificacionesTabContent(viewModel)
                }
            }
        }
    }
}

// --- SUB-TAB: PERSONAL (EMPLOYEES) ---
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
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = MaterialTheme.colorScheme.onSurface,
                            unfocusedTextColor = MaterialTheme.colorScheme.onSurface,
                            focusedBorderColor = MaterialTheme.colorScheme.primary,
                            unfocusedBorderColor = MaterialTheme.colorScheme.outline
                        ),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    )

                    OutlinedTextField(
                        value = empLastName,
                        onValueChange = { empLastName = it },
                        label = { Text("Apellido") },
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = MaterialTheme.colorScheme.onSurface,
                            unfocusedTextColor = MaterialTheme.colorScheme.onSurface,
                            focusedBorderColor = MaterialTheme.colorScheme.primary,
                            unfocusedBorderColor = MaterialTheme.colorScheme.outline
                        ),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    )

                    OutlinedTextField(
                        value = empCommission,
                        onValueChange = { empCommission = it },
                        label = { Text("Porcentaje Comisión (%)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Done),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = MaterialTheme.colorScheme.onSurface,
                            unfocusedTextColor = MaterialTheme.colorScheme.onSurface,
                            focusedBorderColor = MaterialTheme.colorScheme.primary,
                            unfocusedBorderColor = MaterialTheme.colorScheme.outline
                        ),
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

// --- SUB-TAB: CLIENTES (CUSTOMERS LIST) ---
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ClientesTabContent(viewModel: SaaSViewModel) {
    val clients by viewModel.clientes.collectAsState()

    var showAddClientDialog by remember { mutableStateOf(false) }
    var editTargetClient by remember { mutableStateOf<Cliente?>(null) }
    var clientToDelete by remember { mutableStateOf<Cliente?>(null) }
    var cliName by remember { mutableStateOf("") }
    var cliLastName by remember { mutableStateOf("") }
    var cliCell by remember { mutableStateOf("") }

    var duplicateError by remember { mutableStateOf(false) }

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
            Column {
                Text("Clientes Registrados", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = mainTextColor)
                Text("Total: ${clients.size}", fontSize = 13.sp, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Medium)
            }
            Button(
                onClick = {
                    cliName = ""
                    cliLastName = ""
                    cliCell = ""
                    editTargetClient = null
                    duplicateError = false
                    showAddClientDialog = true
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

        if (clients.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text("No hay clientes registrados aún.", color = secondaryTextColor)
            }
        } else {
            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                items(clients) { client ->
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
                                Text(client.fullName(), fontWeight = FontWeight.Bold, color = mainTextColor)
                                Text("Celular: ${client.celular}", fontSize = 12.sp, color = secondaryTextColor, modifier = Modifier.padding(top = 2.dp))
                            }

                            Row {
                                IconButton(onClick = {
                                    editTargetClient = client
                                    cliName = client.nombre
                                    cliLastName = client.apellido
                                    cliCell = client.celular
                                    showAddClientDialog = true
                                }) {
                                    Icon(Icons.Default.Edit, "Editar", tint = secondaryTextColor)
                                }
                                IconButton(onClick = { clientToDelete = client }) {
                                    Icon(Icons.Default.Delete, "Eliminar", tint = Color(0xFFEF4444))
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAddClientDialog) {
        val isEditing = editTargetClient != null
        Dialog(onDismissRequest = {
            showAddClientDialog = false
            editTargetClient = null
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
                        text = if (isEditing) "Editar Datos de Clienta" else "Agregar Nueva Clienta",
                        fontWeight = FontWeight.Bold,
                        fontSize = 16.sp,
                        color = mainTextColor
                    )

                    OutlinedTextField(
                        value = cliName,
                        onValueChange = { cliName = it },
                        label = { Text("Nombre") },
                        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words, imeAction = ImeAction.Next),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = MaterialTheme.colorScheme.onSurface,
                            unfocusedTextColor = MaterialTheme.colorScheme.onSurface,
                            focusedBorderColor = MaterialTheme.colorScheme.primary,
                            unfocusedBorderColor = MaterialTheme.colorScheme.outline
                        ),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    )

                    OutlinedTextField(
                        value = cliLastName,
                        onValueChange = { cliLastName = it },
                        label = { Text("Apellido") },
                        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words, imeAction = ImeAction.Next),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = MaterialTheme.colorScheme.onSurface,
                            unfocusedTextColor = MaterialTheme.colorScheme.onSurface,
                            focusedBorderColor = MaterialTheme.colorScheme.primary,
                            unfocusedBorderColor = MaterialTheme.colorScheme.outline
                        ),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    )

                    OutlinedTextField(
                        value = cliCell,
                        onValueChange = { cliCell = it },
                        label = { Text("Número Celular") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone, imeAction = ImeAction.Done),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = MaterialTheme.colorScheme.onSurface,
                            unfocusedTextColor = MaterialTheme.colorScheme.onSurface,
                            focusedBorderColor = MaterialTheme.colorScheme.primary,
                            unfocusedBorderColor = MaterialTheme.colorScheme.outline
                        ),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    )

                    if (duplicateError) {
                        Surface(
                            color = MaterialTheme.colorScheme.errorContainer,
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(Icons.Default.Error, null, tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(16.dp))
                                Text(
                                    "Este cliente ya se encuentra registrado con estos datos.",
                                    color = MaterialTheme.colorScheme.onErrorContainer,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                        TextButton(onClick = {
                            showAddClientDialog = false
                            editTargetClient = null
                            duplicateError = false
                        }) {
                            Text("Cancelar", color = secondaryTextColor)
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Button(
                            onClick = {
                                if (cliName.isNotBlank() && cliLastName.isNotBlank() && cliCell.isNotBlank()) {
                                    duplicateError = false
                                    if (isEditing) {
                                        viewModel.updateCliente(editTargetClient!!.copy(nombre = cliName, apellido = cliLastName, celular = cliCell))
                                        showAddClientDialog = false
                                        editTargetClient = null
                                    } else {
                                        viewModel.saveCliente(
                                            cliName,
                                            cliLastName,
                                            cliCell,
                                            onAlreadyExists = {
                                                duplicateError = true
                                            },
                                            onSuccess = {
                                                duplicateError = false
                                                showAddClientDialog = false
                                                editTargetClient = null
                                            }
                                        )
                                    }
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

    if (clientToDelete != null) {
        AlertDialog(
            onDismissRequest = { clientToDelete = null },
            title = { Text("Confirmar Eliminación") },
            text = { Text("¿Deseas eliminar a ${clientToDelete?.fullName()}?") },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.deleteCliente(clientToDelete!!.id)
                        clientToDelete = null
                    },
                    colors = ButtonDefaults.textButtonColors(contentColor = Color(0xFFEF4444))
                ) { Text("Eliminar") }
            },
            dismissButton = {
                TextButton(onClick = { clientToDelete = null }) { Text("Cancelar") }
            }
        )
    }
}

// --- SUB-TAB: SERVICIOS (SERVICES MANAGEMENT) ---
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ServiciosTabContent(viewModel: SaaSViewModel) {
    val servicios by viewModel.servicios.collectAsState(initial = emptyList())
    var showAddDialog by remember { mutableStateOf(false) }
    var editTarget by remember { mutableStateOf<Servicio?>(null) }
    var serviceToDelete by remember { mutableStateOf<Servicio?>(null) }

    var name by remember { mutableStateOf("") }
    var price by remember { mutableStateOf("") }
    var desc by remember { mutableStateOf("") }
    var isExtra by remember { mutableStateOf(false) }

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
            Text("Servicios Ofrecidos", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = mainTextColor)
            Button(
                onClick = {
                    name = ""
                    price = ""
                    desc = ""
                    isExtra = false
                    editTarget = null
                    showAddDialog = true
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

        if (servicios.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text("No hay servicios registrados.", color = secondaryTextColor)
            }
        } else {
            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                items(servicios) { serv ->
                    Card(
                        shape = RoundedCornerShape(24.dp),
                        colors = CardDefaults.cardColors(containerColor = cardBgColor),
                        border = BorderStroke(1.dp, borderColor),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(serv.nombre, fontWeight = FontWeight.Bold, color = mainTextColor, fontSize = 14.sp)
                                    if (serv.esExtra) {
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Surface(
                                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f),
                                            shape = RoundedCornerShape(4.dp)
                                        ) {
                                            Text(
                                                "EXTRA",
                                                fontSize = 9.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp)
                                            )
                                        }
                                    }
                                }
                                if (serv.descripcion.isNotBlank()) {
                                    Text(serv.descripcion, fontSize = 12.sp, color = secondaryTextColor, modifier = Modifier.padding(top = 2.dp))
                                }
                                Text("Costo: $${serv.precio}", fontSize = 13.sp, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 4.dp))
                            }

                            Row {
                                IconButton(onClick = {
                                    editTarget = serv
                                    name = serv.nombre
                                    price = serv.precio.toString()
                                    desc = serv.descripcion
                                    isExtra = serv.esExtra
                                    showAddDialog = true
                                }) {
                                    Icon(Icons.Default.Edit, "Editar", tint = secondaryTextColor)
                                }
                                IconButton(onClick = { serviceToDelete = serv }) {
                                    Icon(Icons.Default.Delete, "Eliminar", tint = Color(0xFFEF4444))
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAddDialog) {
        Dialog(onDismissRequest = { showAddDialog = false }) {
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
                        text = if (editTarget != null) "Editar Servicio" else "Agregar Servicio",
                        fontWeight = FontWeight.Bold,
                        fontSize = 16.sp,
                        color = mainTextColor
                    )

                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it },
                        label = { Text("Nombre del Servicio") },
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = MaterialTheme.colorScheme.onSurface,
                            unfocusedTextColor = MaterialTheme.colorScheme.onSurface,
                            focusedBorderColor = MaterialTheme.colorScheme.primary,
                            unfocusedBorderColor = MaterialTheme.colorScheme.outline
                        ),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    )

                    OutlinedTextField(
                        value = price,
                        onValueChange = { price = it },
                        label = { Text("Precio/Costo ($)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Done),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = MaterialTheme.colorScheme.onSurface,
                            unfocusedTextColor = MaterialTheme.colorScheme.onSurface,
                            focusedBorderColor = MaterialTheme.colorScheme.primary,
                            unfocusedBorderColor = MaterialTheme.colorScheme.outline
                        ),
                        shape = RoundedCornerShape(10.dp),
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

                    OutlinedTextField(
                        value = desc,
                        onValueChange = { desc = it },
                        label = { Text("Descripción") },
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = MaterialTheme.colorScheme.onSurface,
                            unfocusedTextColor = MaterialTheme.colorScheme.onSurface,
                            focusedBorderColor = MaterialTheme.colorScheme.primary,
                            unfocusedBorderColor = MaterialTheme.colorScheme.outline
                        ),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    )

                    Spacer(modifier = Modifier.height(8.dp))

                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                        TextButton(onClick = { showAddDialog = false }) {
                            Text("Cancelar", color = secondaryTextColor)
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Button(
                            onClick = {
                                val pVal = price.toDoubleOrNull() ?: 0.0
                                if (name.isNotBlank()) {
                                    if (editTarget != null) {
                                        viewModel.updateServicio(editTarget!!.copy(nombre = name, precio = pVal, descripcion = desc, esExtra = isExtra))
                                    } else {
                                        viewModel.saveServicio(name, pVal, desc, isExtra)
                                    }
                                    showAddDialog = false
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

    if (serviceToDelete != null) {
        AlertDialog(
            onDismissRequest = { serviceToDelete = null },
            title = { Text("Confirmar Eliminación") },
            text = { Text("¿Deseas eliminar el servicio ${serviceToDelete?.nombre}?") },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.deleteServicio(serviceToDelete!!.id)
                        serviceToDelete = null
                    },
                    colors = ButtonDefaults.textButtonColors(contentColor = Color(0xFFEF4444))
                ) { Text("Eliminar") }
            },
            dismissButton = {
                TextButton(onClick = { serviceToDelete = null }) { Text("Cancelar") }
            }
        )
    }
}

// --- SUB-TAB: PAGOS (MANAGE PAYMENT METHODS) ---
@Composable
fun PagosTabContent(viewModel: SaaSViewModel) {
    val localConfig by viewModel.config.collectAsState()
    val paymentMethods = localConfig.paymentMethods

    var showAddDialog by remember { mutableStateOf(false) }
    var newMethod by remember { mutableStateOf("") }
    var methodToDelete by remember { mutableStateOf<String?>(null) }

    val mainTextColor = MaterialTheme.colorScheme.onSurface
    val secondaryTextColor = MaterialTheme.colorScheme.onSurfaceVariant
    val borderColor = MaterialTheme.colorScheme.outlineVariant

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Métodos de Pago", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = mainTextColor)
            Button(
                onClick = {
                    newMethod = ""
                    showAddDialog = true
                },
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                shape = RoundedCornerShape(12.dp)
            ) {
                Icon(Icons.Default.Add, "Agregar")
                Spacer(modifier = Modifier.width(4.dp))
                Text("Nuevo")
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        if (paymentMethods.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text("No hay métodos de pago configurados.", color = secondaryTextColor)
            }
        } else {
            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                items(paymentMethods) { method ->
                    Card(
                        shape = RoundedCornerShape(24.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, borderColor),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(method, fontWeight = FontWeight.Bold, color = mainTextColor)
                            IconButton(onClick = { methodToDelete = method }) {
                                Icon(Icons.Default.Delete, "Eliminar", tint = MaterialTheme.colorScheme.error)
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAddDialog) {
        Dialog(onDismissRequest = { showAddDialog = false }) {
            Card(
                shape = RoundedCornerShape(24.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text("Nuevo Método de Pago", fontWeight = FontWeight.Bold, fontSize = 16.sp, color = mainTextColor)
                    OutlinedTextField(
                        value = newMethod,
                        onValueChange = { newMethod = it },
                        label = { Text("Nombre del Método") },
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = mainTextColor,
                            unfocusedTextColor = mainTextColor,
                            focusedBorderColor = MaterialTheme.colorScheme.primary,
                            unfocusedBorderColor = MaterialTheme.colorScheme.outline
                        ),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                        TextButton(onClick = { showAddDialog = false }) {
                            Text("Cancelar", color = secondaryTextColor)
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Button(
                            onClick = {
                                if (newMethod.isNotBlank()) {
                                    val newList = paymentMethods + newMethod
                                    viewModel.saveConfig(
                                        localConfig.corteHour,
                                        localConfig.nightNotifyHour,
                                        localConfig.hoursAhead,
                                        localConfig.whatsappTemplate,
                                        newList,
                                        localConfig.expenseCategories
                                    )
                                    showAddDialog = false
                                }
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary)
                        ) {
                            Text("Guardar")
                        }
                    }
                }
            }
        }
    }

    if (methodToDelete != null) {
        AlertDialog(
            onDismissRequest = { methodToDelete = null },
            title = { Text("Confirmar Eliminación") },
            text = { Text("¿Deseas eliminar el método de pago $methodToDelete?") },
            confirmButton = {
                TextButton(
                    onClick = {
                        val newList = paymentMethods.filter { it != methodToDelete }
                        viewModel.saveConfig(localConfig.corteHour, localConfig.nightNotifyHour, localConfig.hoursAhead, localConfig.whatsappTemplate, newList, localConfig.expenseCategories)
                        methodToDelete = null
                    },
                    colors = ButtonDefaults.textButtonColors(contentColor = Color(0xFFEF4444))
                ) { Text("Eliminar") }
            },
            dismissButton = {
                TextButton(onClick = { methodToDelete = null }) { Text("Cancelar") }
            }
        )
    }
}

// --- SUB-TAB: GASTOS (MANAGE EXPENSE CATEGORIES) ---
@Composable
fun GastosTabContent(viewModel: SaaSViewModel) {
    val localConfig by viewModel.config.collectAsState()
    val categories = localConfig.expenseCategories

    var showAddDialog by remember { mutableStateOf(false) }
    var newCategory by remember { mutableStateOf("") }
    var categoryToDelete by remember { mutableStateOf<String?>(null) }

    val mainTextColor = MaterialTheme.colorScheme.onSurface
    val secondaryTextColor = MaterialTheme.colorScheme.onSurfaceVariant
    val borderColor = MaterialTheme.colorScheme.outlineVariant

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Categorías de Gastos", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = mainTextColor)
            Button(
                onClick = {
                    newCategory = ""
                    showAddDialog = true
                },
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                shape = RoundedCornerShape(12.dp)
            ) {
                Icon(Icons.Default.Add, "Agregar")
                Spacer(modifier = Modifier.width(4.dp))
                Text("Nuevo")
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        if (categories.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text("No hay categorías de gastos configuradas.", color = secondaryTextColor)
            }
        } else {
            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                items(categories) { cat ->
                    Card(
                        shape = RoundedCornerShape(24.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, borderColor),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(cat, fontWeight = FontWeight.Bold, color = mainTextColor)
                            if (cat != "Personal") {
                                IconButton(onClick = { categoryToDelete = cat }) {
                                    Icon(Icons.Default.Delete, "Eliminar", tint = MaterialTheme.colorScheme.error)
                                }
                            } else {
                                // Optional: show a lock icon or nothing to indicate it's protected
                                Icon(
                                    imageVector = Icons.Default.Lock,
                                    contentDescription = "Protegido",
                                    tint = secondaryTextColor.copy(alpha = 0.5f),
                                    modifier = Modifier.padding(12.dp).size(18.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAddDialog) {
        Dialog(onDismissRequest = { showAddDialog = false }) {
            Card(
                shape = RoundedCornerShape(24.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text("Nueva Categoría de Gasto", fontWeight = FontWeight.Bold, fontSize = 16.sp, color = mainTextColor)
                    OutlinedTextField(
                        value = newCategory,
                        onValueChange = { newCategory = it },
                        label = { Text("Nombre de la Categoría") },
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = mainTextColor,
                            unfocusedTextColor = mainTextColor,
                            focusedBorderColor = MaterialTheme.colorScheme.primary,
                            unfocusedBorderColor = MaterialTheme.colorScheme.outline
                        ),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                        TextButton(onClick = { showAddDialog = false }) {
                            Text("Cancelar", color = secondaryTextColor)
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Button(
                            onClick = {
                                if (newCategory.isNotBlank()) {
                                    val newList = categories + newCategory
                                    viewModel.saveConfig(
                                        localConfig.corteHour,
                                        localConfig.nightNotifyHour,
                                        localConfig.hoursAhead,
                                        localConfig.whatsappTemplate,
                                        localConfig.paymentMethods,
                                        newList
                                    )
                                    showAddDialog = false
                                }
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary)
                        ) {
                            Text("Guardar")
                        }
                    }
                }
            }
        }
    }

    if (categoryToDelete != null) {
        AlertDialog(
            onDismissRequest = { categoryToDelete = null },
            title = { Text("Confirmar Eliminación") },
            text = { Text("¿Deseas eliminar la categoría de gasto ${categoryToDelete}?") },
            confirmButton = {
                TextButton(
                    onClick = {
                        if (categoryToDelete != "Personal") {
                            val newList = categories.filter { it != categoryToDelete }
                            viewModel.saveConfig(localConfig.corteHour, localConfig.nightNotifyHour, localConfig.hoursAhead, localConfig.whatsappTemplate, localConfig.paymentMethods, newList)
                        }
                        categoryToDelete = null
                    },
                    colors = ButtonDefaults.textButtonColors(contentColor = Color(0xFFEF4444))
                ) { Text("Eliminar") }
            },
            dismissButton = {
                TextButton(onClick = { categoryToDelete = null }) { Text("Cancelar") }
            }
        )
    }
}

// --- SUB-TAB: NOTIFICACIONES (SETTINGS EDITOR) ---
@Composable
fun NotificacionesTabContent(viewModel: SaaSViewModel) {
    val localConfig by viewModel.config.collectAsState()

    var corteHour by remember { mutableStateOf(localConfig.corteHour.toString()) }
    var nightNotifyHour by remember { mutableStateOf(localConfig.nightNotifyHour.toString()) }
    var hoursAhead by remember { mutableStateOf(localConfig.hoursAhead.toString()) }
    var whatsappTemplateText by remember { mutableStateOf(localConfig.whatsappTemplate) }

    // Update form when state changes
    LaunchedEffect(localConfig) {
        corteHour = localConfig.corteHour.toString()
        nightNotifyHour = localConfig.nightNotifyHour.toString()
        hoursAhead = localConfig.hoursAhead.toString()
        whatsappTemplateText = localConfig.whatsappTemplate
    }

    val mainTextColor = MaterialTheme.colorScheme.onSurface
    val secondaryTextColor = MaterialTheme.colorScheme.onSurfaceVariant
    val borderColor = MaterialTheme.colorScheme.outlineVariant

    val context = androidx.compose.ui.platform.LocalContext.current
    // Lifecycle-aware: re-checks when the app resumes (e.g. after granting in settings).
    val hasNotificationPermission = com.example.ui.components.rememberHasNotificationPermission()

    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedTextColor = mainTextColor,
        unfocusedTextColor = mainTextColor,
        focusedLabelColor = MaterialTheme.colorScheme.primary,
        unfocusedLabelColor = secondaryTextColor,
        focusedBorderColor = MaterialTheme.colorScheme.primary,
        unfocusedBorderColor = MaterialTheme.colorScheme.outline,
        cursorColor = MaterialTheme.colorScheme.primary
    )

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        if (!hasNotificationPermission) {
            item {
                Surface(
                    color = MaterialTheme.colorScheme.errorContainer,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            Icons.Default.Warning,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.error
                        )
                        Text(
                            "Las notificaciones están desactivadas. No recibirás recordatorios en este dispositivo.",
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }
            }
        }

        item {
            Text("Lógica de Notificaciones Locales", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = mainTextColor)
        }

        item {
            OutlinedTextField(
                value = corteHour,
                onValueChange = { corteHour = it },
                label = { Text("Hora Límite de Corte (Formato 24H)") },
                placeholder = { Text("Ej: 11 (para las 11:00 AM)") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Done),
                colors = fieldColors,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            )
        }

        item {
            OutlinedTextField(
                value = nightNotifyHour,
                onValueChange = { nightNotifyHour = it },
                label = { Text("Hora de Envío Nocturno (Formato 24H)") },
                placeholder = { Text("Ej: 19 (para las 7:00 PM)") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Done),
                colors = fieldColors,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            )
        }

        item {
            OutlinedTextField(
                value = hoursAhead,
                onValueChange = { hoursAhead = it },
                label = { Text("Horas de Antelación") },
                placeholder = { Text("Ej: 2") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Done),
                colors = fieldColors,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            )
        }

        item {
            HorizontalDivider(color = borderColor, modifier = Modifier.padding(vertical = 4.dp))
            Text("Plantilla de Texto para WhatsApp Business", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = mainTextColor)
        }

        item {
            OutlinedTextField(
                value = whatsappTemplateText,
                onValueChange = { whatsappTemplateText = it },
                label = { Text("Mensaje Base") },
                minLines = 4,
                maxLines = 6,
                colors = fieldColors,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            )
        }

        item {
            Surface(
                color = MaterialTheme.colorScheme.primaryContainer,
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(10.dp)) {
                    val labelColor = MaterialTheme.colorScheme.onPrimaryContainer
                    Text("Variables Soportadas:", fontWeight = FontWeight.Bold, fontSize = 11.sp, color = labelColor)
                    Text("{nombre_del_local} - Inserta el nombre de tu salón", fontSize = 11.sp, color = labelColor)
                    Text("{fecha_cita} - Inserta la fecha", fontSize = 11.sp, color = labelColor)
                    Text("{hora_cita} - Inserta la hora", fontSize = 11.sp, color = labelColor)
                }
            }
        }

        item {
            Button(
                onClick = {
                    val corte = corteHour.toIntOrNull() ?: 11
                    val night = nightNotifyHour.toIntOrNull() ?: 19
                    val ahead = hoursAhead.toIntOrNull() ?: 2
                    viewModel.saveConfig(corte, night, ahead, whatsappTemplateText, localConfig.paymentMethods, localConfig.expenseCategories)
                },
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
            ) {
                Icon(Icons.Default.Save, "Guardar")
                Spacer(modifier = Modifier.width(8.dp))
                Text("Guardar Parámetros de Notificaciones", fontWeight = FontWeight.Bold)
            }
        }
    }
}
