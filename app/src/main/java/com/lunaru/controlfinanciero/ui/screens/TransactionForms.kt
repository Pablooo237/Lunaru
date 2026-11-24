package com.lunaru.controlfinanciero.ui.screens

import androidx.compose.animation.core.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.material3.MenuAnchorType
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.lunaru.controlfinanciero.data.*
import com.lunaru.controlfinanciero.viewmodel.SaaSViewModel
import kotlinx.coroutines.launch
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.*
import com.lunaru.controlfinanciero.ui.theme.AppTheme

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun IncomeFormContent(
    viewModel: SaaSViewModel,
    formatCurrency: NumberFormat,
    modifier: Modifier = Modifier,
    onSave: () -> Unit,
) {
    // Collect dropdown parameters from setup
    val allEmployees by viewModel.empleados.collectAsState()
    val activeEmployees = remember(allEmployees) { allEmployees.filter { it.activa } }
    val localConfig by viewModel.config.collectAsState()
    val dbServices by viewModel.servicios.collectAsState()

    val services = remember(dbServices) {
        dbServices.asSequence()
            .filter { !it.esExtra }
            .sortedWith(
                compareBy<Servicio> {
                    val firstChar = it.nombre.trim().firstOrNull()
                    if ((firstChar != null) && (!firstChar.isLetterOrDigit())) 0 else 1
                }.thenBy { it.nombre.trim().lowercase() },
            )
            .map { Pair(it.nombre, it.precio) }
            .toList()
            .ifEmpty {
                listOf(Pair("Corte de Cabello", 15.0), Pair("Lavado & Peinado", 12.0))
            }
    }

    val extraServices = remember(dbServices) {
        dbServices.asSequence()
            .filter { it.esExtra }
            .sortedWith(
                compareBy<Servicio> {
                    val firstChar = it.nombre.trim().firstOrNull()
                    if ((firstChar != null) && (!firstChar.isLetterOrDigit())) 0 else 1
                }.thenBy { it.nombre.trim().lowercase() },
            )
            .map { Pair(it.nombre, it.precio) }
            .toList()
    }

    val paymentMethods = localConfig.paymentMethods

    // State
    var selectedServices by remember { mutableStateOf(setOf<String>()) }
    var serviceMontoInput by remember { mutableStateOf("") }

    var selectedExtraService by remember { mutableStateOf<String?>(null) }
    var extraServiceMonto by remember { mutableDoubleStateOf(0.0) }

    var extraMontoInput by remember { mutableStateOf("") }
    var selectedEmployee by remember { mutableStateOf("") }
    var selectedPayment by remember { mutableStateOf("") }
    var note by remember { mutableStateOf("") }
    
    val context = androidx.compose.ui.platform.LocalContext.current
    var selectedDate by remember { mutableStateOf(Date()) }
    val sdfDateDisplay = remember { SimpleDateFormat("dd/MM/yyyy", Locale.getDefault()) }

    // Validation state
    var showError by remember { mutableStateOf(value = false) }

    // Dropdown expanding helpers
    var serviceExpanded by remember { mutableStateOf(value = false) }
    var extraServiceExpanded by remember { mutableStateOf(value = false) }
    var employeeExpanded by remember { mutableStateOf(value = false) }
    var paymentExpanded by remember { mutableStateOf(value = false) }

    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedTextColor = MaterialTheme.colorScheme.onSurface,
        unfocusedTextColor = MaterialTheme.colorScheme.onSurface,
        focusedLabelColor = MaterialTheme.colorScheme.primary,
        unfocusedLabelColor = MaterialTheme.colorScheme.onSurfaceVariant,
        focusedBorderColor = MaterialTheme.colorScheme.primary,
        unfocusedBorderColor = MaterialTheme.colorScheme.outline,
    )

    // Dynamic calculations in real-time
    val serviceMontoVal = serviceMontoInput.toDoubleOrNull() ?: 0.0
    val manualExtraVal = remember(extraMontoInput) { extraMontoInput.toDoubleOrNull() ?: 0.0 }
    val totalVal = serviceMontoVal + extraServiceMonto + manualExtraVal

    Text(
        text = "Registrar un Ingreso (Venta de Servicio)",
        style = AppTheme.typography.sectionTitle,
        color = MaterialTheme.colorScheme.onSurface,
        modifier = modifier.padding(bottom = 12.dp),
    )

    // Date Picker Selector
    OutlinedTextField(
        value = sdfDateDisplay.format(selectedDate),
        onValueChange = {},
        readOnly = true,
        label = { Text("Fecha del Servicio") },
        leadingIcon = { Icon(Icons.Default.CalendarToday, contentDescription = null) },
        trailingIcon = {
            IconButton(
                onClick = {
                    val calendar = Calendar.getInstance().apply { time = selectedDate }
                    android.app.DatePickerDialog(
                        context,
                        { _, year, month, dayOfMonth ->
                            calendar.apply {
                                set(Calendar.YEAR, year)
                                set(Calendar.MONTH, month)
                                set(Calendar.DAY_OF_MONTH, dayOfMonth)
                            }
                            selectedDate = calendar.time
                        },
                        calendar[Calendar.YEAR],
                        calendar[Calendar.MONTH],
                        calendar[Calendar.DAY_OF_MONTH],
                    ).show()
                },
            ) {
                Icon(Icons.Default.EditCalendar, contentDescription = "Cambiar Fecha")
            }
        },
        colors = fieldColors,
        modifier = Modifier.fillMaxWidth().clickable {
            val calendar = Calendar.getInstance().apply { time = selectedDate }
            android.app.DatePickerDialog(
                context,
                { _, year, month, dayOfMonth ->
                    calendar.apply {
                        set(Calendar.YEAR, year)
                        set(Calendar.MONTH, month)
                        set(Calendar.DAY_OF_MONTH, dayOfMonth)
                    }
                    selectedDate = calendar.time
                },
                calendar[Calendar.YEAR],
                calendar[Calendar.MONTH],
                calendar[Calendar.DAY_OF_MONTH],
            ).show()
        },
        shape = RoundedCornerShape(12.dp),
        singleLine = true,
    )

    Spacer(modifier = Modifier.height(12.dp))

    // Service Selector
    ExposedDropdownMenuBox(
        expanded = serviceExpanded,
        onExpandedChange = { serviceExpanded = !serviceExpanded },
        modifier = Modifier.fillMaxWidth(),
    ) {
        OutlinedTextField(
            readOnly = true,
            value = selectedServices.joinToString(", "),
            onValueChange = {},
            label = { Text("Selección de Servicio") },
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = serviceExpanded) },
            colors = fieldColors,
            modifier = Modifier
                .fillMaxWidth()
                .menuAnchor(MenuAnchorType.PrimaryNotEditable),
            shape = RoundedCornerShape(12.dp),
            singleLine = true,
        )
        ExposedDropdownMenu(
            expanded = serviceExpanded,
            onDismissRequest = { serviceExpanded = false },
        ) {
            services.forEach { (name, price) ->
                val isSelected = selectedServices.contains(name)
                DropdownMenuItem(
                    text = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(checked = isSelected, onCheckedChange = null)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("$name (${formatCurrency.format(price)})")
                        }
                    },
                    onClick = {
                        val newSelected = if (isSelected) {
                            // Minimum one service mandatory
                            if (selectedServices.size > 1) selectedServices - name else selectedServices
                        } else {
                            selectedServices + name
                        }
                        
                        if (newSelected != selectedServices) {
                            selectedServices = newSelected
                            val totalServicesPrice = services.asSequence().filter { it.first in newSelected }.sumOf { it.second }
                            serviceMontoInput = totalServicesPrice.toString()
                        }
                    },
                )
            }
        }
    }

    Spacer(modifier = Modifier.height(12.dp))

    // Monto Base
    OutlinedTextField(
        value = serviceMontoInput,
        onValueChange = { 
            serviceMontoInput = it
            if (showError && (it.toDoubleOrNull() != null) && (it.toDouble() > 0)) showError = false
        },
        label = { Text("Costo del Servicio ($) *") },
        isError = showError && (serviceMontoInput.isBlank() || (serviceMontoInput.toDoubleOrNull() == null) || (serviceMontoInput.toDouble() <= 0)),
        supportingText = if (showError && (serviceMontoInput.isBlank() || (serviceMontoInput.toDoubleOrNull() == null) || (serviceMontoInput.toDouble() <= 0))) {
            {
                if (serviceMontoInput.isBlank()) {
                    Text("El monto es obligatorio", color = MaterialTheme.colorScheme.error)
                } else {
                    Text("Ingrese un monto válido mayor a 0", color = MaterialTheme.colorScheme.error)
                }
            }
        } else null,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Done),
        colors = fieldColors,
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        singleLine = true,
    )

    Spacer(modifier = Modifier.height(12.dp))

    // Extra Service Selector (Optional)
    if (extraServices.isNotEmpty()) {
        ExposedDropdownMenuBox(
            expanded = extraServiceExpanded,
            onExpandedChange = { extraServiceExpanded = !extraServiceExpanded },
            modifier = Modifier.fillMaxWidth(),
        ) {
            OutlinedTextField(
                readOnly = true,
                value = if (selectedExtraService != null) "$selectedExtraService (${formatCurrency.format(extraServiceMonto)})" else "",
                onValueChange = {},
                placeholder = { Text("Seleccionar un Extra (Opcional)") },
                label = { Text("Extra Predefinido") },
                trailingIcon = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (selectedExtraService != null) {
                            IconButton(
                                onClick = {
                                    selectedExtraService = null
                                    extraServiceMonto = 0.0
                                },
                            ) {
                                Icon(Icons.Default.Clear, "Limpiar", modifier = Modifier.size(18.dp))
                            }
                        }
                        ExposedDropdownMenuDefaults.TrailingIcon(expanded = extraServiceExpanded)
                    }
                },
                colors = fieldColors,
                modifier = Modifier
                    .fillMaxWidth()
                    .menuAnchor(MenuAnchorType.PrimaryNotEditable),
                shape = RoundedCornerShape(12.dp),
                singleLine = true,
            )
            ExposedDropdownMenu(
                expanded = extraServiceExpanded,
                onDismissRequest = { extraServiceExpanded = false },
            ) {
                extraServices.forEach { (name, price) ->
                    DropdownMenuItem(
                        text = { Text("$name (${formatCurrency.format(price)})") },
                        onClick = {
                            selectedExtraService = name
                            extraServiceMonto = price
                            extraServiceExpanded = false
                        },
                    )
                }
            }
        }
        Spacer(modifier = Modifier.height(12.dp))
    }

    // Extras Manuales
    OutlinedTextField(
        value = extraMontoInput,
        onValueChange = { extraMontoInput = it },
        placeholder = { Text("0.0") },
        label = { Text("Otros Cargos / Extras Manuales ($)") },
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Done),
        colors = fieldColors,
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        singleLine = true,
    )

    Spacer(modifier = Modifier.height(12.dp))

    // Employee Selection
    ExposedDropdownMenuBox(
        expanded = employeeExpanded,
        onExpandedChange = { employeeExpanded = !employeeExpanded },
        modifier = Modifier.fillMaxWidth(),
    ) {
        OutlinedTextField(
            readOnly = true,
            value = selectedEmployee,
            onValueChange = {},
            label = { Text("Colaboradora que realizó el trabajo *") },
            placeholder = { Text("Seleccionar colaboradora...") },
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = employeeExpanded) },
            isError = showError && selectedEmployee.isBlank(),
            supportingText = if (showError && selectedEmployee.isBlank()) {
                { Text("Debes seleccionar una colaboradora", color = MaterialTheme.colorScheme.error) }
            } else null,
            colors = fieldColors,
            modifier = Modifier
                .fillMaxWidth()
                .menuAnchor(MenuAnchorType.PrimaryNotEditable),
            shape = RoundedCornerShape(12.dp),
            singleLine = true,
        )
        ExposedDropdownMenu(
            expanded = employeeExpanded,
            onDismissRequest = { employeeExpanded = false },
        ) {
            if (activeEmployees.isEmpty()) {
                DropdownMenuItem(
                    text = { Text("No hay personal activo. Actívalos en Gestión.") },
                    onClick = { employeeExpanded = false },
                )
            } else {
                activeEmployees.forEach { emp ->
                    DropdownMenuItem(
                        text = { Text(emp.fullName()) },
                        onClick = {
                            selectedEmployee = emp.fullName()
                            employeeExpanded = false
                        },
                    )
                }
            }
        }
    }

    Spacer(modifier = Modifier.height(12.dp))

    // Method Payment Selector (mandatory: never save an income without it)
    ExposedDropdownMenuBox(
        expanded = paymentExpanded,
        onExpandedChange = { paymentExpanded = !paymentExpanded },
        modifier = Modifier.fillMaxWidth(),
    ) {
        OutlinedTextField(
            readOnly = true,
            value = selectedPayment,
            onValueChange = {},
            label = { Text("Método de Pago *") },
            isError = showError && selectedPayment.isBlank(),
            supportingText = when {
                paymentMethods.isEmpty() -> {
                    {
                        Text(
                            "No hay métodos de pago. Cargalos en Gestión ▸ Pagos",
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                showError && selectedPayment.isBlank() -> {
                    { Text("El método de pago es obligatorio", color = MaterialTheme.colorScheme.error) }
                }
                else -> null
            },
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = paymentExpanded) },
            colors = fieldColors,
            modifier = Modifier
                .fillMaxWidth()
                .menuAnchor(MenuAnchorType.PrimaryNotEditable),
            shape = RoundedCornerShape(12.dp),
            singleLine = true,
        )
        ExposedDropdownMenu(
            expanded = paymentExpanded,
            onDismissRequest = { paymentExpanded = false },
        ) {
            if (paymentMethods.isEmpty()) {
                Text(
                    text = "Sin métodos de pago disponibles",
                    fontSize = 13.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                )
            }
            paymentMethods.forEach { met ->
                DropdownMenuItem(
                    text = { Text(met) },
                    onClick = {
                        selectedPayment = met
                        paymentExpanded = false
                        showError = false
                    },
                )
            }
        }
    }

    Spacer(modifier = Modifier.height(12.dp))

    // Note input
    OutlinedTextField(
        value = note,
        onValueChange = { note = it },
        label = { Text("Nota Opcional") },
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
        placeholder = { Text("Detalles del diseño, esmalte, etc.") },
        colors = fieldColors,
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        singleLine = true,
    )

    Spacer(modifier = Modifier.height(16.dp))

    // Total Breakdown Screen Panel
    Surface(
        color = AppTheme.colors.positiveContainer,
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column {
                Text(text = "Desglose Total:", fontSize = 11.sp, color = AppTheme.colors.onPositiveContainer)
                val extraText = if ((extraServiceMonto > 0) && (manualExtraVal > 0)) {
                    "${formatCurrency.format(extraServiceMonto)} + ${formatCurrency.format(manualExtraVal)}"
                } else if (extraServiceMonto > 0) {
                    formatCurrency.format(extraServiceMonto)
                } else {
                    formatCurrency.format(manualExtraVal)
                }
                
                Text(
                    text = "Servicio (${formatCurrency.format(serviceMontoVal)}) + Extra ($extraText)",
                    fontSize = 11.sp,
                    color = AppTheme.colors.onPositiveContainer,
                )
                Text(
                    text = "Método: ${selectedPayment.ifBlank { "No seleccionado" }}",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = AppTheme.colors.onPositiveContainer,
                    modifier = Modifier.padding(top = 2.dp),
                )
            }
            Text(
                text = formatCurrency.format(totalVal),
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold,
                color = AppTheme.colors.onPositiveContainer,
            )
        }
    }

    Spacer(modifier = Modifier.height(20.dp))

    Button(
        onClick = {
            if ((serviceMontoVal > 0) && selectedServices.isNotEmpty() && selectedEmployee.isNotBlank() && selectedPayment.isNotBlank()) {
                val servicesCombined = selectedServices.joinToString(" + ")
                viewModel.saveIncome(
                    servicio = if (selectedExtraService != null) "$servicesCombined + $selectedExtraService" else servicesCombined,
                    extra = extraServiceMonto + manualExtraVal,
                    empleado = selectedEmployee,
                    metodoPago = selectedPayment,
                    nota = note,
                    montoBase = serviceMontoVal,
                    timestamp = selectedDate.time,
                )
                onSave()
            } else {
                showError = true
            }
        },
        colors = ButtonDefaults.buttonColors(containerColor = AppTheme.colors.positive),
        modifier = Modifier
            .fillMaxWidth()
            .height(48.dp),
        shape = RoundedCornerShape(12.dp),
    ) {
        Icon(imageVector = Icons.Default.Save, contentDescription = "Guardar Ingreso", tint = Color.White)
        Spacer(modifier = Modifier.width(8.dp))
        Text("Guardar Ingreso", style = AppTheme.typography.buttonLabel, color = Color.White)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExpenseFormContent(
    viewModel: SaaSViewModel,
    formatCurrency: NumberFormat,
    modifier: Modifier = Modifier,
    onSave: () -> Unit,
) {
    val allEmployees by viewModel.empleados.collectAsState()
    val activeEmployees = remember(allEmployees) { allEmployees.filter { it.activa } }
    val localConfig by viewModel.config.collectAsState()

    val categories = localConfig.expenseCategories
    val paymentMethods = localConfig.paymentMethods

    // State
    var concepto by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf(if (categories.isNotEmpty()) categories[0] else "") }
    var selectedEmployee by remember { mutableStateOf("") }
    var amountInput by remember { mutableStateOf("") }
    var selectedPayment by remember { mutableStateOf("") }
    var note by remember { mutableStateOf("") }
    
    val context = androidx.compose.ui.platform.LocalContext.current
    var selectedDate by remember { mutableStateOf(Date()) }
    val sdfDateDisplay = remember { SimpleDateFormat("dd/MM/yyyy", Locale.getDefault()) }

    // Validation state
    var showError by remember { mutableStateOf(value = false) }

    // Dropdowns expanded flags
    var categoryExpanded by remember { mutableStateOf(value = false) }
    var employeeExpanded by remember { mutableStateOf(value = false) }
    var paymentExpanded by remember { mutableStateOf(value = false) }

    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedTextColor = MaterialTheme.colorScheme.onSurface,
        unfocusedTextColor = MaterialTheme.colorScheme.onSurface,
        focusedLabelColor = MaterialTheme.colorScheme.primary,
        unfocusedLabelColor = MaterialTheme.colorScheme.onSurfaceVariant,
        focusedBorderColor = MaterialTheme.colorScheme.primary,
        unfocusedBorderColor = MaterialTheme.colorScheme.outline,
    )

    Text(
        text = "Registrar un Egreso (Gasto / Pago)",
        style = AppTheme.typography.sectionTitle,
        color = MaterialTheme.colorScheme.onSurface,
        modifier = modifier.padding(bottom = 12.dp),
    )

    // Date Picker Selector
    OutlinedTextField(
        value = sdfDateDisplay.format(selectedDate),
        onValueChange = {},
        readOnly = true,
        label = { Text("Fecha del Gasto") },
        leadingIcon = { Icon(Icons.Default.CalendarToday, contentDescription = null) },
        trailingIcon = {
            IconButton(
                onClick = {
                    val calendar = Calendar.getInstance().apply { time = selectedDate }
                    android.app.DatePickerDialog(
                        context,
                        { _, year, month, dayOfMonth ->
                            calendar.apply {
                                set(Calendar.YEAR, year)
                                set(Calendar.MONTH, month)
                                set(Calendar.DAY_OF_MONTH, dayOfMonth)
                            }
                            selectedDate = calendar.time
                        },
                        calendar[Calendar.YEAR],
                        calendar[Calendar.MONTH],
                        calendar[Calendar.DAY_OF_MONTH],
                    ).show()
                },
            ) {
                Icon(Icons.Default.EditCalendar, contentDescription = "Cambiar Fecha")
            }
        },
        colors = fieldColors,
        modifier = Modifier.fillMaxWidth().clickable {
            val calendar = Calendar.getInstance().apply { time = selectedDate }
            android.app.DatePickerDialog(
                context,
                { _, year, month, dayOfMonth ->
                    calendar.apply {
                        set(Calendar.YEAR, year)
                        set(Calendar.MONTH, month)
                        set(Calendar.DAY_OF_MONTH, dayOfMonth)
                    }
                    selectedDate = calendar.time
                },
                calendar[Calendar.YEAR],
                calendar[Calendar.MONTH],
                calendar[Calendar.DAY_OF_MONTH],
            ).show()
        },
        shape = RoundedCornerShape(12.dp),
        singleLine = true,
    )

    Spacer(modifier = Modifier.height(12.dp))

    // Concept description
    OutlinedTextField(
        value = concepto,
        onValueChange = { 
            concepto = it
            if (showError && it.isNotBlank()) showError = false
        },
        label = { Text("Concepto o Descripción *") },
        isError = showError && concepto.isBlank(),
        supportingText = if (showError && concepto.isBlank()) {
            { Text("El concepto es obligatorio", color = MaterialTheme.colorScheme.error) }
        } else null,
        keyboardOptions = KeyboardOptions(
            capitalization = KeyboardCapitalization.Sentences,
            imeAction = ImeAction.Done,
        ),
        placeholder = { Text("Ej: Pago de luz local o Insumos de tintes") },
        colors = fieldColors,
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        singleLine = true,
    )

    Spacer(modifier = Modifier.height(12.dp))

    // Category Selector
    ExposedDropdownMenuBox(
        expanded = categoryExpanded,
        onExpandedChange = { categoryExpanded = !categoryExpanded },
        modifier = Modifier.fillMaxWidth(),
    ) {
        OutlinedTextField(
            readOnly = true,
            value = selectedCategory,
            onValueChange = {},
            label = { Text("Categoría de Gasto") },
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = categoryExpanded) },
            colors = fieldColors,
            modifier = Modifier
                .fillMaxWidth()
                .menuAnchor(MenuAnchorType.PrimaryNotEditable),
            shape = RoundedCornerShape(12.dp),
            singleLine = true,
        )
        ExposedDropdownMenu(
            expanded = categoryExpanded,
            onDismissRequest = { categoryExpanded = false },
        ) {
            categories.forEach { cat ->
                DropdownMenuItem(
                    text = { Text(cat) },
                    onClick = {
                        selectedCategory = cat
                        categoryExpanded = false
                    },
                )
            }
        }
    }

    Spacer(modifier = Modifier.height(12.dp))

    // Conditional Employee Selector for "Personal" Category
    if (selectedCategory == "Personal") {
        ExposedDropdownMenuBox(
            expanded = employeeExpanded,
            onExpandedChange = { employeeExpanded = !employeeExpanded },
            modifier = Modifier.fillMaxWidth(),
        ) {
            OutlinedTextField(
                readOnly = true,
                value = selectedEmployee,
                onValueChange = {},
                label = { Text("Asociar Colaboradora (Destinataria del pago) *") },
                placeholder = { Text("Seleccionar colaboradora...") },
                trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = employeeExpanded) },
                isError = showError && selectedEmployee.isBlank(),
                supportingText = if (showError && selectedEmployee.isBlank()) {
                    { Text("Debes seleccionar una colaboradora", color = MaterialTheme.colorScheme.error) }
                } else null,
                colors = fieldColors,
                modifier = Modifier
                    .fillMaxWidth()
                    .menuAnchor(MenuAnchorType.PrimaryNotEditable),
                shape = RoundedCornerShape(12.dp),
                singleLine = true,
            )
            ExposedDropdownMenu(
                expanded = employeeExpanded,
                onDismissRequest = { employeeExpanded = false },
            ) {
                if (activeEmployees.isEmpty()) {
                    DropdownMenuItem(
                        text = { Text("No hay personal activo.") },
                        onClick = { employeeExpanded = false },
                    )
                } else {
                    activeEmployees.forEach { emp ->
                        DropdownMenuItem(
                            text = { Text(emp.fullName()) },
                            onClick = {
                                selectedEmployee = emp.fullName()
                                employeeExpanded = false
                            },
                        )
                    }
                }
            }
        }
        Spacer(modifier = Modifier.height(12.dp))
    }

    // Amount input
    OutlinedTextField(
        value = amountInput,
        onValueChange = { 
            amountInput = it
            if (showError && (it.toDoubleOrNull() != null) && (it.toDouble() > 0)) showError = false
        },
        label = { Text("Monto del Egreso ($) *") },
        isError = showError && (amountInput.isBlank() || (amountInput.toDoubleOrNull() == null) || (amountInput.toDouble() <= 0)),
        supportingText = if (showError && (amountInput.isBlank() || (amountInput.toDoubleOrNull() == null) || (amountInput.toDouble() <= 0))) {
            {
                if (amountInput.isBlank()) {
                    Text("El monto es obligatorio", color = MaterialTheme.colorScheme.error)
                } else {
                    Text("Ingrese un monto válido mayor a 0", color = MaterialTheme.colorScheme.error)
                }
            }
        } else null,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Done),
        colors = fieldColors,
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        singleLine = true,
    )

    Spacer(modifier = Modifier.height(12.dp))

    // Method payment selector
    ExposedDropdownMenuBox(
        expanded = paymentExpanded,
        onExpandedChange = { paymentExpanded = !paymentExpanded },
        modifier = Modifier.fillMaxWidth(),
    ) {
        OutlinedTextField(
            readOnly = true,
            value = selectedPayment,
            onValueChange = {},
            label = { Text("Forma de Pago *") },
            isError = showError && selectedPayment.isBlank(),
            supportingText = when {
                paymentMethods.isEmpty() -> {
                    {
                        Text(
                            "No hay métodos de pago. Cargalos en Gestión ▸ Pagos",
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                showError && selectedPayment.isBlank() -> {
                    { Text("La forma de pago es obligatoria", color = MaterialTheme.colorScheme.error) }
                }
                else -> null
            },
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = paymentExpanded) },
            colors = fieldColors,
            modifier = Modifier
                .fillMaxWidth()
                .menuAnchor(MenuAnchorType.PrimaryNotEditable),
            shape = RoundedCornerShape(12.dp),
            singleLine = true,
        )
        ExposedDropdownMenu(
            expanded = paymentExpanded,
            onDismissRequest = { paymentExpanded = false },
        ) {
            if (paymentMethods.isEmpty()) {
                Text(
                    text = "Sin métodos de pago disponibles",
                    fontSize = 13.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                )
            }
            paymentMethods.forEach { met ->
                DropdownMenuItem(
                    text = { Text(met) },
                    onClick = {
                        selectedPayment = met
                        paymentExpanded = false
                        showError = false
                    },
                )
            }
        }
    }

    Spacer(modifier = Modifier.height(12.dp))

    // Note input
    OutlinedTextField(
        value = note,
        onValueChange = { note = it },
        label = { Text("Nota Opcional") },
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
        colors = fieldColors,
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        singleLine = true,
    )

    Spacer(modifier = Modifier.height(20.dp))

    val amountVal = amountInput.toDoubleOrNull() ?: 0.0

    // Total Breakdown Screen Panel for Expenses
    Surface(
        color = AppTheme.colors.negativeContainer,
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column {
                Text(
                    text = "Desglose de Gasto:",
                    fontSize = 11.sp,
                    color = AppTheme.colors.onNegativeContainer,
                )
                Text(
                    text = "Categoría: $selectedCategory",
                    fontSize = 11.sp,
                    color = AppTheme.colors.onNegativeContainer,
                )
                Text(
                    text = "Método: ${selectedPayment.ifBlank { "No seleccionado" }}",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = AppTheme.colors.onNegativeContainer,
                    modifier = Modifier.padding(top = 2.dp),
                )
            }
            Text(
                text = formatCurrency.format(amountVal),
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold,
                color = AppTheme.colors.onNegativeContainer,
            )
        }
    }

    Spacer(modifier = Modifier.height(20.dp))

    Button(
        onClick = {
            val isEmployeeValid = if (selectedCategory == "Personal") selectedEmployee.isNotBlank() else true
            if ((concepto.isNotBlank()) && (amountVal > 0) && isEmployeeValid && selectedPayment.isNotBlank()) {
                viewModel.saveExpense(
                    concepto = concepto.trim().replaceFirstChar { it.uppercase() },
                    categoria = selectedCategory,
                    empleado = selectedEmployee,
                    monto = amountVal,
                    metodoPago = selectedPayment,
                    nota = note,
                    timestamp = selectedDate.time,
                )
                onSave()
            } else {
                showError = true
            }
        },
        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
        modifier = Modifier
            .fillMaxWidth()
            .height(48.dp),
        shape = RoundedCornerShape(12.dp),
    ) {
        Icon(imageVector = Icons.Default.Save, contentDescription = "Guardar Egreso", tint = Color.White)
        Spacer(modifier = Modifier.width(8.dp))
        Text("Guardar Egreso", style = AppTheme.typography.buttonLabel, color = Color.White)
    }
}
