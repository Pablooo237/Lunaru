package com.example.ui.screens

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
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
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
fun DashboardScreen(
    viewModel: SaaSViewModel,
    modifier: Modifier = Modifier,
) {
    val balanceMonth by viewModel.monthlyBalance.collectAsState()
    val paymentMethodsBreakdown by viewModel.paymentMethodBreakdown.collectAsState()
    val employeeCommissions by viewModel.employeeCommissions.collectAsState()
    val selectedMonth by viewModel.selectedMonth.collectAsState()
    val availableMonths by viewModel.availableMonths.collectAsState()

    val currentTheme by viewModel.themeMode.collectAsState()
    val negocio by viewModel.negocioInfo.collectAsState(initial = null)
    val transList by viewModel.transacciones.collectAsState(initial = emptyList())
    val upcomingAppointmentsRaw by viewModel.citas.collectAsState(initial = emptyList())

    val upcomingAppointments = remember(upcomingAppointmentsRaw) {
        val todayStr = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(Date())
        upcomingAppointmentsRaw
            .asSequence()
            .filter { it.fecha == todayStr }
            .sortedWith(
                compareBy {
                    val isPm = it.hora.contains("PM", ignoreCase = true)
                    val cleanTime = it.hora.replace("AM", "", ignoreCase = true).replace("PM", "", ignoreCase = true).trim()
                    val parts = cleanTime.split(":")
                    val h = parts.getOrNull(0)?.toIntOrNull() ?: 0
                    val m = parts.getOrNull(1)?.toIntOrNull() ?: 0
                    val absoluteHour = if (isPm) (if (h == 12) 12 else h + 12) else (if (h == 12) 0 else h)
                    (absoluteHour * 60) + m
                },
            )
            .toList()
    }

    var showFormDialog by remember { mutableStateOf(value = false) }
    var selectedFormTab by remember { mutableIntStateOf(0) } // 0: Income, 1: Expense

    val snackbarHostState = remember { SnackbarHostState() }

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

    val formatCurrency = remember {
        NumberFormat.getCurrencyInstance(Locale.US).apply {
            minimumFractionDigits = 2
            maximumFractionDigits = 2
        }
    }

    val infiniteTransition = rememberInfiniteTransition(label = "pulse")
    val pulseAlpha by infiniteTransition.animateFloat(
        initialValue = 0.4f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(
            animation = tween(1200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "alpha",
    )

    // Theme-aware colors using MaterialTheme.colorScheme directly
    val bgColor = MaterialTheme.colorScheme.background
    val cardBgColor = MaterialTheme.colorScheme.surface
    val mainTextColor = MaterialTheme.colorScheme.onSurface
    val secondaryTextColor = MaterialTheme.colorScheme.onSurfaceVariant
    val borderColor = MaterialTheme.colorScheme.outlineVariant
    val chipBgColor = MaterialTheme.colorScheme.surfaceVariant

    Scaffold(
        modifier = modifier.fillMaxSize(),
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            // Modern Unified Header (Sticky)
            Surface(
                color = bgColor,
                tonalElevation = 2.dp,
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .statusBarsPadding()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column {
                        Text(
                            text = "LUNARU",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = MaterialTheme.colorScheme.primary,
                            letterSpacing = 1.5.sp,
                        )
                        Text(
                            text = "Control de Finanzas",
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold,
                            color = mainTextColor,
                        )
                    }

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        // Refresh Button
                        IconButton(
                            onClick = { viewModel.refreshLicenseManually() },
                            modifier = Modifier.testTag("refresh_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Default.Refresh,
                                contentDescription = "Sincronizar Manualmente",
                                tint = MaterialTheme.colorScheme.primary,
                            )
                        }

                        // Theme Toggling Menu
                        var showThemeMenu by remember { mutableStateOf(value = false) }
                        Box {
                            IconButton(onClick = { showThemeMenu = true }) {
                                Icon(
                                    imageVector = when (currentTheme) {
                                        "LIGHT" -> Icons.Default.LightMode
                                        "DARK" -> Icons.Default.DarkMode
                                        else -> Icons.Outlined.SettingsSuggest
                                    },
                                    contentDescription = "Modificar Tema",
                                    tint = mainTextColor,
                                )
                            }
                            DropdownMenu(
                                expanded = showThemeMenu,
                                onDismissRequest = { showThemeMenu = false },
                            ) {
                                DropdownMenuItem(
                                    text = { Text("Tema Claro") },
                                    leadingIcon = { Icon(Icons.Default.LightMode, "Light") },
                                    onClick = {
                                        viewModel.setThemeMode("LIGHT")
                                        showThemeMenu = false
                                    },
                                )
                                DropdownMenuItem(
                                    text = { Text("Tema Oscuro") },
                                    leadingIcon = { Icon(Icons.Default.DarkMode, "Dark") },
                                    onClick = {
                                        viewModel.setThemeMode("DARK")
                                        showThemeMenu = false
                                    },
                                )
                                DropdownMenuItem(
                                    text = { Text("Tema del Sistema") },
                                    leadingIcon = { Icon(Icons.Default.SettingsSuggest, "System") },
                                    onClick = {
                                        viewModel.setThemeMode("SYSTEM")
                                        showThemeMenu = false
                                    },
                                )
                            }
                        }
                    }
                }
            }
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = { showFormDialog = true },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                shape = CircleShape,
                modifier = Modifier.testTag("dashboard_fab"),
            ) {
                Icon(
                    imageVector = Icons.Default.Add,
                    contentDescription = "Registrar Transacción",
                    modifier = Modifier.size(28.dp),
                )
            }
        },
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .background(bgColor)
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            contentPadding = PaddingValues(top = innerPadding.calculateTopPadding() + 8.dp, bottom = 80.dp),
        ) {
            // Bento Item 1: License Status Badge
            item {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("license_badge"),
                    shape = RoundedCornerShape(24.dp),
                    colors = CardDefaults.cardColors(containerColor = cardBgColor),
                    border = BorderStroke(1.dp, borderColor),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(10.dp)
                                    .drawBehind {
                                        drawCircle(
                                            color = Color(0xFF22C55E).copy(alpha = pulseAlpha),
                                            radius = size.minDimension / 2f,
                                        )
                                    },
                            )
                            Column {
                                Text(
                                    text = "LICENCIA: ${negocio?.nombreLocal?.uppercase()?.takeIf { it.isNotBlank() } ?: "SPA & GLAMOUR"}",
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = secondaryTextColor,
                                    letterSpacing = 0.5.sp,
                                )
                                Text(
                                    text = "Suscripción Activa",
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = mainTextColor,
                                )
                            }
                        }
                        val expDateStr = remember(negocio?.fechaVencimiento) {
                            if ((negocio != null) && (negocio!!.fechaVencimiento.time > 0L)) {
                                try {
                                    SimpleDateFormat("dd/MM/yyyy", Locale.getDefault()).format(negocio!!.fechaVencimiento)
                                } catch (_: Exception) {
                                    "31/12/2025"
                                }
                            } else {
                                "31/12/2025"
                            }
                        }
                        Surface(
                            color = MaterialTheme.colorScheme.primaryContainer,
                            shape = RoundedCornerShape(12.dp),
                        ) {
                            Text(
                                text = "EXP: $expDateStr",
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            )
                        }
                    }
                }
            }

            // Bento Item 1.5: Month Selector (Dashboard + Historial scope)
            item {
                val monthsToShow = remember(availableMonths, selectedMonth) {
                    availableMonths.ifEmpty { listOf(selectedMonth) }.let { if (selectedMonth in it) it else listOf(selectedMonth) + it }
                }
                val selectedMonthLabel = remember(selectedMonth) { viewModel.monthLabel(selectedMonth) }
                var monthMenuExpanded by remember { mutableStateOf(value = false) }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "MES EN REVISIÓN",
                        fontSize = 10.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = secondaryTextColor,
                        letterSpacing = 1.sp,
                    )

                    Box {
                        Button(
                            onClick = { monthMenuExpanded = true },
                            colors = ButtonDefaults.buttonColors(containerColor = cardBgColor, contentColor = mainTextColor),
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, borderColor),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                            modifier = Modifier.testTag("month_selector"),
                        ) {
                            Icon(
                                imageVector = Icons.Default.CalendarMonth,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(16.dp),
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = selectedMonthLabel,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                color = mainTextColor,
                            )
                            Icon(
                                imageVector = Icons.Default.ArrowDropDown,
                                contentDescription = "Cambiar Mes",
                                tint = secondaryTextColor,
                                modifier = Modifier.size(18.dp),
                            )
                        }

                        DropdownMenu(
                            expanded = monthMenuExpanded,
                            onDismissRequest = { monthMenuExpanded = false },
                            modifier = Modifier.background(cardBgColor),
                        ) {
                            monthsToShow.forEach { month ->
                                val isSelected = month == selectedMonth
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            text = viewModel.monthLabel(month),
                                            color = if (isSelected) MaterialTheme.colorScheme.primary else mainTextColor,
                                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                                        )
                                    },
                                    onClick = {
                                        viewModel.setSelectedMonth(month)
                                        monthMenuExpanded = false
                                    },
                                )
                            }
                        }
                    }
                }
            }

            // Bento Item 2: Main Balance Card (Bento Focus)
            item {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("balance_card"),
                    shape = RoundedCornerShape(24.dp),
                    colors = CardDefaults.cardColors(containerColor = Color.Transparent),
                    elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(
                                Brush.linearGradient(
                                    colors = listOf(MaterialTheme.colorScheme.primary, Color(0xFF1D4ED8)),
                                ),
                            )
                            .drawBehind {
                                drawCircle(
                                    color = Color.White.copy(alpha = 0.08f),
                                    radius = size.maxDimension * 0.35f,
                                    center = androidx.compose.ui.geometry.Offset(size.width * 0.9f, size.height * 0.1f),
                                )
                            }
                            .padding(20.dp),
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                            Column {
                                Text(
                                    text = "Balance Neto — ${remember(selectedMonth) { viewModel.monthLabel(selectedMonth) }}",
                                    fontSize = 12.sp,
                                    color = Color.White.copy(alpha = 0.8f),
                                    fontWeight = FontWeight.Medium,
                                )
                                Text(
                                    text = formatCurrency.format(balanceMonth.third),
                                    fontSize = 32.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White,
                                    modifier = Modifier.padding(top = 4.dp),
                                )
                            }
                            
                            HorizontalDivider(color = Color.White.copy(alpha = 0.15f), thickness = 1.dp)
                            
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(16.dp),
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "INGRESOS",
                                        fontSize = 9.sp,
                                        color = Color.White.copy(alpha = 0.7f),
                                        fontWeight = FontWeight.Bold,
                                        letterSpacing = 0.5.sp,
                                    )
                                    Text(
                                        text = "+${formatCurrency.format(balanceMonth.first)}",
                                        fontSize = 15.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = Color(0xFF86EFAC),
                                        modifier = Modifier.padding(top = 2.dp),
                                    )
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "EGRESOS",
                                        fontSize = 9.sp,
                                        color = Color.White.copy(alpha = 0.7f),
                                        fontWeight = FontWeight.Bold,
                                        letterSpacing = 0.5.sp,
                                    )
                                    Text(
                                        text = "-${formatCurrency.format(balanceMonth.second)}",
                                        fontSize = 15.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = Color(0xFFFCA5A5),
                                        modifier = Modifier.padding(top = 2.dp),
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Bento Item 3: Próximas Citas (Full Width List)
            item {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("next_appointment_card"),
                    shape = RoundedCornerShape(24.dp),
                    colors = CardDefaults.cardColors(containerColor = cardBgColor),
                    border = BorderStroke(1.dp, borderColor),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "PRÓXIMAS CITAS",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = secondaryTextColor,
                                letterSpacing = 1.sp,
                            )

                            val todayDisplayStr = remember {
                                SimpleDateFormat("d 'de' MMMM", Locale("es", "ES")).format(Date())
                            }
                            Text(
                                text = todayDisplayStr.uppercase(),
                                fontSize = 10.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = MaterialTheme.colorScheme.primary,
                                letterSpacing = 0.5.sp,
                            )
                        }
                        
                        if (upcomingAppointments.isNotEmpty()) {
                            upcomingAppointments.forEach { appointment ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .background(chipBgColor, RoundedCornerShape(12.dp))
                                        .padding(12.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = appointment.clienteNombre,
                                            fontSize = 14.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = mainTextColor,
                                            maxLines = 1,
                                        )
                                        Text(
                                            text = appointment.servicio,
                                            fontSize = 11.sp,
                                            color = MaterialTheme.colorScheme.primary,
                                            fontWeight = FontWeight.Medium,
                                        )
                                        if (appointment.empleadoNombre.isNotBlank()) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                modifier = Modifier.padding(top = 2.dp),
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Default.Person,
                                                    contentDescription = null,
                                                    modifier = Modifier.size(10.dp),
                                                    tint = secondaryTextColor,
                                                )
                                                Spacer(modifier = Modifier.width(4.dp))
                                                Text(
                                                    text = appointment.empleadoNombre,
                                                    fontSize = 10.sp,
                                                    color = secondaryTextColor,
                                                    fontWeight = FontWeight.Normal,
                                                )
                                            }
                                        }
                                    }
                                    Surface(
                                        color = MaterialTheme.colorScheme.primaryContainer,
                                        shape = RoundedCornerShape(8.dp),
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.Schedule,
                                                contentDescription = null,
                                                modifier = Modifier.size(12.dp),
                                                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                            )
                                            Text(
                                                text = appointment.hora,
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                            )
                                        }
                                    }
                                }
                            }
                        } else {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(60.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = "No hay más citas para hoy",
                                    fontSize = 13.sp,
                                    color = secondaryTextColor,
                                )
                            }
                        }
                    }
                }
            }

            // Bento Item 6: Detailed breakdown lists (Methods) styled beautifully
            item {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("payment_methods_card"),
                    shape = RoundedCornerShape(24.dp),
                    colors = CardDefaults.cardColors(containerColor = cardBgColor),
                    border = BorderStroke(1.dp, borderColor),
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text(
                            text = "Balance por Método de Pago",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            color = secondaryTextColor,
                            modifier = Modifier.padding(bottom = 12.dp),
                        )

                        if (paymentMethodsBreakdown.isEmpty()) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(80.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = "No hay transacciones registradas este mes.",
                                    fontSize = 13.sp,
                                    color = secondaryTextColor,
                                    textAlign = TextAlign.Center,
                                )
                            }
                        } else {
                            Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                                paymentMethodsBreakdown.forEach { (method, totalAmount) ->
                                    // Calculate income and expenses for this specific method (Filtered by selected month)
                                    val methodTransactions = transList.filter { 
                                        it.metodoPago.equals(method, ignoreCase = true) &&
                                        try { SimpleDateFormat("yyyy-MM", Locale.getDefault()).format(Date(it.timestamp)) == selectedMonth } catch (_: Exception) { false }
                                    }
                                    val income = methodTransactions.asSequence().filter { it.tipo == "INGRESOS" }.sumOf { it.monto + it.extra }
                                    val expenses = methodTransactions.asSequence().filter { it.tipo == "EGRESOS" }.sumOf { it.monto }

                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = method,
                                                fontSize = 15.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = mainTextColor,
                                            )
                                            Row(
                                                modifier = Modifier.padding(top = 4.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            ) {
                                                Text(
                                                    text = "↑ ${formatCurrency.format(income)}",
                                                    fontSize = 11.sp,
                                                    color = Color(0xFF16A34A),
                                                    fontWeight = FontWeight.Medium,
                                                )
                                                Text(
                                                    text = "↓ ${formatCurrency.format(expenses)}",
                                                    fontSize = 11.sp,
                                                    color = Color(0xFFDC2626),
                                                    fontWeight = FontWeight.Medium,
                                                )
                                            }
                                        }
                                        
                                        Column(horizontalAlignment = Alignment.End) {
                                            Text(
                                                text = "Disponible:",
                                                fontSize = 10.sp,
                                                color = secondaryTextColor,
                                            )
                                            Text(
                                                text = formatCurrency.format(totalAmount),
                                                fontSize = 16.sp,
                                                fontWeight = FontWeight.ExtraBold,
                                                color = if (totalAmount >= 0) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
                                            )
                                        }
                                    }
                                    
                                    if (method != paymentMethodsBreakdown.last().first) {
                                        HorizontalDivider(color = borderColor.copy(alpha = 0.5f), thickness = 0.5.dp)
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Bento Item 7: Employee Commissions Breakdown
            item {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("employee_commissions_card"),
                    shape = RoundedCornerShape(24.dp),
                    colors = CardDefaults.cardColors(containerColor = cardBgColor),
                    border = BorderStroke(1.dp, borderColor),
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "Comisiones del Personal",
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                                color = secondaryTextColor,
                            )
                            Icon(
                                imageVector = Icons.Default.Groups,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp),
                            )
                        }

                        Spacer(modifier = Modifier.height(16.dp))

                        if (employeeCommissions.isEmpty()) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(80.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = "No hay personal registrado.",
                                    fontSize = 13.sp,
                                    color = secondaryTextColor,
                                )
                            }
                        } else {
                            Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                                employeeCommissions.forEach { info ->
                                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            Column {
                                                Text(
                                                    text = info.empleado.fullName(),
                                                    fontSize = 15.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    color = mainTextColor,
                                                )
                                                Text(
                                                    text = "Generó: ${formatCurrency.format(info.totalGenerado)} (${info.comisionPorcentaje.toInt()}%)",
                                                    fontSize = 11.sp,
                                                    color = secondaryTextColor,
                                                )
                                            }
                                            
                                            Column(horizontalAlignment = Alignment.End) {
                                                Text(
                                                    text = "Saldo Pendiente",
                                                    fontSize = 10.sp,
                                                    color = secondaryTextColor,
                                                )
                                                Text(
                                                    text = formatCurrency.format(info.pendientePago),
                                                    fontSize = 16.sp,
                                                    fontWeight = FontWeight.ExtraBold,
                                                    color = when {
                                                        info.pendientePago < 0 -> Color.Red
                                                        info.pendientePago > 0 -> MaterialTheme.colorScheme.primary
                                                        else -> Color(0xFF16A34A)
                                                    },
                                                )
                                            }
                                        }
                                        
                                        // Visual details
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                                        ) {
                                            Surface(
                                                color = MaterialTheme.colorScheme.surfaceVariant,
                                                shape = RoundedCornerShape(8.dp),
                                                modifier = Modifier.weight(1f),
                                            ) {
                                                Column(modifier = Modifier.padding(8.dp)) {
                                                    Text("Comisión", fontSize = 9.sp, color = secondaryTextColor)
                                                    Text(formatCurrency.format(info.comisionGanada), fontSize = 12.sp, fontWeight = FontWeight.Bold, color = mainTextColor)
                                                }
                                            }
                                            Surface(
                                                color = MaterialTheme.colorScheme.surfaceVariant,
                                                shape = RoundedCornerShape(8.dp),
                                                modifier = Modifier.weight(1f),
                                            ) {
                                                Column(modifier = Modifier.padding(8.dp)) {
                                                    Text("Pagado", fontSize = 9.sp, color = secondaryTextColor)
                                                    Text(formatCurrency.format(info.comisionPagada), fontSize = 12.sp, fontWeight = FontWeight.Bold, color = mainTextColor)
                                                }
                                            }
                                        }
                                    }
                                    
                                    if (info != employeeCommissions.last()) {
                                        HorizontalDivider(color = borderColor.copy(alpha = 0.5f), thickness = 0.5.dp)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    // INTERACTIVE INCOME / EXPENSE INPUT FORM DIALOG
    if (showFormDialog) {
        Dialog(
            onDismissRequest = { 
                if (showFormDialog) showFormDialog = false 
            },
        ) {
            Card(
                shape = RoundedCornerShape(24.dp),
                colors = CardDefaults.cardColors(containerColor = cardBgColor),
                modifier = Modifier
                    .widthIn(max = 500.dp)
                    .fillMaxWidth()
                    .padding(vertical = 12.dp)
                    .testTag("form_dialog"),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(20.dp)
                        .verticalScroll(rememberScrollState()),
                ) {
                    // Header Tabs
                    TabRow(
                        selectedTabIndex = selectedFormTab,
                        containerColor = cardBgColor,
                        contentColor = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Tab(
                            selected = selectedFormTab == 0,
                            onClick = { selectedFormTab = 0 },
                            text = { Text("INGRESOS", fontWeight = FontWeight.Bold) },
                        )
                        Tab(
                            selected = selectedFormTab == 1,
                            onClick = { selectedFormTab = 1 },
                            text = { Text("EGRESOS", fontWeight = FontWeight.Bold) },
                        )
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    if (selectedFormTab == 0) {
                        IncomeFormContent(
                            viewModel = viewModel,
                            formatCurrency = formatCurrency,
                        ) {
                            // Success/error snackbar is emitted centrally via viewModel.events.
                            if (showFormDialog) showFormDialog = false
                        }
                    } else {
                        // --- EXPENSE FORM ---
                        ExpenseFormContent(
                            viewModel = viewModel,
                            formatCurrency = formatCurrency,
                        ) {
                            // Success/error snackbar is emitted centrally via viewModel.events.
                            if (showFormDialog) showFormDialog = false
                        }
                    }
                }
            }
        }
    }
}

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

    val isDark = MaterialTheme.colorScheme.surface.luminance() < 0.5f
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
        fontSize = 15.sp,
        fontWeight = FontWeight.Bold,
        color = if (isDark) Color.White else Color(0xFF1E293B),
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

    // Method Payment Selector
    ExposedDropdownMenuBox(
        expanded = paymentExpanded,
        onExpandedChange = { paymentExpanded = !paymentExpanded },
        modifier = Modifier.fillMaxWidth(),
    ) {
        OutlinedTextField(
            readOnly = true,
            value = selectedPayment,
            onValueChange = {},
            label = { Text("Método de Pago") },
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
            paymentMethods.forEach { met ->
                DropdownMenuItem(
                    text = { Text(met) },
                    onClick = {
                        selectedPayment = met
                        paymentExpanded = false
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
        color = if (isDark) Color(0xFF064E3B) else Color(0xFFF0FDF4),
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column {
                Text(text = "Desglose Total:", fontSize = 11.sp, color = if (isDark) Color(0xFF6EE7B7) else Color(0xFF15803D))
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
                    color = if (isDark) Color(0xFFA7F3D0) else Color(0xFF16A34A),
                )
                Text(
                    text = "Método: ${selectedPayment.ifBlank { "No seleccionado" }}",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (isDark) Color(0xFFA7F3D0) else Color(0xFF15803D),
                    modifier = Modifier.padding(top = 2.dp),
                )
            }
            Text(
                text = formatCurrency.format(totalVal),
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold,
                color = if (isDark) Color(0xFF6EE7B7) else Color(0xFF16A34A),
            )
        }
    }

    Spacer(modifier = Modifier.height(20.dp))

    Button(
        onClick = {
            if ((serviceMontoVal > 0) && selectedServices.isNotEmpty() && selectedEmployee.isNotBlank()) {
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
        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF22C55E)),
        modifier = Modifier
            .fillMaxWidth()
            .height(48.dp),
        shape = RoundedCornerShape(12.dp),
    ) {
        Icon(imageVector = Icons.Default.Save, contentDescription = "Guardar Ingreso", tint = Color.White)
        Spacer(modifier = Modifier.width(8.dp))
        Text("Guardar Ingreso", fontWeight = FontWeight.Bold, color = Color.White)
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
    var selectedPayment by remember { mutableStateOf(if (paymentMethods.isNotEmpty()) paymentMethods[0] else "") }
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

    val isDark = MaterialTheme.colorScheme.surface.luminance() < 0.5f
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
        fontSize = 15.sp,
        fontWeight = FontWeight.Bold,
        color = if (isDark) Color.White else Color(0xFF1E293B),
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
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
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
            label = { Text("Forma de Pago") },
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
            paymentMethods.forEach { met ->
                DropdownMenuItem(
                    text = { Text(met) },
                    onClick = {
                        selectedPayment = met
                        paymentExpanded = false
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
        color = if (isDark) Color(0xFF450A0A) else Color(0xFFFEF2F2),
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
                    color = if (isDark) Color(0xFFFCA5A5) else Color(0xFF991B1B),
                )
                Text(
                    text = "Categoría: $selectedCategory",
                    fontSize = 11.sp,
                    color = if (isDark) Color(0xFFFECACA) else Color(0xFFB91C1C),
                )
                Text(
                    text = "Método: ${selectedPayment.ifBlank { "No seleccionado" }}",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (isDark) Color(0xFFFECACA) else Color(0xFF991B1B),
                    modifier = Modifier.padding(top = 2.dp),
                )
            }
            Text(
                text = formatCurrency.format(amountVal),
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold,
                color = if (isDark) Color(0xFFFCA5A5) else Color(0xFFDC2626),
            )
        }
    }

    Spacer(modifier = Modifier.height(20.dp))

    Button(
        onClick = {
            val isEmployeeValid = if (selectedCategory == "Personal") selectedEmployee.isNotBlank() else true
            if ((concepto.isNotBlank()) && (amountVal > 0) && isEmployeeValid) {
                viewModel.saveExpense(
                    concepto = concepto,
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
        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFEF4444)),
        modifier = Modifier
            .fillMaxWidth()
            .height(48.dp),
        shape = RoundedCornerShape(12.dp),
    ) {
        Icon(imageVector = Icons.Default.Save, contentDescription = "Guardar Egreso", tint = Color.White)
        Spacer(modifier = Modifier.width(8.dp))
        Text("Guardar Egreso", fontWeight = FontWeight.Bold, color = Color.White)
    }
}
