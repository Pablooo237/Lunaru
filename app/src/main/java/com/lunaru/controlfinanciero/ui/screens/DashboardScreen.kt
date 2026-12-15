package com.lunaru.controlfinanciero.ui.screens

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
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
import com.lunaru.controlfinanciero.ui.components.AnimatedMoneyText
import com.lunaru.controlfinanciero.ui.components.AppTopBar
import com.lunaru.controlfinanciero.ui.components.AppToastHost
import com.lunaru.controlfinanciero.ui.components.EmptyState
import com.lunaru.controlfinanciero.ui.components.ShimmerBox
import com.lunaru.controlfinanciero.ui.components.CollectAppEvents
import com.lunaru.controlfinanciero.ui.components.rememberToastState
import com.lunaru.controlfinanciero.ui.components.pressScale
import com.lunaru.controlfinanciero.ui.theme.AppTheme
import com.lunaru.controlfinanciero.ui.theme.Motion
import com.lunaru.controlfinanciero.ui.components.AppDialog

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DashboardScreen(
    viewModel: SaaSViewModel,
    modifier: Modifier = Modifier,
) {
    val balanceMonth by viewModel.monthlyBalance.collectAsState()
    val isLoadingData by viewModel.isLoadingData.collectAsState()
    val paymentMethodsBreakdown by viewModel.paymentMethodBreakdown.collectAsState()
    val employeeCommissions by viewModel.employeeCommissions.collectAsState()
    val selectedMonth by viewModel.selectedMonth.collectAsState()
    val availableMonths by viewModel.availableMonths.collectAsState()

    val currentTheme by viewModel.themeMode.collectAsState()
    val negocio by viewModel.negocioInfo.collectAsState(initial = null)
    val isAdmin by viewModel.isAdmin.collectAsState()
    val transacciones by viewModel.transacciones.collectAsState(initial = emptyList())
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
    val fabInteraction = remember { MutableInteractionSource() }

    val toastState = rememberToastState()

    // Surface confirmed write results (success + error) from the ViewModel.
    CollectAppEvents(viewModel, toastState)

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
    val positiveColor = AppTheme.colors.positive
    val mainTextColor = MaterialTheme.colorScheme.onSurface
    val secondaryTextColor = MaterialTheme.colorScheme.onSurfaceVariant
    val borderColor = MaterialTheme.colorScheme.outlineVariant
    val chipBgColor = MaterialTheme.colorScheme.surfaceVariant

    Box(modifier = modifier.fillMaxSize()) {
    Scaffold(
        modifier = Modifier.fillMaxSize(),
        topBar = {
            AppTopBar(
                title = "Control de Finanzas",
                actions = {
                    // Admin: back to the business selector without signing out.
                    if (isAdmin) {
                        IconButton(
                            onClick = { viewModel.backToSelector() },
                            modifier = Modifier.testTag("back_to_selector"),
                        ) {
                            Icon(
                                imageVector = Icons.Default.SwapHoriz,
                                contentDescription = "Cambiar negocio",
                                tint = MaterialTheme.colorScheme.primary,
                            )
                        }
                    }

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
                },
            )
        },
        floatingActionButton = {
            // Admin review mode: no transactions can be registered.
            if (!isAdmin) {
                FloatingActionButton(
                    onClick = { showFormDialog = true },
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                    shape = CircleShape,
                    interactionSource = fabInteraction,
                    modifier = Modifier
                        .testTag("dashboard_fab")
                        .pressScale(fabInteraction),
                ) {
                    Icon(
                        imageVector = Icons.Default.Add,
                        contentDescription = "Registrar Transacción",
                        modifier = Modifier.size(28.dp),
                    )
                }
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
                    shape = RoundedCornerShape(AppTheme.dimens.cardRadius),
                    colors = CardDefaults.cardColors(containerColor = cardBgColor),
                    border = BorderStroke(1.dp, borderColor),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(8.dp)
                                    .drawBehind {
                                        drawCircle(
                                            color = positiveColor.copy(alpha = pulseAlpha),
                                            radius = size.minDimension / 2f,
                                        )
                                    },
                            )
                            Column {
                                Text(
                                    text = "LICENCIA: ${negocio?.nombreLocal?.uppercase()?.takeIf { it.isNotBlank() } ?: "SPA & GLAMOUR"}",
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = secondaryTextColor,
                                    letterSpacing = 0.4.sp,
                                    maxLines = 1,
                                )
                                Text(
                                    text = "Suscripción Activa",
                                    fontSize = 13.sp,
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
                            shape = RoundedCornerShape(10.dp),
                        ) {
                            Text(
                                text = "EXP: $expDateStr",
                                fontSize = 9.sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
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
                val monthInteraction = remember { MutableInteractionSource() }
                val arrowRotation by animateFloatAsState(
                    targetValue = if (monthMenuExpanded) 180f else 0f,
                    animationSpec = Motion.settle(),
                    label = "monthArrow",
                )
                val monthBorderColor by animateColorAsState(
                    targetValue = if (monthMenuExpanded) {
                        MaterialTheme.colorScheme.primary.copy(alpha = 0.6f)
                    } else {
                        borderColor
                    },
                    animationSpec = Motion.settle(),
                    label = "monthBorder",
                )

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
                            border = BorderStroke(1.dp, monthBorderColor),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                            interactionSource = monthInteraction,
                            modifier = Modifier
                                .testTag("month_selector")
                                .pressScale(monthInteraction),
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
                                modifier = Modifier
                                    .size(18.dp)
                                    .rotate(arrowRotation),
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
                    shape = RoundedCornerShape(AppTheme.dimens.cardRadius),
                    colors = CardDefaults.cardColors(containerColor = Color.Transparent),
                    elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(
                                Brush.linearGradient(
                                    colors = listOf(AppTheme.colors.gradientStart, AppTheme.colors.gradientEnd),
                                ),
                            )
                            .drawBehind {
                                drawCircle(
                                    color = Color.White.copy(alpha = 0.10f),
                                    radius = size.maxDimension * 0.45f,
                                    center = androidx.compose.ui.geometry.Offset(size.width * 0.95f, -size.height * 0.15f),
                                )
                                drawCircle(
                                    color = Color.White.copy(alpha = 0.06f),
                                    radius = size.maxDimension * 0.30f,
                                    center = androidx.compose.ui.geometry.Offset(-size.width * 0.05f, size.height * 1.1f),
                                )
                            }
                            .padding(20.dp),
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                            Column {
                                Text(
                                    text = "BALANCE NETO",
                                    style = AppTheme.typography.eyebrow,
                                    color = Color.White.copy(alpha = 0.75f),
                                )
                                Text(
                                    text = remember(selectedMonth) { viewModel.monthLabel(selectedMonth) },
                                    style = AppTheme.typography.meta,
                                    color = Color.White.copy(alpha = 0.9f),
                                    modifier = Modifier.padding(top = 2.dp),
                                )
                                AnimatedMoneyText(
                                    value = balanceMonth.third,
                                    style = AppTheme.typography.amountLarge,
                                    color = Color.White,
                                    formatter = formatCurrency,
                                    modifier = Modifier.padding(top = 8.dp),
                                )
                            }

                            HorizontalDivider(color = Color.White.copy(alpha = 0.15f), thickness = 1.dp)

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                BalancePill(
                                    label = "INGRESOS",
                                    amount = balanceMonth.first,
                                    signPrefix = "+",
                                    icon = Icons.Default.ArrowUpward,
                                    amountColor = Color(0xFF86EFAC),
                                    formatter = formatCurrency,
                                    modifier = Modifier.weight(1f),
                                )
                                BalancePill(
                                    label = "EGRESOS",
                                    amount = balanceMonth.second,
                                    signPrefix = "-",
                                    icon = Icons.Default.ArrowDownward,
                                    amountColor = Color(0xFFFCA5A5),
                                    formatter = formatCurrency,
                                    modifier = Modifier.weight(1f),
                                )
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
                    shape = RoundedCornerShape(AppTheme.dimens.cardRadius),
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
                                style = AppTheme.typography.eyebrow,
                                color = secondaryTextColor,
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
                                    verticalAlignment = Alignment.Top,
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
                                        modifier = Modifier.padding(top = 2.dp),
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
                        } else if (isLoadingData) {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                ShimmerBox(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(40.dp),
                                    shape = RoundedCornerShape(12.dp),
                                )
                                ShimmerBox(
                                    modifier = Modifier
                                        .fillMaxWidth(0.7f)
                                        .height(40.dp),
                                    shape = RoundedCornerShape(12.dp),
                                )
                            }
                        } else {
                            EmptyState(
                                icon = Icons.Default.EventNote,
                                message = "No hay citas para hoy",
                                fill = false,
                            )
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
                    shape = RoundedCornerShape(AppTheme.dimens.cardRadius),
                    colors = CardDefaults.cardColors(containerColor = cardBgColor),
                    border = BorderStroke(1.dp, borderColor),
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text(
                            text = "Balance por Método de Pago",
                            style = AppTheme.typography.sectionTitle,
                            color = mainTextColor,
                            modifier = Modifier.padding(bottom = 12.dp),
                        )

                        if (isLoadingData) {
                            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                ShimmerBox(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(44.dp),
                                    shape = RoundedCornerShape(12.dp),
                                )
                                ShimmerBox(
                                    modifier = Modifier
                                        .fillMaxWidth(0.8f)
                                        .height(44.dp),
                                    shape = RoundedCornerShape(12.dp),
                                )
                            }
                        } else if (paymentMethodsBreakdown.isEmpty()) {
                            EmptyState(
                                icon = Icons.Default.ReceiptLong,
                                message = "No hay transacciones registradas este mes.",
                                fill = false,
                            )
                        } else {
                            Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                                paymentMethodsBreakdown.forEach { balance ->
                                    val method = balance.metodo
                                    val totalAmount = Money.fromCents(balance.netoCents)
                                    val income = Money.fromCents(balance.ingresosCents)
                                    val expenses = Money.fromCents(balance.egresosCents)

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
                                                    color = AppTheme.colors.positive,
                                                    fontWeight = FontWeight.Medium,
                                                )
                                                Text(
                                                    text = "↓ ${formatCurrency.format(expenses)}",
                                                    fontSize = 11.sp,
                                                    color = AppTheme.colors.negative,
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
                                            AnimatedMoneyText(
                                                value = totalAmount,
                                                style = TextStyle(fontSize = 16.sp, fontWeight = FontWeight.ExtraBold),
                                                color = if (totalAmount >= 0) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
                                                formatter = formatCurrency,
                                            )
                                        }
                                    }

                                    if (balance != paymentMethodsBreakdown.last()) {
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
                    shape = RoundedCornerShape(AppTheme.dimens.cardRadius),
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
                                style = AppTheme.typography.sectionTitle,
                                color = mainTextColor,
                            )
                            Icon(
                                imageVector = Icons.Default.Groups,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp),
                            )
                        }

                        Spacer(modifier = Modifier.height(12.dp))

                        if (isLoadingData) {
                            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                ShimmerBox(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(44.dp),
                                    shape = RoundedCornerShape(12.dp),
                                )
                                ShimmerBox(
                                    modifier = Modifier
                                        .fillMaxWidth(0.6f)
                                        .height(44.dp),
                                    shape = RoundedCornerShape(12.dp),
                                )
                            }
                        } else if (employeeCommissions.isEmpty()) {
                            EmptyState(
                                icon = Icons.Default.People,
                                message = "No hay personal registrado.",
                                fill = false,
                            )
                        } else {
                            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                employeeCommissions.forEach { info ->
                                    Surface(
                                        shape = RoundedCornerShape(16.dp),
                                        color = MaterialTheme.colorScheme.surfaceVariant,
                                        border = BorderStroke(1.dp, borderColor),
                                        modifier = Modifier.fillMaxWidth(),
                                    ) {
                                        Column(
                                            modifier = Modifier.padding(12.dp),
                                            verticalArrangement = Arrangement.spacedBy(8.dp),
                                        ) {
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
                                                            info.pendientePago < 0 -> MaterialTheme.colorScheme.error
                                                            info.pendientePago > 0 -> MaterialTheme.colorScheme.primary
                                                            else -> AppTheme.colors.positive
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
                                                    color = cardBgColor,
                                                    shape = RoundedCornerShape(8.dp),
                                                    modifier = Modifier.weight(1f),
                                                ) {
                                                    Column(modifier = Modifier.padding(8.dp)) {
                                                        Text("Comisión", fontSize = 9.sp, color = secondaryTextColor)
                                                        Text(formatCurrency.format(info.comisionGanada), fontSize = 12.sp, fontWeight = FontWeight.Bold, color = mainTextColor)
                                                    }
                                                }
                                                Surface(
                                                    color = cardBgColor,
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
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    AppToastHost(toastState)
    }

    // INTERACTIVE INCOME / EXPENSE INPUT FORM DIALOG
    if (showFormDialog) {
        AppDialog(
            onDismissRequest = { 
                if (showFormDialog) showFormDialog = false 
            },
        ) {
            Card(
                shape = RoundedCornerShape(AppTheme.dimens.cardRadius),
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

/** Pill de ingresos/egresos sobre la tarjeta de balance con gradiente. */
@Composable
private fun BalancePill(
    label: String,
    amount: Double,
    signPrefix: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    amountColor: Color,
    formatter: NumberFormat,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .background(Color.White.copy(alpha = 0.12f), RoundedCornerShape(14.dp))
            .padding(horizontal = 12.dp, vertical = 10.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = Color.White.copy(alpha = 0.8f),
                modifier = Modifier.size(12.dp),
            )
            Text(
                text = label,
                style = AppTheme.typography.badge,
                color = Color.White.copy(alpha = 0.75f),
            )
        }
        AnimatedMoneyText(
            value = amount,
            signPrefix = signPrefix,
            style = AppTheme.typography.amountSmall,
            color = amountColor,
            formatter = formatter,
            modifier = Modifier.padding(top = 4.dp),
        )
    }
}
