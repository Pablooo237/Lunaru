package com.example.ui.screens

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
import com.example.data.*
import com.example.viewmodel.SaaSViewModel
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

    var selectedDateStr by remember { 
        mutableStateOf(SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(Date())) 
    }
    
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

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
                        scope.launch { snackbarHostState.showSnackbar("Clienta registrada con éxito") }
                        onSuccess()
                    }
                )
            },
            onSave = { cliente, manualNombre, manualCelular, servicio, empleado, fecha, hora, duracion ->
                viewModel.saveCita(cliente, manualNombre, manualCelular, servicio, empleado, fecha, hora, duracion)
                showAddCitaDialog = false
                scope.launch { snackbarHostState.showSnackbar("Cita agendada con éxito") }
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
                scope.launch { snackbarHostState.showSnackbar("Cita actualizada con éxito") }
            }
        )
    }

    if (citaToDelete != null) {
        AlertDialog(
            onDismissRequest = { citaToDelete = null },
            title = { Text("Confirmar Eliminación") },
            text = { Text("¿Estás segura de que deseas eliminar la cita de ${citaToDelete?.clienteNombre}?") },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.deleteCita(citaToDelete!!.id)
                        citaToDelete = null
                        scope.launch { snackbarHostState.showSnackbar("Cita eliminada") }
                    },
                    colors = ButtonDefaults.textButtonColors(contentColor = Color(0xFFEF4444))
                ) {
                    Text("Eliminar")
                }
            },
            dismissButton = {
                TextButton(onClick = { citaToDelete = null }) {
                    Text("Cancelar")
                }
            }
        )
    }
}

