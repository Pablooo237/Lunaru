package com.lunaru.controlfinanciero.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.core.net.toUri
import androidx.core.graphics.toColorInt
import android.content.res.Configuration
import androidx.compose.foundation.*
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
import com.lunaru.controlfinanciero.viewmodel.SaaSViewModel
import kotlinx.coroutines.launch
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CitasScreen(
    viewModel: SaaSViewModel,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val appointments by viewModel.citas.collectAsState()
    val clients by viewModel.clientes.collectAsState()
    val employees by viewModel.empleados.collectAsState()
    val services by viewModel.servicios.collectAsState()
    val localConfig by viewModel.config.collectAsState()
    val negocio by viewModel.negocioInfo.collectAsState()

    val configuration = LocalConfiguration.current
    val isWideLandscape = (configuration.orientation == Configuration.ORIENTATION_LANDSCAPE) && (configuration.screenWidthDp >= 600)

    val cardBgColor = MaterialTheme.colorScheme.surface
    val bgColor = MaterialTheme.colorScheme.background
    val mainTextColor = MaterialTheme.colorScheme.onSurface
    val secondaryTextColor = MaterialTheme.colorScheme.onSurfaceVariant
    val borderColor = MaterialTheme.colorScheme.outlineVariant

    var selectedDateStr by rememberSaveable {
        mutableStateOf(SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(Date()))
    }
    
    val snackbarHostState = remember { SnackbarHostState() }

    // Surface confirmed write results (success + error) from the ViewModel.
    LaunchedEffect(Unit) {
        viewModel.events.collect { event ->
            val msg = when (event) {
                is com.lunaru.controlfinanciero.viewmodel.AppEvent.Success -> event.message
                is com.lunaru.controlfinanciero.viewmodel.AppEvent.Error -> event.message
            }
            snackbarHostState.showSnackbar(msg)
        }
    }

    var showAddCitaDialog by remember { mutableStateOf(value = false) }
    var editTargetCita by remember { mutableStateOf<Cita?>(null) }
    var citaToDelete by remember { mutableStateOf<Cita?>(null) }

    var viewMode by remember { mutableStateOf("LIST") } // "LIST" or "TIMELINE"

    val sortedAppointmentsForDay = remember(appointments, selectedDateStr) {
        appointments.asSequence()
            .filter { it.fecha == selectedDateStr }
            .sortedWith(
                compareBy {
                    val isPm = it.hora.contains("PM", ignoreCase = true)
                    val cleanTime = it.hora.replace("AM", "", ignoreCase = true).replace("PM", "", ignoreCase = true).trim()
                    val parts = cleanTime.split(":")
                    val h = parts.getOrNull(0)?.toIntOrNull() ?: 0
                    val m = parts.getOrNull(1)?.toIntOrNull() ?: 0
                    val absoluteHour = if (isPm) (if (h == 12) 12 else h + 12) else (if (h == 12) 0 else h)
                    (absoluteHour * 60) + m
                }
            )
            .toList()
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            Surface(color = bgColor, tonalElevation = 2.dp) {
                Column(modifier = Modifier.statusBarsPadding()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = "GESTIÓN",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = MaterialTheme.colorScheme.primary,
                                letterSpacing = 1.5.sp
                            )
                            Text(
                                text = "Agenda de Citas",
                                fontSize = 20.sp,
                                fontWeight = FontWeight.Bold,
                                color = mainTextColor
                            )
                        }

                        // View Mode Toggle
                        SingleChoiceSegmentedButtonRow {
                            SegmentedButton(
                                selected = viewMode == "LIST",
                                onClick = { viewMode = "LIST" },
                                shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2)
                            ) {
                                Icon(Icons.AutoMirrored.Filled.List, contentDescription = null, modifier = Modifier.size(18.dp))
                            }
                            SegmentedButton(
                                selected = viewMode == "TIMELINE",
                                onClick = { viewMode = "TIMELINE" },
                                shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2)
                            ) {
                                Icon(Icons.Default.CalendarViewDay, contentDescription = null, modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }
            }
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = { showAddCitaDialog = true },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                shape = CircleShape
            ) {
                Icon(Icons.Default.Add, contentDescription = "Agendar Cita")
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .background(bgColor)
        ) {
            if (viewMode == "LIST") {
                if (isWideLandscape) {
                    Row(modifier = Modifier.fillMaxSize()) {
                        // Left Pane: Calendar
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .verticalScroll(rememberScrollState()),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            MonthCalendarGrid(
                                selectedDateStr = selectedDateStr,
                                onDateSelected = { selectedDateStr = it },
                                hasAppointmentsForDate = { date -> appointments.any { it.fecha == date } },
                                modifier = Modifier.widthIn(max = 400.dp)
                            )
                        }

                        VerticalDivider(color = borderColor)

                        // Right Pane: Appointments
                        LazyColumn(
                            modifier = Modifier
                                .weight(1.2f)
                                .fillMaxHeight(),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            item {
                                Text(
                                    text = "CITAS PARA EL DÍA",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = secondaryTextColor,
                                    modifier = Modifier.padding(start = 16.dp, top = 16.dp, bottom = 8.dp),
                                    letterSpacing = 1.sp
                                )
                            }

                            if (sortedAppointmentsForDay.isEmpty()) {
                                item {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(vertical = 40.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                            Icon(
                                                imageVector = Icons.AutoMirrored.Filled.EventNote,
                                                contentDescription = null,
                                                modifier = Modifier.size(48.dp),
                                                tint = secondaryTextColor.copy(alpha = 0.4f)
                                            )
                                            Spacer(modifier = Modifier.height(8.dp))
                                            Text(
                                                text = "No hay citas para esta fecha",
                                                color = secondaryTextColor
                                            )
                                        }
                                    }
                                }
                            } else {
                                items(sortedAppointmentsForDay) { appointment ->
                                    AppointmentCard(
                                        appointment = appointment,
                                        employees = employees,
                                        cardBgColor = cardBgColor,
                                        borderColor = borderColor,
                                        mainTextColor = mainTextColor,
                                        secondaryTextColor = secondaryTextColor,
                                        localConfig = localConfig,
                                        negocio = negocio,
                                        context = context,
                                        onEdit = { editTargetCita = appointment },
                                        onDelete = { citaToDelete = appointment }
                                    )
                                }
                            }
                        }
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        item {
                            Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.TopCenter) {
                                MonthCalendarGrid(
                                    selectedDateStr = selectedDateStr,
                                    onDateSelected = { selectedDateStr = it },
                                    hasAppointmentsForDate = { date -> appointments.any { it.fecha == date } },
                                    modifier = Modifier.widthIn(max = 450.dp)
                                )
                            }
                        }

                        item {
                            Text(
                                text = "CITAS PARA EL DÍA",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = secondaryTextColor,
                                modifier = Modifier.padding(start = 16.dp, top = 16.dp, bottom = 8.dp),
                                letterSpacing = 1.sp
                            )
                        }

                        if (sortedAppointmentsForDay.isEmpty()) {
                            item {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 40.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Filled.EventNote,
                                            contentDescription = null,
                                            modifier = Modifier.size(48.dp),
                                            tint = secondaryTextColor.copy(alpha = 0.4f)
                                        )
                                        Spacer(modifier = Modifier.height(8.dp))
                                        Text(
                                            text = "No hay citas para esta fecha",
                                            color = secondaryTextColor
                                        )
                                    }
                                }
                            }
                        } else {
                            items(sortedAppointmentsForDay) { appointment ->
                                AppointmentCard(
                                    appointment = appointment,
                                    employees = employees,
                                    cardBgColor = cardBgColor,
                                    borderColor = borderColor,
                                    mainTextColor = mainTextColor,
                                    secondaryTextColor = secondaryTextColor,
                                    localConfig = localConfig,
                                    negocio = negocio,
                                    context = context,
                                    onEdit = { editTargetCita = appointment },
                                    onDelete = { citaToDelete = appointment }
                                )
                            }
                        }
                    }
                }
            } else {
                // Day Timeline View
                DayTimelineView(
                    selectedDateStr = selectedDateStr,
                    appointments = sortedAppointmentsForDay,
                    employees = employees,
                    onDateSelected = { selectedDateStr = it },
                    onEdit = { editTargetCita = it },
                    onDelete = { citaToDelete = it }
                )
            }
        }
    }

    // --- AGENDAR NUEVA CITA MODAL DIALOG ---
    if (showAddCitaDialog) {
        CitaFormDialog(
            title = "Agendar Nueva Cita",
            clients = clients,
            employees = employees,
            services = services,
            onDismiss = { showAddCitaDialog = false },
            onRegisterClient = { n, a, c, onAlreadyExists, onSuccess ->
                viewModel.saveCliente(
                    nombre = n,
                    apellido = a,
                    celular = c,
                    onAlreadyExists = {
                        onAlreadyExists()
                    },
                    onSuccess = {
                        // Success/error snackbar is emitted centrally via viewModel.events.
                        onSuccess()
                    }
                )
            },
            onSave = { cliente, manualNombre, manualCelular, servicio, empleado, fecha, hora, duracion ->
                // Success/error snackbar is emitted centrally via viewModel.events.
                viewModel.saveCita(cliente, manualNombre, manualCelular, servicio, empleado, fecha, hora, duracion)
                showAddCitaDialog = false
            }
        )
    }

    // --- EDIT CITAS MODAL DIALOG ---
    if (editTargetCita != null) {
        val target = editTargetCita!!
        CitaFormDialog(
            title = "Editar Cita",
            clients = clients,
            employees = employees,
            services = services,
            initialCita = target,
            onDismiss = { editTargetCita = null },
            onRegisterClient = { _, _, _, _, _ -> }, // Not needed for edit
            onSave = { _, _, _, servicio, empleado, fecha, hora, duracion ->
                viewModel.updateCita(target.copy(
                    servicio = servicio, 
                    empleadoId = empleado?.id ?: "", 
                    empleadoNombre = empleado?.fullName() ?: "",
                    fecha = fecha, 
                    hora = hora, 
                    duracion = duracion
                ))
                editTargetCita = null
            }
        )
    }

    if (citaToDelete != null) {
        ConfirmDeleteDialog(
            message = "¿Estás segura de que deseas eliminar la cita de ${citaToDelete?.clienteNombre}?",
            onConfirm = {
                viewModel.deleteCita(citaToDelete!!.id)
                citaToDelete = null
            },
            onDismiss = { citaToDelete = null }
        )
    }
}
