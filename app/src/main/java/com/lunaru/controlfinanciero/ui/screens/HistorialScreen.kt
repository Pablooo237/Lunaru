package com.lunaru.controlfinanciero.ui.screens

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
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.lunaru.controlfinanciero.data.Pagos
import com.lunaru.controlfinanciero.data.Transaccion
import com.lunaru.controlfinanciero.ui.components.ConfirmDeleteDialog
import com.lunaru.controlfinanciero.ui.components.DatePickerDialogCustom
import com.lunaru.controlfinanciero.ui.components.AppTopBar
import com.lunaru.controlfinanciero.ui.components.BadgeTone
import com.lunaru.controlfinanciero.ui.components.CollectAppEvents
import com.lunaru.controlfinanciero.ui.components.EmptyState
import com.lunaru.controlfinanciero.ui.components.StatusBadge
import com.lunaru.controlfinanciero.ui.components.ShimmerList
import com.lunaru.controlfinanciero.ui.components.AppToastHost
import com.lunaru.controlfinanciero.ui.components.rememberToastState
import com.lunaru.controlfinanciero.ui.theme.AppTheme
import com.lunaru.controlfinanciero.viewmodel.SaaSViewModel
import kotlinx.coroutines.launch
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HistorialScreen(
    viewModel: SaaSViewModel,
    modifier: Modifier = Modifier
) {
    val filteredList by viewModel.filteredTransactions.collectAsState()
    val isLoadingData by viewModel.isLoadingData.collectAsState()
    val employees by viewModel.empleados.collectAsState()
    val localConfig by viewModel.config.collectAsState()
    val isAdmin by viewModel.isAdmin.collectAsState()

    // Filters states connected to ViewModel
    val searchQuery by viewModel.searchQuery.collectAsState()
    val selectedType by viewModel.filterType.collectAsState()
    val selectedEmployee by viewModel.filterEmployee.collectAsState()
    val selectedPaymentMethod by viewModel.filterPaymentMethod.collectAsState()
    val selectedDate by viewModel.filterDate.collectAsState()
    val selectedMonth by viewModel.selectedMonth.collectAsState()

    // Theme values
    val cardBgColor = MaterialTheme.colorScheme.surface
    val bgColor = MaterialTheme.colorScheme.background
    val mainTextColor = MaterialTheme.colorScheme.onSurface
    val secondaryTextColor = MaterialTheme.colorScheme.onSurfaceVariant
    val borderColor = MaterialTheme.colorScheme.outlineVariant

    // Dropdown expansion states
    var typeExpanded by remember { mutableStateOf(value = false) }
    var employeeExpanded by remember { mutableStateOf(false) }
    var paymentExpanded by remember { mutableStateOf(false) }
    var showDatePicker by rememberSaveable { mutableStateOf(false) }
    var transactionToDelete by remember { mutableStateOf<Transaccion?>(null) }

    val toastState = rememberToastState()

    // Surface confirmed write results (success + error) from the ViewModel.
    CollectAppEvents(viewModel, toastState)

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

    Box(modifier = modifier.fillMaxSize()) {
    Scaffold(
        modifier = Modifier.fillMaxSize(),
        topBar = {
            AppTopBar(title = "Historial de Caja")
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(bgColor)
                .padding(innerPadding)
                .padding(horizontal = 16.dp)
        ) {
            Spacer(modifier = Modifier.height(10.dp))

            // 1. FREE-TEXT SEARCH BOX
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { viewModel.setSearchQuery(it) },
                placeholder = { Text("Buscar concepto o nota...", color = secondaryTextColor) },
                leadingIcon = { Icon(imageVector = Icons.Outlined.Search, contentDescription = "Buscar", tint = secondaryTextColor) },
                trailingIcon = {
                    if (searchQuery.isNotBlank()) {
                        IconButton(onClick = { viewModel.setSearchQuery("") }) {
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
                                    viewModel.setFilterType(t)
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
                                viewModel.setFilterEmployee("TODOS")
                                employeeExpanded = false
                            }
                        )
                        employees.forEach { emp ->
                            DropdownMenuItem(
                                text = { Text(emp.fullName(), color = mainTextColor) },
                                onClick = {
                                    viewModel.setFilterEmployee(emp.fullName())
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
                                    viewModel.setFilterPaymentMethod(p)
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
                            viewModel.setFilterDate(it)
                            showDatePicker = false
                        }
                    ) { showDatePicker = false }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .clickable { showDatePicker = true }
                        .background(
                            if (selectedDate != null) MaterialTheme.colorScheme.primaryContainer else cardBgColor,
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
                        onClick = { viewModel.clearHistoryFilters() },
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
                if (isLoadingData) {
                    ShimmerList(modifier = Modifier.weight(1f))
                } else {
                    EmptyState(
                        icon = Icons.Default.SearchOff,
                        message = "No se encontraron transacciones\ncon los filtros seleccionados.",
                        modifier = Modifier.weight(1f),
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
                        val pagos = Pagos.efectivos(trans)
                        val esDividido = pagos.size > 1

                        Card(
                            shape = RoundedCornerShape(24.dp),
                            colors = CardDefaults.cardColors(containerColor = cardBgColor),
                            border = BorderStroke(1.dp, borderColor),
                            modifier = Modifier
                                .fillMaxWidth()
                                .animateItem()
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
                                            text = trans.concepto.replaceFirstChar { it.uppercase() },
                                            style = AppTheme.typography.cardTitle,
                                            color = mainTextColor
                                        )

                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            modifier = Modifier.padding(top = 4.dp)
                                        ) {
                                            StatusBadge(
                                                text = if (isIngreso) "INGRESO" else "GASTO",
                                                tone = if (isIngreso) BadgeTone.Positive else BadgeTone.Negative,
                                            )

                                            Spacer(modifier = Modifier.width(6.dp))

                                            Text(
                                                text = if (esDividido) {
                                                    Pagos.resumenConMontos(trans) { formatCurrency.format(it) }
                                                } else {
                                                    Pagos.resumenCorto(trans)
                                                },
                                                style = AppTheme.typography.meta,
                                                color = secondaryTextColor,
                                                modifier = Modifier.weight(1f, fill = false),
                                            )
                                        }
                                    }

                                    Column(
                                        horizontalAlignment = Alignment.End,
                                        verticalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Surface(
                                            color = if (isIngreso) AppTheme.colors.positiveContainer else AppTheme.colors.negativeContainer,
                                            shape = RoundedCornerShape(10.dp)
                                        ) {
                                            Text(
                                                text = (if (isIngreso) "+" else "-") + formatCurrency.format(totalAmount),
                                                style = AppTheme.typography.amountSmall,
                                                color = if (isIngreso) AppTheme.colors.onPositiveContainer else AppTheme.colors.onNegativeContainer,
                                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                            )
                                        }

                                        // Admin review mode: transactions cannot be deleted.
                                        if (!isAdmin) {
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
                                }

                                if (trans.nota.isNotBlank()) {
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Text(
                                        text = "Nota: ${trans.nota}",
                                        style = AppTheme.typography.meta,
                                        color = secondaryTextColor,
                                        modifier = Modifier
                                            .background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(4.dp))
                                            .padding(6.dp)
                                    )
                                }

                                val dateFormatted = try {
                                    sdfDate.format(Date(trans.timestamp))
                                } catch (e: Exception) {
                                    ""
                                }

                                if (trans.empleado.isNotBlank() || dateFormatted.isNotBlank()) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(top = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                    ) {
                                        if (trans.empleado.isNotBlank()) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                modifier = Modifier.weight(1f, fill = false),
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Outlined.Person,
                                                    contentDescription = null,
                                                    tint = MaterialTheme.colorScheme.primary,
                                                    modifier = Modifier.size(13.dp),
                                                )
                                                Spacer(modifier = Modifier.width(4.dp))
                                                Text(
                                                    text = trans.empleado,
                                                    style = AppTheme.typography.meta,
                                                    color = MaterialTheme.colorScheme.primary,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                )
                                            }
                                        } else {
                                            Spacer(modifier = Modifier.weight(1f))
                                        }

                                        if (dateFormatted.isNotBlank()) {
                                            Spacer(modifier = Modifier.width(8.dp))
                                            Text(
                                                text = dateFormatted,
                                                fontSize = 10.sp,
                                                color = secondaryTextColor,
                                                maxLines = 1,
                                            )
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

    if (transactionToDelete != null) {
        ConfirmDeleteDialog(
            message = "¿Estás segura de que deseas eliminar esta transacción de ${formatCurrency.format(transactionToDelete!!.monto + transactionToDelete!!.extra)}?",
            onConfirm = {
                viewModel.deleteTransaction(transactionToDelete!!.id)
                transactionToDelete = null
            },
            onDismiss = { transactionToDelete = null }
        )
    }
}