@Composable
fun AppointmentCard(
    appointment: Cita,
    employees: List<Empleado>,
    cardBgColor: Color,
    borderColor: Color,
    mainTextColor: Color,
    secondaryTextColor: Color,
    localConfig: SaaSConfig,
    negocio: Negocio?,
    context: android.content.Context,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    Box(modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)) {
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .testTag("appointment_card"),
            colors = CardDefaults.cardColors(containerColor = cardBgColor),
            border = BorderStroke(1.dp, borderColor),
            shape = RoundedCornerShape(24.dp)
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.AccessTime,
                            contentDescription = "Hora",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "${appointment.hora} (${appointment.duracion} min)",
                            fontWeight = FontWeight.Bold,
                            fontSize = 16.sp,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }

                    // Action bar icons (Delete, Edit)
                    Row {
                        IconButton(onClick = onEdit) {
                            Icon(
                                imageVector = Icons.Default.Edit,
                                contentDescription = "Editar Cita",
                                tint = secondaryTextColor,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        IconButton(onClick = onDelete) {
                            Icon(
                                imageVector = Icons.Default.Delete,
                                contentDescription = "Eliminar Cita",
                                tint = Color(0xFFEF4444),
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }

                Text(
                    text = appointment.clienteNombre,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    color = mainTextColor,
                    modifier = Modifier.padding(top = 4.dp)
                )

                Text(
                    text = "Servicio: ${appointment.servicio}",
                    fontSize = 13.sp,
                    color = secondaryTextColor,
                    modifier = Modifier.padding(top = 2.dp)
                )

                if (appointment.clienteCelular.isNotBlank()) {
                    Text(
                        text = "Celular: ${appointment.clienteCelular}",
                        fontSize = 13.sp,
                        color = secondaryTextColor,
                        modifier = Modifier.padding(top = 2.dp)
                    )
                }

                if (appointment.empleadoNombre.isNotBlank()) {
                    val empColor = getEmployeeColor(appointment.empleadoId, employees)
                    Surface(
                        color = empColor.copy(alpha = 0.1f),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.padding(top = 8.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(8.dp)
                                    .clip(CircleShape)
                                    .background(empColor)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Atendido por: ${appointment.empleadoNombre}",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = empColor
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                // RECORDATORIO WHATSAPP BUTTON WITH INJECTED VARIABLES
                Button(
                    onClick = {
                        val template = localConfig.whatsappTemplate
                        val localName = negocio?.nombreLocal ?: "Salón de Estética"

                        val formattedDate = try {
                            val parsed = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).parse(appointment.fecha)
                            SimpleDateFormat("dd/MM/yyyy", Locale.getDefault()).format(parsed!!)
                        } catch (_: Exception) {
                            appointment.fecha
                        }

                        val formattedMsg = template
                            .replace("{nombre_del_local}", localName)
                            .replace("{fecha_cita}", formattedDate)
                            .replace("{hora_cita}", appointment.hora)

                        val encodedText = Uri.encode(formattedMsg)
                        val celularLimpio = appointment.clienteCelular.replace(" ", "").replace("-", "")

                        val intent = Intent(Intent.ACTION_VIEW).apply {
                            data = "https://wa.me/$celularLimpio?text=$encodedText".toUri()
                        }
                        context.startActivity(intent)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF22C55E)),
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.Message,
                        contentDescription = "WhatsApp"
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Enviar Recordatorio WhatsApp", fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

data class AppointmentLayout(val cita: Cita, val column: Int, val totalColumns: Int)

fun computeLayout(appointments: List<Cita>): List<AppointmentLayout> {
    if (appointments.isEmpty()) return emptyList()

    val parsed = appointments.asSequence().map { cita ->
        val (h, m) = parseTime(cita.hora)
        val start = (h * 60) + m
        Triple(cita, start, start + cita.duracion)
    }.sortedBy { it.second }.toList()

    val layouts = mutableListOf<AppointmentLayout>()
    var currentCluster = mutableListOf<Triple<Cita, Int, Int>>()
    var clusterEnd = -1

    fun processCluster(cluster: List<Triple<Cita, Int, Int>>) {
        if (cluster.isEmpty()) return
        val columns = mutableListOf<Int>()
        val clusterLayouts = mutableListOf<Pair<Cita, Int>>()
        
        for (item in cluster) {
            var colIndex = -1
            for (i in columns.indices) {
                if (item.second >= columns[i]) {
                    colIndex = i
                    columns[i] = item.third
                    break
                }
            }
            if (colIndex == -1) {
                colIndex = columns.size
                columns.add(item.third)
            }
            clusterLayouts.add(item.first to colIndex)
        }
        
        val totalCols = columns.size
        clusterLayouts.forEach { (cita, col) ->
            layouts.add(AppointmentLayout(cita, col, totalCols))
        }
    }

    for (item in parsed) {
        if (item.second >= clusterEnd) {
            processCluster(currentCluster)
            currentCluster = mutableListOf(item)
            clusterEnd = item.third
        } else {
            currentCluster.add(item)
            clusterEnd = maxOf(clusterEnd, item.third)
        }
    }
    processCluster(currentCluster)

    return layouts
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun DayTimelineView(
    selectedDateStr: String,
    appointments: List<Cita>,
    employees: List<Empleado>,
    onDateSelected: (String) -> Unit,
    onEdit: (Cita) -> Unit,
    onDelete: (Cita) -> Unit
) {
    val sdfDate = remember { SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()) }
    val hours = (7..22).toList() // From 7 AM to 10 PM
    
    val scrollState = rememberScrollState()
    val lazyRowState = rememberLazyListState()
    val layouts = remember(appointments) { computeLayout(appointments) }
    
    val mainTextColor = MaterialTheme.colorScheme.onSurface
    val secondaryTextColor = MaterialTheme.colorScheme.onSurfaceVariant

    // Auto-scroll to selected date in mini calendar
    LaunchedEffect(selectedDateStr) {
        val today = Calendar.getInstance()
        var selectedIndex = -1
        for (index in 0 until 30) {
            val day = (today.clone() as Calendar).apply { add(Calendar.DAY_OF_YEAR, index - 7) }
            if (sdfDate.format(day.time) == selectedDateStr) {
                selectedIndex = index
                break
            }
        }
        if (selectedIndex != -1) {
            lazyRowState.animateScrollToItem(selectedIndex, -100) // Offset to center it a bit
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        // Horizontal date selector (Mini Calendar)
        LazyRow(
            state = lazyRowState,
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 8.dp),
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            val today = Calendar.getInstance()
            items(30) { index ->
                val day = (today.clone() as Calendar).apply { add(Calendar.DAY_OF_YEAR, index - 7) }
                val dateStr = sdfDate.format(day.time)
                val isSelected = dateStr == selectedDateStr
                
                Column(
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .background(if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant)
                        .clickable { onDateSelected(dateStr) }
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = SimpleDateFormat("EEE", Locale("es", "ES")).format(day.time).uppercase(),
                        fontSize = 10.sp,
                        color = if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = day[Calendar.DAY_OF_MONTH].toString(),
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }

        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

        // Timeline
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .padding(bottom = 80.dp)
                .verticalScroll(scrollState)
        ) {
            val totalAvailableWidth = this.maxWidth - 70.dp - 24.dp
            val rowHeight = 40.dp // 15 min = 40dp (so 1 hour = 160dp)

            Column {
                hours.forEach { hour ->
                    for (minute in listOf(0, 15, 30, 45)) {
                        val displayHour = if (hour > 12) hour - 12 else if (hour == 0) 12 else hour
                        val amPm = if (hour >= 12) "PM" else "AM"
                        
                        Row(
                            modifier = Modifier
                                .height(rowHeight)
                                .fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = String.format(Locale.getDefault(), "%02d:%02d %s", displayHour, minute, amPm),
                                fontSize = 10.sp,
                                color = if (minute == 0) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                                modifier = Modifier
                                    .width(70.dp)
                                    .padding(start = 8.dp)
                            )
                            Box(
                                modifier = Modifier
                                    .fillMaxHeight()
                                    .weight(1f)
                                    .padding(end = 16.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                HorizontalDivider(
                                    color = if (minute == 0) MaterialTheme.colorScheme.outlineVariant else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.3f)
                                )
                            }
                        }
                    }
                }
            }

            // Appointments overlay
            layouts.forEach { layout ->
                val cita = layout.cita
                val (startHour, startMin) = parseTime(cita.hora)
                if (startHour in (7..22)) {
                    val pixelPerMinute = rowHeight.value / 15f
                    val topOffset = ((startHour - 7) * 60 + startMin) * pixelPerMinute + (rowHeight.value / 2)
                    val height = cita.duracion * pixelPerMinute

                    val cardWidth = totalAvailableWidth / layout.totalColumns
                    val xOffset = 70.dp + (cardWidth * layout.column)
                    
                    val empColor = remember(cita.empleadoId, employees) { getEmployeeColor(cita.empleadoId, employees) }

                    Card(
                        modifier = Modifier
                            .padding(end = 2.dp)
                            .offset(x = xOffset, y = topOffset.dp)
                            .height(height.dp)
                            .width(cardWidth)
                            .combinedClickable(
                                onClick = { onEdit(cita) },
                                onLongClick = { onDelete(cita) }
                            ),
                        colors = CardDefaults.cardColors(
                            containerColor = empColor.copy(alpha = 0.2f)
                        ),
                        shape = RoundedCornerShape(8.dp),
                        border = BorderStroke(1.dp, empColor)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(horizontal = 8.dp, vertical = 6.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp, Alignment.Top)
                        ) {
                            Text(
                                text = cita.clienteNombre,
                                fontSize = if (cita.duracion >= 60) 16.sp else 13.sp,
                                fontWeight = FontWeight.Bold,
                                color = mainTextColor,
                                lineHeight = if (cita.duracion >= 60) 20.sp else 16.sp,
                                maxLines = if (cita.duracion >= 120) 4 else if (cita.duracion >= 60) 2 else 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = cita.servicio,
                                fontSize = if (cita.duracion >= 60) 14.sp else 11.sp,
                                color = secondaryTextColor,
                                lineHeight = if (cita.duracion >= 60) 18.sp else 14.sp,
                                maxLines = if (cita.duracion >= 120) 3 else if (cita.duracion >= 60) 2 else 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (cita.empleadoNombre.isNotBlank() && cita.duracion >= 30) {
                                Text(
                                    text = cita.empleadoNombre.uppercase(),
                                    fontSize = if (cita.duracion >= 60) 11.sp else 9.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = empColor,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun getEmployeeColor(employeeId: String, employees: List<Empleado>): Color {
    if (employeeId.isEmpty()) return Color(0xFF94A3B8) // Gray if none
    val emp = employees.find { it.id == employeeId }
    if (emp != null) {
        return try {
            Color(emp.color.toColorInt())
        } catch (e: Exception) {
            Color(0xFF2563EB)
        }
    }
    // Fallback hashing if not found
    val fallbackColors = listOf(
        Color(0xFF2563EB), Color(0xFF16A34A), Color(0xFF0D9488),
        Color(0xFF0891B2), Color(0xFF0284C7), Color(0xFF059669),
        Color(0xFF4F46E5), Color(0xFF7C3AED), Color(0xFF9333EA)
    )
    val index = kotlin.math.abs(employeeId.hashCode()) % fallbackColors.size
    return fallbackColors[index]
}

private fun parseTime(timeStr: String): Pair<Int, Int> {
    return try {
        val isPm = timeStr.contains("PM", ignoreCase = true)
        val cleanTime = timeStr.replace("AM", "").replace("PM", "").trim()
        val parts = cleanTime.split(":")
        var h = parts[0].toInt()
        val m = parts[1].toInt()
        if (isPm && h < 12) h += 12
        if (!isPm && h == 12) h = 0
        h to m
    } catch (e: Exception) {
        10 to 0
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CitaFormDialog(
    title: String,
    clients: List<Cliente>,
    employees: List<Empleado>,
    services: List<Servicio>,
    initialCita: Cita? = null,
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
    var inlineCellular by remember { mutableStateOf("+593") }

    var showError by remember { mutableStateOf(value = false) }
    var duplicateError by remember { mutableStateOf(false) }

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

    var duration by remember { mutableStateOf(initialCita?.duracion?.toString() ?: "60") }
    
    var selectedEmployee by remember { 
        mutableStateOf(
            employees.find { it.id == initialCita?.empleadoId }
        ) 
    }
    var employeeExpanded by remember { mutableStateOf(false) }
    var durationExpanded by remember { mutableStateOf(false) }

    var appointmentDateInput by remember { mutableStateOf(initialCita?.fecha ?: SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(Date())) }

    // Circular clock 12H hour picker simulation
    var initialHour by remember { mutableIntStateOf(10) }
    var initialMinute by remember { mutableIntStateOf(0) }

    // Parse existing time if in editing mode
    LaunchedEffect(initialCita) {
        if (initialCita != null) {
            try {
                val (h, m) = parseTime(initialCita.hora)
                initialHour = h
                initialMinute = m
            } catch (e: Exception) {
                // fallbacks
            }
        }
    }

    // Client Autocomplete filtered list
    val filteredClients = remember(searchClientQuery, clients) {
        if (searchClientQuery.isBlank()) {
            emptyList()
        } else {
            clients.filter { it.fullName().contains(searchClientQuery, ignoreCase = true) }
        }
    }

    // Sort services: Emojis/Symbols first, then alphabetical
    val sortedServices = remember(services) {
        services.sortedWith(compareBy<Servicio> {
            val firstChar = it.nombre.trim().firstOrNull()
            if (firstChar != null && !firstChar.isLetterOrDigit()) 0 else 1
        }.thenBy { it.nombre.trim().lowercase() })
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
        Dialog(onDismissRequest = { showTimePickerDialog = false }) {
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
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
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
                            initialHour = timePickerState.hour
                            initialMinute = timePickerState.minute
                            showTimePickerDialog = false
                        }) {
                            Text("Aceptar")
                        }
                    }
                }
            }
        }
    }

    Dialog(onDismissRequest = onDismiss) {
        Card(
            shape = RoundedCornerShape(24.dp),
            colors = CardDefaults.cardColors(containerColor = dialogBg),
            modifier = Modifier
                .widthIn(max = 550.dp)
                .fillMaxWidth()
                .padding(vertical = 12.dp)
                .testTag("cita_form_dialog")
        ) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                item {
                    Text(
                        text = title,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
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
                                        label = { Text("Nombre del Cliente/a") },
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
                                        colors = OutlinedTextFieldDefaults.colors(
                                            focusedTextColor = MaterialTheme.colorScheme.onSurface,
                                            unfocusedTextColor = MaterialTheme.colorScheme.onSurface,
                                            focusedBorderColor = MaterialTheme.colorScheme.primary,
                                            unfocusedBorderColor = MaterialTheme.colorScheme.outline
                                        ),
                                        keyboardOptions = KeyboardOptions(
                                            capitalization = KeyboardCapitalization.Sentences,
                                            imeAction = ImeAction.Done
                                        ),
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier.fillMaxWidth()
                                    )

                                    // Autocomplete results
                                    if (filteredClients.isNotEmpty() && selectedClient == null) {
                                        Spacer(modifier = Modifier.height(4.dp))
                                        Card(
                                            shape = RoundedCornerShape(12.dp),
                                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                            elevation = CardDefaults.cardElevation(2.dp),
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Column {
                                                filteredClients.take(3).forEach { cli ->
                                                    ListItem(
                                                        headlineContent = { Text(cli.fullName(), fontWeight = FontWeight.Bold) },
                                                        supportingContent = { Text(cli.celular, fontSize = 12.sp) },
                                                        leadingContent = { Icon(Icons.Default.History, null, modifier = Modifier.size(16.dp)) },
                                                        modifier = Modifier.clickable {
                                                            selectedClient = cli
                                                            searchClientQuery = cli.fullName()
                                                        }
                                                    )
                                                    if (cli != filteredClients.take(3).last()) {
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
                                    verticalArrangement = Arrangement.spacedBy(14.dp)
                                ) {
                                    OutlinedTextField(
                                        value = inlineName,
                                        onValueChange = { inlineName = it },
                                        label = { Text("Nombre *") },
                                        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words, imeAction = ImeAction.Next),
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier.fillMaxWidth(),
                                        colors = OutlinedTextFieldDefaults.colors(
                                            focusedBorderColor = MaterialTheme.colorScheme.primary,
                                            unfocusedBorderColor = MaterialTheme.colorScheme.outline
                                        )
                                    )
                                    OutlinedTextField(
                                        value = inlineLastName,
                                        onValueChange = { inlineLastName = it },
                                        label = { Text("Apellido *") },
                                        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words, imeAction = ImeAction.Next),
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier.fillMaxWidth(),
                                        colors = OutlinedTextFieldDefaults.colors(
                                            focusedBorderColor = MaterialTheme.colorScheme.primary,
                                            unfocusedBorderColor = MaterialTheme.colorScheme.outline
                                        )
                                    )
                                    OutlinedTextField(
                                        value = inlineCellular,
                                        onValueChange = { inlineCellular = it },
                                        label = { Text("Celular *") },
                                        placeholder = { Text("Ej: 0991234567") },
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone, imeAction = ImeAction.Done),
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier.fillMaxWidth(),
                                        colors = OutlinedTextFieldDefaults.colors(
                                            focusedBorderColor = MaterialTheme.colorScheme.primary,
                                            unfocusedBorderColor = MaterialTheme.colorScheme.outline
                                        )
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
                                                        inlineCellular = "+593"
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
                            onExpandedChange = { serviceExpanded = !serviceExpanded }
                        ) {
                            OutlinedTextField(
                                readOnly = true,
                                value = selectedServices.joinToString(", ") { it.nombre }.ifBlank { "Seleccionar Servicio(s)" },
                                onValueChange = {},
                                label = { Text("Servicio(s) *") },
                                isError = showError && selectedServices.isEmpty(),
                                trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = serviceExpanded) },
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedTextColor = MaterialTheme.colorScheme.onSurface,
                                    unfocusedTextColor = MaterialTheme.colorScheme.onSurface,
                                    focusedBorderColor = MaterialTheme.colorScheme.primary,
                                    unfocusedBorderColor = MaterialTheme.colorScheme.outline
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .menuAnchor(MenuAnchorType.PrimaryNotEditable),
                                shape = RoundedCornerShape(12.dp)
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
                                                    horizontalArrangement = Arrangement.SpaceBetween,
                                                    verticalAlignment = Alignment.CenterVertically
                                                ) {
                                                    Text("${serv.nombre} (${formatCurrency.format(serv.precio)})")
                                                    Checkbox(
                                                        checked = isSelected,
                                                        onCheckedChange = null // Handled by DropdownMenuItem onClick
                                                    )
                                                }
                                            },
                                            onClick = {
                                                if (isSelected) {
                                                    selectedServices.removeAll { it.id == serv.id }
                                                } else {
                                                    selectedServices.add(serv)
                                                }
                                                if (showError && selectedServices.isNotEmpty()) showError = false
                                            }
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // --- DURATION FIELD (DROPDOWN) ---
                    item {
                        val durationOptions = listOf(
                            "30 min" to "30",
                            "1 hora" to "60",
                            "1 hora 30 min" to "90",
                            "2 horas" to "120",
                            "2 horas 30 min" to "150",
                            "3 horas" to "180",
                            "3 horas 30 min" to "210",
                            "4 horas" to "240"
                        )
                        val selectedDurationLabel = durationOptions.find { it.second == duration }?.first ?: "$duration min"

                        ExposedDropdownMenuBox(
                            expanded = durationExpanded,
                            onExpandedChange = { durationExpanded = !durationExpanded }
                        ) {
                            OutlinedTextField(
                                readOnly = true,
                                value = selectedDurationLabel,
                                onValueChange = {},
                                label = { Text("Duración Estimada") },
                                trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = durationExpanded) },
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedTextColor = MaterialTheme.colorScheme.onSurface,
                                    unfocusedTextColor = MaterialTheme.colorScheme.onSurface,
                                    focusedBorderColor = MaterialTheme.colorScheme.primary,
                                    unfocusedBorderColor = MaterialTheme.colorScheme.outline
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .menuAnchor(MenuAnchorType.PrimaryNotEditable),
                                shape = RoundedCornerShape(12.dp)
                            )
                            ExposedDropdownMenu(
                                expanded = durationExpanded,
                                onDismissRequest = { durationExpanded = false }
                            ) {
                                durationOptions.forEach { (label, value) ->
                                    DropdownMenuItem(
                                        text = { Text(label) },
                                        onClick = {
                                            duration = value
                                            durationExpanded = false
                                        }
                                    )
                                }
                            }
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
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedTextColor = MaterialTheme.colorScheme.onSurface,
                                    unfocusedTextColor = MaterialTheme.colorScheme.onSurface,
                                    focusedBorderColor = MaterialTheme.colorScheme.primary,
                                    unfocusedBorderColor = MaterialTheme.colorScheme.outline
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .menuAnchor(MenuAnchorType.PrimaryNotEditable),
                                shape = RoundedCornerShape(12.dp)
                            )
                            ExposedDropdownMenu(
                                expanded = employeeExpanded,
                                onDismissRequest = { employeeExpanded = false }
                            ) {
                                if (employees.isEmpty()) {
                                    DropdownMenuItem(
                                        text = { Text("No hay personal registrado") },
                                        onClick = { employeeExpanded = false }
                                    )
                                } else {
                                    // Option to leave unassigned
                                    DropdownMenuItem(
                                        text = { Text("Sin asignar", color = MaterialTheme.colorScheme.onSurfaceVariant) },
                                        onClick = {
                                            selectedEmployee = null
                                            employeeExpanded = false
                                        }
                                    )
                                    HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))

                                    employees.forEach { emp ->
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
                                value = appointmentDateInput,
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

                    // --- SAVE / CANCEL BUTTONS ---
                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            OutlinedButton(
                                onClick = onDismiss,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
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
                                    if (searchClientQuery.isNotBlank() && appointmentDateInput.isNotBlank() && selectedServices.isNotEmpty()) {
                                        val finalServiceStr = selectedServices.joinToString(", ") { it.nombre }
                                        val durInt = duration.toIntOrNull() ?: 60
                                        onSave(selectedClient, searchClientQuery, selectedClient?.celular ?: inlineCellular, finalServiceStr, selectedEmployee, appointmentDateInput, finalFormattedTime, durInt)

                                        // Clear fields after saving to avoid confusion
                                        inlineName = ""
                                        inlineLastName = ""
                                        inlineCellular = ""
                                        searchClientQuery = ""
                                        selectedClient = null
                                        onDismiss()
                                    } else {
                                        showError = true
                                    }
                                },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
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
}

@Composable
fun MonthCalendarGrid(
    selectedDateStr: String,
    onDateSelected: (String) -> Unit,
    hasAppointmentsForDate: (String) -> Boolean,
    modifier: Modifier = Modifier,
) {
    val textMain = MaterialTheme.colorScheme.onSurface
    val textSecondary = MaterialTheme.colorScheme.onSurfaceVariant

    var currentCalendar by remember { mutableStateOf(Calendar.getInstance()) }
    val sdfMonthName = remember { SimpleDateFormat("MMMM yyyy", Locale("es", "ES")) }
    val sdfDate = remember { SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()) }

    val daysOfWeek = listOf("Do", "Lu", "Ma", "Mi", "Ju", "Vi", "Sa")

    // Generate days of month
    val daysInMonth = remember(currentCalendar.timeInMillis) {
        val list = mutableListOf<Date?>()
        val tempCal = currentCalendar.clone() as Calendar
        tempCal[Calendar.DAY_OF_MONTH] = 1
        val firstDayOfWeek = tempCal[Calendar.DAY_OF_WEEK] // 1 = Sunday, 2 = Monday...
        
        // Add empty slots before start of month
        repeat(firstDayOfWeek - 1) {
            list.add(null)
        }

        val totalDays = tempCal.getActualMaximum(Calendar.DAY_OF_MONTH)
        for (day in 1..totalDays) {
            tempCal[Calendar.DAY_OF_MONTH] = day
            list.add(tempCal.time)
        }
        list
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 6.dp)
    ) {
        // Calendar Header: Month Name + Navigation Arrows
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = sdfMonthName.format(currentCalendar.time).replaceFirstChar { it.uppercase() },
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
                color = textMain
            )

            Row {
                IconButton(onClick = {
                    val newCal = currentCalendar.clone() as Calendar
                    newCal.add(Calendar.MONTH, -1)
                    currentCalendar = newCal
                }) {
                    Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = "Mes Anterior", tint = textSecondary)
                }
                IconButton(onClick = {
                    val newCal = currentCalendar.clone() as Calendar
                    newCal.add(Calendar.MONTH, 1)
                    currentCalendar = newCal
                }) {
                    Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = "Siguiente Mes", tint = textSecondary)
                }
            }
        }

        Spacer(modifier = Modifier.height(4.dp))

        // Weekdays row
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            daysOfWeek.forEach { day ->
                Text(
                    text = day,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    color = textSecondary,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        Spacer(modifier = Modifier.height(6.dp))

        // Month Days grid (6 rows max)
        val rows = daysInMonth.chunked(7)
        rows.forEach { week ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                week.forEach { date ->
                    if (date != null) {
                        val dateStr = sdfDate.format(date)
                        val isSelected = dateStr == selectedDateStr
                        val hasAppointments = hasAppointmentsForDate(dateStr)

                        val dayCal = Calendar.getInstance().apply { time = date }
                        val dayNumStr = dayCal[Calendar.DAY_OF_MONTH].toString()

                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .aspectRatio(1f)
                                .padding(2.dp)
                                .clip(CircleShape)
                                .background(
                                    if (isSelected) MaterialTheme.colorScheme.primary else Color.Transparent
                                )
                                .clickable { onDateSelected(dateStr) },
                            contentAlignment = Alignment.Center
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(
                                    text = dayNumStr,
                                    fontSize = 13.sp,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                                    color = if (isSelected) MaterialTheme.colorScheme.onPrimary else textMain
                                )
                                if (hasAppointments) {
                                    Box(
                                        modifier = Modifier
                                            .size(4.dp)
                                            .background(if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.primary, CircleShape)
                                            .padding(top = 1.dp)
                                    )
                                }
                            }
                        }
                    } else {
                        Spacer(modifier = Modifier.weight(1f))
                    }
                }
                // Fill up missing columns if row is short
                if (week.size < 7) {
                    for (i in week.size until 7) {
                        Spacer(modifier = Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

@Composable
fun DatePickerDialogCustom(
    initialDateStr: String,
    onDateSelected: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val isDark = MaterialTheme.colorScheme.surface.luminance() < 0.5f
    Dialog(onDismissRequest = onDismiss) {
        Card(
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = if (isDark) Color(0xFF1E293B) else Color.White),
            modifier = Modifier
                .widthIn(max = 450.dp)
                .fillMaxWidth()
                .padding(16.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = "Seleccionar Fecha",
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (isDark) Color.White else Color(0xFF1E293B),
                    modifier = Modifier.padding(bottom = 8.dp)
                )

                MonthCalendarGrid(
                    selectedDateStr = initialDateStr,
                    onDateSelected = onDateSelected,
                    hasAppointmentsForDate = { false },
                    modifier = Modifier.widthIn(max = 400.dp)
                )

                Spacer(modifier = Modifier.height(16.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    TextButton(onClick = onDismiss) {
                        Text("Cerrar", color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}
