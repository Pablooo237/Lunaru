package com.lunaru.controlfinanciero.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.core.net.toUri
import androidx.core.graphics.toColorInt
import android.content.res.Configuration
import androidx.compose.foundation.*
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Message
import androidx.compose.material.icons.automirrored.filled.*
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.TabRowDefaults.tabIndicatorOffset
import androidx.compose.material3.*
import androidx.compose.material3.MenuAnchorType
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.lunaru.controlfinanciero.data.*
import com.lunaru.controlfinanciero.ui.components.ConfirmDeleteDialog
import com.lunaru.controlfinanciero.ui.components.DatePickerDialogCustom
import com.lunaru.controlfinanciero.ui.components.MonthCalendarGrid
import com.lunaru.controlfinanciero.ui.components.appTextFieldColors
import com.lunaru.controlfinanciero.ui.components.pressScale
import com.lunaru.controlfinanciero.util.Alphabetical
import com.lunaru.controlfinanciero.util.DurationFormat
import com.lunaru.controlfinanciero.viewmodel.SaaSViewModel
import kotlinx.coroutines.launch
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.*
import com.lunaru.controlfinanciero.ui.theme.AppTheme
import com.lunaru.controlfinanciero.ui.components.AppDialog

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CitaFormDialog(
    title: String,
    clients: List<Cliente>,
    employees: List<Empleado>,
    services: List<Servicio>,
    initialCita: Cita? = null,
    initialDateStr: String? = null,
    onDismiss: () -> Unit,
    onRegisterClient: (String, String, String, onAlreadyExists: () -> Unit, onSuccess: () -> Unit) -> Unit,
    onSave: (Cliente?, String, String, String, Empleado?, String, String, Int) -> Unit
) {
    // Input States
    var searchClientQuery by remember { mutableStateOf(initialCita?.clienteNombre ?: "") }
    var selectedClient by remember { mutableStateOf<Cliente?>(null) }
    var selectedClientTab by remember { mutableIntStateOf(0) } // 0: Buscar, 1: Nueva

    // Inline Client Fields
    var inlineName by remember { mutableStateOf("") }
    var inlineLastName by remember { mutableStateOf("") }
    var inlineCellular by remember { mutableStateOf("") }

    var showError by remember { mutableStateOf(value = false) }
    var duplicateError by remember { mutableStateOf(false) }
    val cancelInteraction = remember { MutableInteractionSource() }
    val submitInteraction = remember { MutableInteractionSource() }

    // Appointment Fields
    val selectedServices = remember { 
        mutableStateListOf<Servicio>().apply {
            if (initialCita != null) {
                val names = initialCita.servicio.split(", ").map { it.trim() }
                addAll(services.filter { it.nombre in names })
            }
        }
    }
    var serviceExpanded by remember { mutableStateOf(false) }

    val (initialDurationHours, initialDurationMinutes) =
        DurationFormat.split(initialCita?.duracion?.takeIf { it > 0 } ?: 60)
    var durationHours by remember { mutableStateOf(initialDurationHours.toString()) }
    var durationMinutes by remember { mutableStateOf(initialDurationMinutes.toString()) }

    val durationHoursInt = durationHours.toIntOrNull() ?: 0
    val durationMinutesInt = durationMinutes.toIntOrNull() ?: 0
    val durationInvalid = durationMinutesInt > 59 ||
        durationHoursInt * 60 + durationMinutesInt > 1440

    // Al cambiar la selección de servicios, suma las duraciones configuradas.
    // Si ningún servicio tiene duración, conserva el valor manual actual.
    fun recalculateDurationFromServices() {
        val total = selectedServices.sumOf { it.duracionMin.coerceAtLeast(0) }
        if (total > 0) {
            val (hours, minutes) = DurationFormat.split(total)
            durationHours = hours.toString()
            durationMinutes = minutes.toString()
        }
    }

    val activeEmployees = remember(employees) {
        employees.filter { it.activa }
    }
    var selectedEmployee by remember { 
        mutableStateOf(
            employees.find { it.id == initialCita?.empleadoId }
        ) 
    }
    var employeeExpanded by remember { mutableStateOf(false) }

    // Al agendar desde el calendario, la fecha del día seleccionado ya viene
    // cargada; el selector de fecha sigue disponible para cambiarla.
    var appointmentDateInput by remember {
        mutableStateOf(
            initialCita?.fecha
                ?: initialDateStr
                ?: SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(Date()),
        )
    }

    // Parse existing time once so the TimePicker opens at the appointment's real hour
    // (previously parsed too late, after rememberTimePickerState captured the default 10:00).
    val (initialHour, initialMinute) = remember(initialCita) {
        if (initialCita != null) parseTime(initialCita.hora) else (10 to 0)
    }

    // Client Autocomplete filtered list (by name or cellphone digits). Kept as a
    // bounded, non-scrollable list on purpose: the dialog is a LazyColumn, so a
    // nested vertically-scrollable list in the same direction would crash.
    val filteredClients = remember(searchClientQuery, clients) {
        val query = searchClientQuery.trim()
        if (query.isBlank()) {
            emptyList()
        } else {
            val digits = query.filter { it.isDigit() }
            clients.filter { cli ->
                cli.fullName().contains(query, ignoreCase = true) ||
                    (digits.isNotEmpty() && cli.celular.filter { it.isDigit() }.contains(digits))
            }
        }
    }

    // Sort services: Emojis/Symbols first, then alphabetical
    val sortedServices = remember(services) {
        services.sortedWith(Alphabetical.comparator { it.nombre })
    }

    val dialogBg = MaterialTheme.colorScheme.surface
    val textMain = MaterialTheme.colorScheme.onSurface
    val textSecondary = MaterialTheme.colorScheme.onSurfaceVariant
    val borderCol = MaterialTheme.colorScheme.outlineVariant

    val timePickerState = rememberTimePickerState(
        initialHour = initialHour,
        initialMinute = initialMinute,
        is24Hour = false
    )
    
    var showTimePickerDialog by remember { mutableStateOf(false) }

    if (showTimePickerDialog) {
        AppDialog(onDismissRequest = { showTimePickerDialog = false }) {
            Card(
                shape = RoundedCornerShape(24.dp),
                colors = CardDefaults.cardColors(containerColor = dialogBg),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    Text(
                        text = "Seleccionar Hora",
                        style = AppTheme.typography.sectionTitle,
                        color = textMain
                    )
                    
                    TimePicker(state = timePickerState)
                    
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End
                    ) {
                        TextButton(onClick = { showTimePickerDialog = false }) {
                            Text("Cancelar")
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Button(onClick = {
                            // The picked time lives in timePickerState; just close the dialog.
                            showTimePickerDialog = false
                        }) {
                            Text("Aceptar")
                        }
                    }
                }
            }
        }
    }

    AppDialog(onDismissRequest = onDismiss) {
        Card(
            shape = RoundedCornerShape(24.dp),
            colors = CardDefaults.cardColors(containerColor = dialogBg),
            modifier = Modifier
                .widthIn(max = 550.dp)
                .fillMaxWidth()
                .padding(vertical = 12.dp)
                .testTag("cita_form_dialog")
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f, fill = false)
                        .padding(horizontal = 20.dp)
                        .padding(top = 20.dp, bottom = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                item {
                    Text(
                        text = title,
                        style = AppTheme.typography.sectionTitle,
                        color = textMain
                    )
                }

                if (initialCita == null) {
                    // --- CLIENT SELECTOR SECTION WITH TABS ---
                    item {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            TabRow(
                                selectedTabIndex = selectedClientTab,
                                containerColor = Color.Transparent,
                                contentColor = MaterialTheme.colorScheme.primary,
                                indicator = { tabPositions ->
                                    TabRowDefaults.SecondaryIndicator(
                                        Modifier.tabIndicatorOffset(tabPositions[selectedClientTab]),
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                },
                                divider = {}
                            ) {
                                Tab(
                                    selected = selectedClientTab == 0,
                                    onClick = { 
                                        selectedClientTab = 0 
                                        duplicateError = false
                                    },
                                    text = { Text("Buscar", fontSize = 12.sp, fontWeight = FontWeight.Bold) },
                                    icon = { Icon(Icons.Default.Search, null, modifier = Modifier.size(18.dp)) }
                                )
                                Tab(
                                    selected = selectedClientTab == 1,
                                    onClick = { 
                                        selectedClientTab = 1 
                                        duplicateError = false
                                    },
                                    text = { Text("Nueva", fontSize = 12.sp, fontWeight = FontWeight.Bold) },
                                    icon = { Icon(Icons.Default.PersonAdd, null, modifier = Modifier.size(18.dp)) }
                                )
                            }

                            Spacer(modifier = Modifier.height(16.dp))

                            if (selectedClientTab == 0) {
                                // --- TAB: SEARCH CLIENT ---
                                Column(modifier = Modifier.fillMaxWidth()) {
                                    OutlinedTextField(
                                        value = searchClientQuery,
                                        onValueChange = {
                                            searchClientQuery = it
                                            if (selectedClient != null && selectedClient?.fullName() != it) {
                                                selectedClient = null
                                            }
                                        },
                                        label = { Text("Buscar clienta", maxLines = 1) },
                                        placeholder = { Text("Escribe para buscar...") },
                                        leadingIcon = { Icon(Icons.Default.Person, "Cliente", tint = MaterialTheme.colorScheme.primary) },
                                        trailingIcon = {
                                            if (searchClientQuery.isNotBlank()) {
                                                IconButton(onClick = {
                                                    searchClientQuery = ""
                                                    selectedClient = null
                                                }) {
                                                    Icon(Icons.Default.Clear, "Limpiar")
                                                }
                                            }
                                        },
                                        colors = appTextFieldColors(),
                                        keyboardOptions = KeyboardOptions(
                                            capitalization = KeyboardCapitalization.Sentences,
                                            imeAction = ImeAction.Search
                                        ),
                                        singleLine = true,
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier.fillMaxWidth()
                                    )

                                    // Autocomplete results
                                    if (filteredClients.isNotEmpty() && selectedClient == null) {
                                        Spacer(modifier = Modifier.height(4.dp))
                                        val shownClients = filteredClients.take(6)
                                        Card(
                                            shape = RoundedCornerShape(12.dp),
                                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                            elevation = CardDefaults.cardElevation(2.dp),
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Column {
                                                shownClients.forEachIndexed { index, cli ->
                                                    ListItem(
                                                        headlineContent = { Text(cli.fullName(), fontWeight = FontWeight.Bold) },
                                                        supportingContent = { Text(cli.celular, fontSize = 12.sp) },
                                                        leadingContent = { Icon(Icons.Default.History, null, modifier = Modifier.size(16.dp)) },
                                                        modifier = Modifier.clickable {
                                                            selectedClient = cli
                                                            searchClientQuery = cli.fullName()
                                                        }
                                                    )
                                                    if (index < shownClients.lastIndex) {
                                                        HorizontalDivider(modifier = Modifier.padding(horizontal = 12.dp))
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            } else {
                                // --- TAB: REGISTER NEW CLIENT ---
                                Column(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    OutlinedTextField(
                                        value = inlineName,
                                        onValueChange = { inlineName = it },
                                        label = { Text("Nombre *") },
                                        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words, imeAction = ImeAction.Next),
                                        singleLine = true,
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier.fillMaxWidth(),
                                        colors = appTextFieldColors(),
                                    )
                                    OutlinedTextField(
                                        value = inlineLastName,
                                        onValueChange = { inlineLastName = it },
                                        label = { Text("Apellido *") },
                                        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words, imeAction = ImeAction.Next),
                                        singleLine = true,
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier.fillMaxWidth(),
                                        colors = appTextFieldColors(),
                                    )
                                    OutlinedTextField(
                                        value = inlineCellular,
                                        onValueChange = { inlineCellular = it },
                                        label = { Text("Celular *") },
                                        placeholder = { Text("Ej: 0991234567") },
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone, imeAction = ImeAction.Done),
                                        singleLine = true,
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier.fillMaxWidth(),
                                        colors = appTextFieldColors(),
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
                                    
                                    Button(
                                        onClick = {
                                            if (inlineName.isNotBlank() && inlineLastName.isNotBlank()) {
                                                duplicateError = false
                                                onRegisterClient(
                                                    inlineName, 
                                                    inlineLastName, 
                                                    inlineCellular,
                                                    { 
                                                        duplicateError = true
                                                    },
                                                    { 
                                                        // onSuccess: Clear registration fields and switch tab
                                                        duplicateError = false
                                                        inlineName = ""
                                                        inlineLastName = ""
                                                        inlineCellular = ""
                                                        searchClientQuery = ""
                                                        selectedClient = null
                                                        selectedClientTab = 0
                                                    }
                                                )
                                            }
                                        },
                                        modifier = Modifier.fillMaxWidth(),
                                        shape = RoundedCornerShape(12.dp),
                                        enabled = inlineName.isNotBlank() && inlineLastName.isNotBlank()
                                    ) {
                                        Icon(Icons.Default.Save, null)
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text("Guardar Clienta")
                                    }
                                }
                            }
                        }
                    }
                }

                if (initialCita != null || selectedClientTab == 0) {
                    // --- SERVICE SELECTION (MULTI-SELECT DROPDOWN) ---
                    item {
                        val formatCurrency = remember<NumberFormat> {
                            NumberFormat.getCurrencyInstance(Locale.US).apply {
                                minimumFractionDigits = 2
                                maximumFractionDigits = 2
                            }
                        }
                        
                        ExposedDropdownMenuBox(
                            expanded = serviceExpanded,
                            onExpandedChange = { serviceExpanded = !serviceExpanded },
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            OutlinedTextField(
                                readOnly = true,
                                value = selectedServices.joinToString(", ") { it.nombre }.ifBlank { "Seleccionar Servicio(s)" },
                                onValueChange = {},
                                label = { Text("Servicio(s) *") },
                                isError = showError && selectedServices.isEmpty(),
                                trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = serviceExpanded) },
                                colors = appTextFieldColors(),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .menuAnchor(MenuAnchorType.PrimaryNotEditable),
                                shape = RoundedCornerShape(12.dp),
                                singleLine = true,
                            )
                            ExposedDropdownMenu(
                                expanded = serviceExpanded,
                                onDismissRequest = { serviceExpanded = false }
                            ) {
                                if (services.isEmpty()) {
                                    DropdownMenuItem(
                                        text = { Text("No hay servicios configurados") },
                                        onClick = { serviceExpanded = false }
                                    )
                                } else {
                                    sortedServices.forEach { serv ->
                                        val isSelected = selectedServices.any { it.id == serv.id }
                                        DropdownMenuItem(
                                            text = {
                                                Row(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                ) {
                                                    Checkbox(
                                                        checked = isSelected,
                                                        onCheckedChange = null, // Handled by DropdownMenuItem onClick
                                                    )
                                                    Spacer(modifier = Modifier.width(8.dp))
                                                    Text(
                                                        text = "${serv.nombre} (${formatCurrency.format(serv.precio)})",
                                                        modifier = Modifier.weight(1f),
                                                        maxLines = 2,
                                                        overflow = TextOverflow.Ellipsis,
                                                    )
                                                }
                                            },
                                            onClick = {
                                                if (isSelected) {
                                                    selectedServices.removeAll { it.id == serv.id }
                                                } else {
                                                    selectedServices.add(serv)
                                                }
                                                recalculateDurationFromServices()
                                                if (showError && selectedServices.isNotEmpty()) showError = false
                                            }
                                        )
                                    }
                                }
                            }
                        }
                        val selectedWithoutDuration = selectedServices.filter { it.duracionMin <= 0 }
                        if (selectedWithoutDuration.isNotEmpty()) {
                            Text(
                                text = "Sin duración configurada: ${selectedWithoutDuration.joinToString(", ") { it.nombre }}",
                                fontSize = 11.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(top = 6.dp),
                            )
                        }
                    }

                    // --- DURATION FIELD (HORAS Y MINUTOS) ---
                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            OutlinedTextField(
                                value = durationHours,
                                onValueChange = { value ->
                                    durationHours = value.filter { it.isDigit() }.take(2)
                                },
                                label = { Text("Horas") },
                                placeholder = { Text("1") },
                                suffix = { Text("h") },
                                keyboardOptions = KeyboardOptions(
                                    keyboardType = KeyboardType.Number,
                                    imeAction = ImeAction.Next,
                                ),
                                colors = appTextFieldColors(),
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(12.dp),
                                singleLine = true,
                            )
                            OutlinedTextField(
                                value = durationMinutes,
                                onValueChange = { value ->
                                    durationMinutes = value.filter { it.isDigit() }.take(2)
                                },
                                label = { Text("Minutos") },
                                placeholder = { Text("00") },
                                suffix = { Text("min") },
                                isError = durationInvalid,
                                keyboardOptions = KeyboardOptions(
                                    keyboardType = KeyboardType.Number,
                                    imeAction = ImeAction.Done,
                                ),
                                colors = appTextFieldColors(),
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(12.dp),
                                singleLine = true,
                            )
                        }
                        if (durationInvalid) {
                            Text(
                                text = "La duración máxima es 24 horas (máximo 59 minutos).",
                                color = MaterialTheme.colorScheme.error,
                                fontSize = 11.sp,
                                modifier = Modifier.padding(top = 4.dp),
                            )
                        }
                    }

                    // --- EMPLOYEE SELECTION ---
                    item {
                        ExposedDropdownMenuBox(
                            expanded = employeeExpanded,
                            onExpandedChange = { employeeExpanded = !employeeExpanded }
                        ) {
                            OutlinedTextField(
                                readOnly = true,
                                value = selectedEmployee?.fullName() ?: "Seleccionar Personal",
                                onValueChange = {},
                                label = { Text("Asignar Personal") },
                                leadingIcon = {
                                    if (selectedEmployee != null) {
                                        val color = try { Color(selectedEmployee!!.color.toColorInt()) } catch (e: Exception) { Color.Gray }
                                        Box(modifier = Modifier.size(16.dp).clip(CircleShape).background(color))
                                    }
                                },
                                trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = employeeExpanded) },
                                colors = appTextFieldColors(),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .menuAnchor(MenuAnchorType.PrimaryNotEditable),
                                shape = RoundedCornerShape(12.dp)
                            )
                            ExposedDropdownMenu(
                                expanded = employeeExpanded,
                                onDismissRequest = { employeeExpanded = false }
                            ) {
                                // Option to leave unassigned
                                DropdownMenuItem(
                                    text = { Text("Sin asignar", color = MaterialTheme.colorScheme.onSurfaceVariant) },
                                    onClick = {
                                        selectedEmployee = null
                                        employeeExpanded = false
                                    }
                                )
                                HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))

                                if (activeEmployees.isEmpty()) {
                                    DropdownMenuItem(
                                        text = { Text("No hay personal activo") },
                                        onClick = { employeeExpanded = false }
                                    )
                                } else {
                                    activeEmployees.forEach { emp ->
                                        val color = try { Color(emp.color.toColorInt()) } catch (e: Exception) { Color.Gray }
                                        DropdownMenuItem(
                                            text = {
                                                Row(verticalAlignment = Alignment.CenterVertically) {
                                                    Box(modifier = Modifier.size(12.dp).clip(CircleShape).background(color))
                                                    Spacer(modifier = Modifier.width(8.dp))
                                                    Text(emp.fullName())
                                                }
                                            },
                                            onClick = {
                                                selectedEmployee = emp
                                                employeeExpanded = false
                                            }
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // --- DATE FIELD ---
                    item {
                        var showDatePickerDialog by remember { mutableStateOf(false) }

                        if (showDatePickerDialog) {
                            DatePickerDialogCustom(
                                initialDateStr = appointmentDateInput,
                                onDateSelected = {
                                    appointmentDateInput = it
                                    showDatePickerDialog = false
                                }
                            ) { showDatePickerDialog = false }
                        }

                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { showDatePickerDialog = true }
                        ) {
                            OutlinedTextField(
                                value = isoDateToDisplay(appointmentDateInput),
                                onValueChange = {},
                                readOnly = true,
                                label = { Text("Fecha de la Cita") },
                                leadingIcon = { Icon(Icons.Default.DateRange, "Calendario") },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth(),
                                enabled = false,
                                colors = OutlinedTextFieldDefaults.colors(
                                    disabledTextColor = textMain,
                                    disabledBorderColor = borderCol,
                                    disabledLeadingIconColor = textSecondary,
                                    disabledLabelColor = textSecondary
                                )
                            )
                        }
                    }

                    // --- TIME PICKER BUTTON ---
                    item {
                        val hour = timePickerState.hour
                        val minute = timePickerState.minute
                        val isPm = hour >= 12
                        val displayHour = if (hour == 0 || hour == 12) 12 else hour % 12
                        val period = if (isPm) "PM" else "AM"
                        val timeString = String.format(Locale.getDefault(), "%02d:%02d %s", displayHour, minute, period)
                        
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { showTimePickerDialog = true }
                        ) {
                            OutlinedTextField(
                                value = timeString,
                                onValueChange = {},
                                readOnly = true,
                                label = { Text("Hora de la Cita") },
                                leadingIcon = { Icon(Icons.Default.AccessTime, "Reloj") },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth(),
                                enabled = false,
                                colors = OutlinedTextFieldDefaults.colors(
                                    disabledTextColor = textMain,
                                    disabledBorderColor = borderCol,
                                    disabledLeadingIconColor = textSecondary,
                                    disabledLabelColor = textSecondary
                                )
                            )
                        }
                    }

                }
            }
            if (initialCita != null || selectedClientTab == 0) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    OutlinedButton(
                        onClick = onDismiss,
                        shape = RoundedCornerShape(12.dp),
                        interactionSource = cancelInteraction,
                        modifier = Modifier
                            .pressScale(cancelInteraction)
                            .weight(1f)
                            .height(48.dp)
                    ) {
                        Text("Cancelar", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }

                    Spacer(modifier = Modifier.width(12.dp))

                    val hour = timePickerState.hour
                    val minute = timePickerState.minute
                    val isPm = hour >= 12
                    val displayHour = if (hour == 0 || hour == 12) 12 else hour % 12
                    val period = if (isPm) "PM" else "AM"
                    val finalFormattedTime = String.format(Locale.getDefault(), "%02d:%02d %s", displayHour, minute, period)

                    Button(
                        onClick = {
                            val requiredFieldsComplete = searchClientQuery.isNotBlank() &&
                                appointmentDateInput.isNotBlank() &&
                                selectedServices.isNotEmpty()
                            if (requiredFieldsComplete && !durationInvalid) {
                                val finalServiceStr = selectedServices.joinToString(", ") { it.nombre }
                                val durInt = DurationFormat.combine(durationHoursInt, durationMinutesInt)
                                    .takeIf { it > 0 } ?: 60
                                onSave(selectedClient, searchClientQuery, selectedClient?.celular ?: inlineCellular, finalServiceStr, selectedEmployee, appointmentDateInput, finalFormattedTime, durInt)

                                // Clear fields after saving to avoid confusion
                                inlineName = ""
                                inlineLastName = ""
                                inlineCellular = ""
                                searchClientQuery = ""
                                selectedClient = null
                                onDismiss()
                            } else if (!requiredFieldsComplete) {
                                showError = true
                            }
                        },
                        shape = RoundedCornerShape(12.dp),
                        interactionSource = submitInteraction,
                        modifier = Modifier
                            .pressScale(submitInteraction)
                            .weight(1.3f)
                            .height(48.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary)
                    ) {
                        Icon(imageVector = Icons.Default.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(if (initialCita == null) "Agendar" else "Guardar", maxLines = 1)
                    }
                }
            }
            }
        }
    }
}


/** La fecha se guarda como yyyy-MM-dd y se muestra como dd-MM-yyyy. */
private fun isoDateToDisplay(iso: String): String {
    if (iso.isBlank()) return iso
    return runCatching {
        val input = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault())
        val output = SimpleDateFormat("dd-MM-yyyy", Locale.getDefault())
        input.parse(iso)?.let(output::format) ?: iso
    }.getOrDefault(iso)
}
