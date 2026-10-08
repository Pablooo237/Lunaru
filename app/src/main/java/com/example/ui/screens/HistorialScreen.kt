package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Cancel
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.example.data.Transaccion
import com.example.viewmodel.SaaSViewModel
import kotlinx.coroutines.launch
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.*
import androidx.compose.foundation.isSystemInDarkTheme

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HistorialScreen(
    viewModel: SaaSViewModel,
    modifier: Modifier = Modifier
) {
    val filteredList by viewModel.filteredTransactions.collectAsState()
    val employees by viewModel.empleados.collectAsState()
    val localConfig by viewModel.config.collectAsState()

    // Filters states connected to ViewModel
    val searchQuery by viewModel.searchQueries.collectAsState()
    val selectedType by viewModel.filterType.collectAsState()
    val selectedEmployee by viewModel.filterEmployee.collectAsState()
    val selectedPaymentMethod by viewModel.filterPaymentMethod.collectAsState()
    val selectedDate by viewModel.filterDate.collectAsState()
    val selectedMonth by viewModel.selectedMonth.collectAsState()

    // Theme values
    val cardBgColor = MaterialTheme.colorScheme.surface
    val isDark = cardBgColor.luminance() < 0.5f
    val bgColor = MaterialTheme.colorScheme.background
    val mainTextColor = MaterialTheme.colorScheme.onSurface
    val secondaryTextColor = MaterialTheme.colorScheme.onSurfaceVariant
    val borderColor = MaterialTheme.colorScheme.outlineVariant

    // Dropdown expansion states
    var typeExpanded by remember { mutableStateOf(value = false) }
    var employeeExpanded by remember { mutableStateOf(false) }
    var paymentExpanded by remember { mutableStateOf(false) }
    var showDatePicker by remember { mutableStateOf(false) }
    var transactionToDelete by remember { mutableStateOf<Transaccion?>(null) }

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

    // Constants
    val typesList = listOf("TODOS", "INGRESOS", "EGRESOS")
    val paymentsList = remember(localConfig.paymentMethods) {
        listOf("TODOS") + localConfig.paymentMethods
    }

    val formatCurrency = remember {
        NumberFormat.getCurrencyInstance(Locale.US).apply {
            minimumFractionDigits = 2
            maximumFractionDigits = 2
        }
    }

    val sdfDate = remember { SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault()) }

    Scaffold(
        modifier = modifier.fillMaxSize(),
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
                            text = "Historial de Caja",
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold,
                            color = mainTextColor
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
                .padding(horizontal = 16.dp)
        ) {            Spacer(modifier = Modifier.height(10.dp))

            // 1. FREE-TEXT SEARCH BOX
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { viewModel.searchQueries.value = it },
                placeholder = { Text("Buscar concepto o nota...", color = secondaryTextColor) },
                leadingIcon = { Icon(imageVector = Icons.Outlined.Search, contentDescription = "Buscar", tint = secondaryTextColor) },
                trailingIcon = {
                    if (searchQuery.isNotBlank()) {
                        IconButton(onClick = { viewModel.searchQueries.value = "" }) {
                            Icon(imageVector = Icons.Default.Clear, contentDescription = "Limpiar", tint = secondaryTextColor)
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedTextColor = mainTextColor,
                    unfocusedTextColor = mainTextColor,
                    focusedContainerColor = cardBgColor,
                    unfocusedContainerColor = cardBgColor,
                    focusedBorderColor = borderColor,
                    unfocusedBorderColor = borderColor,
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("history_search_input")
            )

            Spacer(modifier = Modifier.height(10.dp))

            // 2. COMBINED DROPDOWN FILTERS ROW
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                // TYPE FILTER
                Box(modifier = Modifier.weight(1f)) {
                    Button(
                        onClick = { typeExpanded = true },
                        colors = ButtonDefaults.buttonColors(containerColor = cardBgColor, contentColor = mainTextColor),
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, borderColor),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = when(selectedType) {
                                    "INGRESOS" -> "Ingresos"
                                    "EGRESOS" -> "Gastos"
                                    else -> "Tipo"
                                },
                                fontSize = 11.sp,
                                maxLines = 1,
                                color = mainTextColor
                            )
                            Icon(Icons.Default.ArrowDropDown, "dropdown", tint = secondaryTextColor, modifier = Modifier.size(16.dp))
                        }
                    }
                    DropdownMenu(expanded = typeExpanded, onDismissRequest = { typeExpanded = false }, modifier = Modifier.background(cardBgColor)) {
                        typesList.forEach { t ->
                            DropdownMenuItem(
                                text = { Text(if (t == "TODOS") "Todos" else if (t == "INGRESOS") "Ingresos" else "Gastos", color = mainTextColor) },
                                onClick = {
                                    viewModel.filterType.value = t
                                    typeExpanded = false
                                }
                            )
                        }
                    }
                }

                // EMPLOYEE FILTER
                Box(modifier = Modifier.weight(1.2f)) {
                    Button(
                        onClick = { employeeExpanded = true },
                        colors = ButtonDefaults.buttonColors(containerColor = cardBgColor, contentColor = mainTextColor),
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, borderColor),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = if (selectedEmployee == "TODOS") "Personal" else selectedEmployee.split(" ").getOrNull(0) ?: "Personal",
                                fontSize = 11.sp,
                                maxLines = 1,
                                color = mainTextColor
                            )
                            Icon(Icons.Default.ArrowDropDown, "dropdown", tint = secondaryTextColor, modifier = Modifier.size(16.dp))
                        }
                    }
                    DropdownMenu(expanded = employeeExpanded, onDismissRequest = { employeeExpanded = false }, modifier = Modifier.background(cardBgColor)) {
                        DropdownMenuItem(
                            text = { Text("Todos", color = mainTextColor) },
                            onClick = {
                                viewModel.filterEmployee.value = "TODOS"
                                employeeExpanded = false
                            }
                        )
                        employees.forEach { emp ->
                            DropdownMenuItem(
                                text = { Text(emp.fullName(), color = mainTextColor) },
                                onClick = {
                                    viewModel.filterEmployee.value = emp.fullName()
                                    employeeExpanded = false
                                }
                            )
                        }
                    }
                }

                // PAYMENT FILTER
                Box(modifier = Modifier.weight(1.2f)) {
                    Button(
                        onClick = { paymentExpanded = true },
                        colors = ButtonDefaults.buttonColors(containerColor = cardBgColor, contentColor = mainTextColor),
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, borderColor),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = if (selectedPaymentMethod == "TODOS") "Pago" else selectedPaymentMethod,
                                fontSize = 11.sp,
                                maxLines = 1,
                                color = mainTextColor
                            )
                            Icon(Icons.Default.ArrowDropDown, "dropdown", tint = secondaryTextColor, modifier = Modifier.size(16.dp))
                        }
                    }
                    DropdownMenu(expanded = paymentExpanded, onDismissRequest = { paymentExpanded = false }, modifier = Modifier.background(cardBgColor)) {
                        paymentsList.forEach { p ->
                            DropdownMenuItem(
                                text = { Text(if (p == "TODOS") "Todos" else p, color = mainTextColor) },
                                onClick = {
                                    viewModel.filterPaymentMethod.value = p
                                    paymentExpanded = false
                                }
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // 3. DATE SELECTOR INPUT (INTERACTIVE DATE PICKER DIALOG)
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                if (showDatePicker) {
                    DatePickerDialogCustom(
                        initialDateStr = selectedDate ?: SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(Date()),
                        onDateSelected = {
                            viewModel.filterDate.value = it
                            showDatePicker = false
                        }
                    ) { showDatePicker = false }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .clickable { showDatePicker = true }
                        .background(
                            if (selectedDate != null) Color(0xFFDBEAFE) else cardBgColor,
                            RoundedCornerShape(8.dp)
                        )
                        .padding(horizontal = 10.dp, vertical = 6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.CalendarMonth,
                        contentDescription = "Fecha",
                        tint = if (selectedDate != null) MaterialTheme.colorScheme.primary else secondaryTextColor,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    
                    val currentMonthLabel = remember(selectedMonth) {
                        viewModel.monthLabel(selectedMonth)
                    }
                    
                    Text(
                        text = if (selectedDate != null) "Filtrando por: $selectedDate" else "Mostrando: $currentMonthLabel",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (selectedDate != null) MaterialTheme.colorScheme.primary else secondaryTextColor
                    )
                }

                if ((selectedDate != null) || (selectedType != "TODOS") || (selectedEmployee != "TODOS") || (selectedPaymentMethod != "TODOS")) {
                    TextButton(
                        onClick = {
                            viewModel.filterType.value = "TODOS"
                            viewModel.filterEmployee.value = "TODOS"
                            viewModel.filterPaymentMethod.value = "TODOS"
                            viewModel.filterDate.value = null
                        },
                        contentPadding = PaddingValues(0.dp)
                    ) {
                        Icon(imageVector = Icons.Outlined.Cancel, contentDescription = "Limpiar", modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Limpiar filtros", fontSize = 11.sp)
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // 4. TRANSACTION RECONCILIATION LIST
            if (filteredList.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "No se encontraron transacciones con los filtros seleccionados.",
                        color = secondaryTextColor,
                        fontSize = 13.sp,
                        textAlign = TextAlign.Center
                    )
                }
            } else {
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    contentPadding = PaddingValues(bottom = 80.dp)
                ) {
                    items(filteredList) { trans ->
                        val isIngreso = trans.tipo == "INGRESOS"
                        val totalAmount = if (isIngreso) (trans.monto + trans.extra) else trans.monto

                        Card(
                            shape = RoundedCornerShape(24.dp),
                            colors = CardDefaults.cardColors(containerColor = cardBgColor),
                            border = BorderStroke(1.dp, borderColor),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("transaction_item_card")
                        ) {
                            Column(modifier = Modifier.padding(14.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.Top
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = trans.concepto,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 14.sp,
                                            color = mainTextColor
                                        )

                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            modifier = Modifier.padding(top = 4.dp)
                                        ) {
                                            Surface(
                                                color = if (isIngreso) Color(0xFFDCFCE7).copy(alpha = if (isDark) 0.15f else 1.0f) else Color(0xFFFEE2E2).copy(alpha = if (isDark) 0.15f else 1.0f),
                                                shape = RoundedCornerShape(4.dp)
                                            ) {
                                                Text(
                                                    text = if (isIngreso) "INGRESO" else "GASTO",
                                                    fontSize = 9.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    color = if (isIngreso) (if (isDark) Color(0xFF4ADE80) else Color(0xFF15803D)) else (if (isDark) Color(0xFFFCA5A5) else Color(0xFFB91C1C)),
                                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                                )
                                            }

                                            Spacer(modifier = Modifier.width(6.dp))

                                            Text(
                                                text = trans.metodoPago,
                                                fontSize = 11.sp,
                                                color = secondaryTextColor
                                            )

                                            if (trans.empleado.isNotBlank()) {
                                                Spacer(modifier = Modifier.width(6.dp))
                                                Text(
                                                    text = "•  ${trans.empleado}",
                                                    fontSize = 11.sp,
                                                    color = Color(0xFF3B82F6),
                                                    fontWeight = FontWeight.Medium
                                                )
                                            }
                                        }
                                    }

                                    Column(horizontalAlignment = Alignment.End) {
                                        Text(
                                            text = (if (isIngreso) "+" else "-") + formatCurrency.format(totalAmount),
                                            fontSize = 16.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = if (isIngreso) Color(0xFF22C55E) else Color(0xFFEF4444)
                                        )

                                        IconButton(
                                            onClick = { transactionToDelete = trans },
                                            modifier = Modifier.size(24.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.DeleteOutline,
                                                contentDescription = "Eliminar",
                                                tint = secondaryTextColor,
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }
                                    }
                                }

                                if (trans.nota.isNotBlank()) {
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Text(
                                        text = "Nota: ${trans.nota}",
                                        fontSize = 11.sp,
                                        color = secondaryTextColor,
                                        modifier = Modifier
                                            .background(if (isDark) Color(0xFF334155) else Color(0xFFF1F5F9), RoundedCornerShape(4.dp))
                                            .padding(6.dp)
                                    )
                                }

                                val dateFormatted = try {
                                    sdfDate.format(Date(trans.timestamp))
                                } catch (e: Exception) {
                                    ""
                                }

                                if (dateFormatted.isNotBlank()) {
                                    Text(
                                        text = dateFormatted,
                                        fontSize = 10.sp,
                                        color = secondaryTextColor,
                                        modifier = Modifier.align(Alignment.End).padding(top = 4.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (transactionToDelete != null) {
        AlertDialog(
            onDismissRequest = { transactionToDelete = null },
            title = { Text("Confirmar Eliminación") },
            text = { Text("¿Estás segura de que deseas eliminar esta transacción de ${formatCurrency.format(transactionToDelete!!.monto + transactionToDelete!!.extra)}?") },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.deleteTransaction(transactionToDelete!!.id)
                        transactionToDelete = null
                    },
                    colors = ButtonDefaults.textButtonColors(contentColor = Color(0xFFEF4444))
                ) {
                    Text("Eliminar")
                }
            },
            dismissButton = {
                TextButton(onClick = { transactionToDelete = null }) {
                    Text("Cancelar")
                }
            }
        )
    }
}
