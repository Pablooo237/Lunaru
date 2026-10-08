package com.lunaru.controlfinanciero.viewmodel

import android.app.Application
import android.content.Context
import androidx.core.content.edit
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.lunaru.controlfinanciero.ControlFinancieroApp
import com.lunaru.controlfinanciero.data.*
import com.lunaru.controlfinanciero.notification.NotificationScheduler
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.*
class SaaSViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = (application as ControlFinancieroApp).container.repository
    private val themePrefs = application.getSharedPreferences("app_theme_prefs", Context.MODE_PRIVATE)

    // Expose flows from Repository
    val currentUserId = repository.currentUserId
    val negocioInfo = repository.negocioInfo
    val clientes = repository.clientes
    val citas = repository.citas
    val transacciones = repository.transacciones
    val empleados = repository.empleados
    val servicios = repository.servicios
    val config = repository.config
    val initError = repository.initError
    val syncError = repository.syncError
    val isLoadingData = repository.isLoadingData

    // UI events (snackbars): emitted only after a write is confirmed by Firestore.
    private val _events = MutableSharedFlow<AppEvent>(extraBufferCapacity = 8)
    val events: SharedFlow<AppEvent> = _events.asSharedFlow()

    private fun launchOp(successMessage: String? = null, block: suspend () -> Unit) {
        viewModelScope.launch {
            try {
                block()
                if (successMessage != null) {
                    _events.emit(AppEvent.Success(successMessage))
                }
            } catch (e: Exception) {
                _events.emit(
                    AppEvent.Error(e.localizedMessage ?: "No se pudo guardar. Revisá tu conexión.")
                )
            }
        }
    }

    fun retrySync() {
        repository.retrySync()
    }

    // Theme state ("LIGHT", "DARK", "SYSTEM")
    private val _themeMode = MutableStateFlow(themePrefs.getString("theme_mode", "SYSTEM") ?: "SYSTEM")
    val themeMode: StateFlow<String> = _themeMode.asStateFlow()

    // Auth forms & UI state (private mutables exposed as read-only flows)
    private val _loginError = MutableStateFlow<String?>(null)
    val loginError: StateFlow<String?> = _loginError.asStateFlow()
    private val _loginLoading = MutableStateFlow(value = false)
    val loginLoading: StateFlow<Boolean> = _loginLoading.asStateFlow()

    // History filter states
    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()
    private val _filterType = MutableStateFlow("TODOS") // "TODOS", "INGRESOS", "EGRESOS"
    val filterType: StateFlow<String> = _filterType.asStateFlow()
    private val _filterEmployee = MutableStateFlow("TODOS")
    val filterEmployee: StateFlow<String> = _filterEmployee.asStateFlow()
    private val _filterPaymentMethod = MutableStateFlow("TODOS")
    val filterPaymentMethod: StateFlow<String> = _filterPaymentMethod.asStateFlow()
    private val _filterDate = MutableStateFlow<String?>(null) // Format: "YYYY-MM-DD"
    val filterDate: StateFlow<String?> = _filterDate.asStateFlow()

    fun setLoginError(message: String?) {
        _loginError.value = message
    }

    fun setSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun setFilterType(type: String) {
        _filterType.value = type
    }

    fun setFilterEmployee(employee: String) {
        _filterEmployee.value = employee
    }

    fun setFilterPaymentMethod(method: String) {
        _filterPaymentMethod.value = method
    }

    fun setFilterDate(date: String?) {
        _filterDate.value = date
    }

    fun clearHistoryFilters() {
        _filterType.value = "TODOS"
        _filterEmployee.value = "TODOS"
        _filterPaymentMethod.value = "TODOS"
        _filterDate.value = null
        _searchQuery.value = ""
    }

    // Selected month for Dashboard/History filtering ("yyyy-MM"). Starts on current month.
    private val _selectedMonth = MutableStateFlow(SimpleDateFormat("yyyy-MM", Locale.getDefault()).format(Date()))
    val selectedMonth: StateFlow<String> = _selectedMonth.asStateFlow()

    fun setSelectedMonth(month: String) {
        if (_selectedMonth.value != month) {
            _selectedMonth.value = month
            // Clear the day filter so data from another month cannot leak into this view
            setFilterDate(null)
        }
    }

    // Display label for a "yyyy-MM" month, e.g. "Octubre 2026"
    fun monthLabel(monthStr: String): String = try {
        val parsed = SimpleDateFormat("yyyy-MM", Locale.getDefault()).parse(monthStr)
        if (parsed != null) {
            SimpleDateFormat("MMMM yyyy", Locale("es", "ES")).format(parsed).replaceFirstChar { it.uppercase() }
        } else {
            monthStr
        }
    } catch (_: Exception) {
        monthStr
    }

    // Licensing state (fail-closed: LOADING until the license document is confirmed)
    private val _licenseState = MutableStateFlow(value = LicenseState.LOADING)
    val licenseState: StateFlow<LicenseState> = _licenseState.asStateFlow()

    // Deep Link / Notification Navigation
    private val _navigateToTab = MutableStateFlow<Int?>(null)
    val navigateToTab: StateFlow<Int?> = _navigateToTab.asStateFlow()

    fun setNavigateToTab(tab: Int?) {
        _navigateToTab.value = tab
    }

    init {
        // Collect license info in real-time. Fail-closed: stay LOADING until confirmed.
        viewModelScope.launch {
            negocioInfo.collect { negocio ->
                if (negocio != null) {
                    val isSuspended = negocio.estadoLicencia == "SUSPENDIDO"
                    val isExpired = (negocio.fechaVencimiento.time > 0) && (System.currentTimeMillis() > negocio.fechaVencimiento.time)
                    _licenseState.value = if (isSuspended || isExpired) LicenseState.LOCKED else LicenseState.ACTIVE
                } else {
                    _licenseState.value = LicenseState.LOADING
                }
            }
        }
    }

    override fun onCleared() {
        repository.close()
        super.onCleared()
    }

    // --- THEME MANAGEMENT ---
    fun setThemeMode(mode: String) {
        themePrefs.edit { putString("theme_mode", mode) }
        _themeMode.value = mode
    }

    // --- AUTHENTICATION ACTIONS ---
    fun login(email: String, pass: String, onSuccess: () -> Unit) {
        _loginLoading.value = true
        _loginError.value = null
        repository.firebaseLogin(
            email,
            pass,
            onSuccess = {
                _loginLoading.value = false
                onSuccess()
            },
        ) { err ->
            _loginLoading.value = false
            _loginError.value = err
        }
    }

    fun logout() {
        repository.logout()
        // Reset view filters so the next session doesn't inherit the previous one
        setSelectedMonth(SimpleDateFormat("yyyy-MM", Locale.getDefault()).format(Date()))
        clearHistoryFilters()
    }

    fun refreshLicenseManually() {
        viewModelScope.launch {
            try {
                repository.forceRefreshLicense()
            } catch (e: Exception) {
                _events.emit(AppEvent.Error("No se pudo actualizar la licencia."))
            }
        }
    }

    // --- PHONE NORMALIZATION (Ecuador) ---
    // Returns the normalized phone with country code, "" for blank input, or null if invalid.
    fun normalizeEcuadorPhone(raw: String): String? {
        val digits = raw.filter { it.isDigit() }
        return when {
            digits.isEmpty() -> ""
            digits.startsWith("593") && digits.length == 12 -> "+$digits"
            digits.startsWith("0") && digits.length == 10 -> "+593" + digits.drop(1)
            digits.length == 9 -> "+593$digits"
            digits.length >= 8 -> "+$digits"
            else -> null
        }
    }

    // --- TRANSACTION ACTIONS ---
    fun saveIncome(servicio: String, extra: Double, empleado: String, metodoPago: String, nota: String, montoBase: Double, timestamp: Long = 0L) {
        val trans = Transaccion(
            tipo = "INGRESOS",
            concepto = "Servicio: $servicio",
            categoria = "Servicio",
            monto = montoBase,
            extra = extra,
            empleado = empleado,
            metodoPago = metodoPago,
            nota = nota,
            timestamp = timestamp,
        )
        launchOp("Ingreso registrado con éxito") {
            repository.addTransaccion(trans)
        }
    }

    fun saveExpense(concepto: String, categoria: String, empleado: String, monto: Double, metodoPago: String, nota: String, timestamp: Long = 0L) {
        val trans = Transaccion(
            tipo = "EGRESOS",
            concepto = concepto,
            categoria = categoria,
            monto = monto,
            extra = 0.0,
            empleado = if (categoria == "Personal") empleado else "",
            metodoPago = metodoPago,
            nota = nota,
            timestamp = timestamp,
        )
        launchOp("Egreso registrado con éxito") {
            repository.addTransaccion(trans)
        }
    }

    fun deleteTransaction(id: String) {
        launchOp("Transacción eliminada") {
            repository.deleteTransaccion(id)
        }
    }

    // --- CLIENTE ACTIONS ---
    fun saveCliente(nombre: String, apellido: String, celular: String, onAlreadyExists: (() -> Unit)? = null, onSuccess: (() -> Unit)? = null) {
        val normalizedName = nombre.trim()
        val normalizedLastName = apellido.trim()

        if (normalizedName.isBlank()) {
            viewModelScope.launch { _events.emit(AppEvent.Error("El nombre es obligatorio.")) }
            return
        }

        val normalizedCell = when (val n = normalizeEcuadorPhone(celular)) {
            null -> {
                viewModelScope.launch { _events.emit(AppEvent.Error("Número de celular inválido.")) }
                return
            }
            else -> n
        }

        val exists = clientes.value.any {
            (it.nombre.equals(normalizedName, ignoreCase = true)) &&
            (it.apellido.equals(normalizedLastName, ignoreCase = true)) &&
            (it.celular.replace(" ", "").replace("-", "") == normalizedCell)
        }

        if (exists) {
            onAlreadyExists?.invoke()
            viewModelScope.launch { _events.emit(AppEvent.Error("Esa clienta ya está registrada.")) }
            return
        }

        val cli = Cliente(nombre = normalizedName, apellido = normalizedLastName, celular = normalizedCell)
        launchOp("Cliente guardado") {
            repository.addCliente(cli)
            onSuccess?.invoke()
        }
    }

    fun updateCliente(cliente: Cliente) {
        launchOp("Cliente actualizado") {
            repository.updateCliente(cliente)
        }
    }

    fun deleteCliente(clienteId: String) {
        launchOp("Cliente eliminado") {
            repository.deleteCliente(clienteId)
        }
    }

    // --- CITAS ACTIONS & SCHEDULING ---
    fun saveCita(cliente: Cliente?, clienteNombreManual: String, clienteCelularManual: String, servicio: String, empleado: Empleado?, fecha: String, hora: String, duracion: Int) {
        val cNombre = cliente?.fullName() ?: clienteNombreManual
        val normalizedManualCell = normalizeEcuadorPhone(clienteCelularManual)
        val cCelular = cliente?.celular ?: (normalizedManualCell ?: "")
        val cId = cliente?.id ?: ""

        launchOp("Cita agendada con éxito") {
            // Create the client inline if registered together with the appointment
            // (only when the phone number is valid; avoids junk clients like "+593").
            if ((cliente == null) && clienteNombreManual.isNotBlank() && !normalizedManualCell.isNullOrBlank()) {
                val names = clienteNombreManual.split(" ")
                val firstName = names.getOrNull(0) ?: clienteNombreManual
                val lastName = if (names.size > 1) names.subList(1, names.size).joinToString(" ") else ""
                repository.addCliente(Cliente(nombre = firstName, apellido = lastName, celular = normalizedManualCell))
            }

            val cita = Cita(
                clienteId = cId,
                clienteNombre = cNombre,
                clienteCelular = cCelular,
                servicio = servicio,
                empleadoId = empleado?.id ?: "",
                empleadoNombre = empleado?.fullName() ?: "",
                fecha = fecha,
                hora = hora,
                duracion = duracion,
            )

            repository.addCita(cita)
            // Schedule the local reminder only after the write is confirmed.
            NotificationScheduler.scheduleNotification(getApplication(), cita, config.value)
        }
    }

    fun updateCita(cita: Cita) {
        launchOp("Cita actualizada con éxito") {
            repository.updateCita(cita)
            NotificationScheduler.scheduleNotification(getApplication(), cita, config.value)
        }
    }

    fun deleteCita(citaId: String) {
        launchOp("Cita eliminada") {
            repository.deleteCita(citaId)
            NotificationScheduler.cancelNotification(getApplication(), citaId)
        }
    }

    // --- EMPLEADO ACTIONS ---
    fun saveEmpleado(nombre: String, apellido: String, comision: Double, activa: Boolean, color: String = "#FF2563EB") {
        val emp = Empleado(nombre = nombre, apellido = apellido, comision = comision, activa = activa, color = color)
        launchOp("Empleado guardado") {
            repository.addEmpleado(emp)
        }
    }

    fun updateEmpleado(empleado: Empleado) {
        launchOp("Empleado actualizado") {
            repository.updateEmpleado(empleado)
        }
    }

    fun deleteEmpleado(empleadoId: String) {
        launchOp("Empleado eliminado") {
            repository.deleteEmpleado(empleadoId)
        }
    }

    // --- SERVICIO ACTIONS ---
    fun saveServicio(nombre: String, precio: Double, descripcion: String, esExtra: Boolean = false) {
        val serv = Servicio(nombre = nombre, precio = precio, descripcion = descripcion, esExtra = esExtra)
        launchOp("Servicio guardado") {
            repository.addServicio(serv)
        }
    }

    fun updateServicio(servicio: Servicio) {
        launchOp("Servicio actualizado") {
            repository.updateServicio(servicio)
        }
    }

    fun deleteServicio(servicioId: String) {
        launchOp("Servicio eliminado") {
            repository.deleteServicio(servicioId)
        }
    }

    // --- CONFIG ACTIONS ---
    fun saveConfig(corteHour: Int, nightNotifyHour: Int, hoursAhead: Int, template: String, paymentMethods: List<String>, expenseCategories: List<String>) {
        val currentCfg = config.value.copy(
            corteHour = corteHour,
            nightNotifyHour = nightNotifyHour,
            hoursAhead = hoursAhead,
            whatsappTemplate = template,
            paymentMethods = paymentMethods,
            expenseCategories = expenseCategories
        )
        launchOp("Configuración guardada") {
            repository.updateConfig(currentCfg)

            // Reschedule upcoming appointments notifications with the new config parameters
            val todayStr = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(Date())
            // Only reschedule if appointment is today or in the future
            citas.value
                .filter { it.fecha >= todayStr }
                .forEach { cita ->
                    NotificationScheduler.scheduleNotification(getApplication(), cita, currentCfg)
                }
        }
    }

    // --- CALCULATED DASHBOARD METRICS ---

    // 0. Months available in the selector: current month + past months with transactions (no future months)
    val availableMonths: StateFlow<List<String>> = transacciones.map { transList ->
        val sdf = SimpleDateFormat("yyyy-MM", Locale.getDefault())
        val currentMonth = sdf.format(Date())
        transList.mapNotNull { trans ->
            try {
                sdf.format(Date(trans.timestamp))
            } catch (_: Exception) {
                null
            }
        }.plus(currentMonth)
            .distinct()
            .filter { it <= currentMonth }
            .sortedDescending()
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // 1. Balance General (Monthly aggregates, computed in cents)
    val monthlyBalance = combine(transacciones, selectedMonth) { transList, currentMonthStr ->
        var ingresosCents = 0L
        var egresosCents = 0L

        transList.forEach { trans ->
            val transMonthStr = try {
                SimpleDateFormat("yyyy-MM", Locale.getDefault()).format(Date(trans.timestamp))
            } catch (_: Exception) {
                ""
            }

            if (transMonthStr == currentMonthStr) {
                if (trans.tipo == "INGRESOS") {
                    ingresosCents += Money.incomeCents(trans)
                } else {
                    egresosCents += Money.expenseCents(trans)
                }
            }
        }

        val totalIngresos = Money.fromCents(ingresosCents)
        val totalEgresos = Money.fromCents(egresosCents)
        Triple(totalIngresos, totalEgresos, totalIngresos - totalEgresos)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), Triple(0.0, 0.0, 0.0))

    // 2. Breakdown by Payment Method (Filtered by selected month)
    val paymentMethodBreakdown = combine(transacciones, selectedMonth) { transList, currentMonthStr ->
        val monthlyTrans = transList.filter {
            try {
                SimpleDateFormat("yyyy-MM", Locale.getDefault()).format(Date(it.timestamp)) == currentMonthStr
            } catch (_: Exception) { false }
        }

        val breakdown = mutableMapOf<String, Long>()
        monthlyTrans.forEach { trans ->
            val met = trans.metodoPago.ifBlank { "No especificado" }
            val amountCents = if (trans.tipo == "INGRESOS") {
                Money.incomeCents(trans)
            } else {
                -Money.expenseCents(trans)
            }
            breakdown[met] = (breakdown[met] ?: 0L) + amountCents
        }
        breakdown.entries.asSequence()
            .map { it.key to Money.fromCents(it.value) }
            .sortedByDescending { it.second }
            .toList()
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // 3. Employee Commission Summary (Filtered by selected month)
    // - Commission earned: base service monto * commission%
    // - Paid commissions: expenses associated with employee where category = "Personal"
    // - Net pending: Commission earned - Paid commission
    val employeeCommissions = combine(transacciones, empleados, selectedMonth) { transList, empList, currentMonthStr ->
        val monthlyTrans = transList.filter {
            try {
                SimpleDateFormat("yyyy-MM", Locale.getDefault()).format(Date(it.timestamp)) == currentMonthStr
            } catch (_: Exception) { false }
        }

        empList.map { emp ->
            val empName = emp.fullName()
            
            // Total generated from service sales
            val generatedCents = monthlyTrans.asSequence()
                .filter { (it.tipo == "INGRESOS") && (it.empleado == empName) }
                .sumOf { Money.incomeCents(it) }

            // Earned commissions (based on commission % on total generated: base service + extra)
            val earnedCents = monthlyTrans.asSequence()
                .filter { (it.tipo == "INGRESOS") && (it.empleado == empName) }
                .sumOf { Money.commissionCents(Money.incomeCents(it), emp.comision) }

            // Expenses associated to this employee under category "Personal"
            val paidCents = monthlyTrans.asSequence()
                .filter { it.tipo == "EGRESOS" && it.categoria == "Personal" && it.empleado == empName }
                .sumOf { Money.expenseCents(it) }

            EmployeeCommissionInfo(
                empleado = emp,
                totalGenerado = Money.fromCents(generatedCents),
                comisionPorcentaje = emp.comision,
                comisionGanada = Money.fromCents(earnedCents),
                comisionPagada = Money.fromCents(paidCents),
                pendientePago = Money.fromCents(earnedCents - paidCents)
            )
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // --- FILTERED TRANSACTIONS HISTORY ---
    val filteredTransactions = combine(
        listOf(transacciones, searchQuery, filterType, filterEmployee, filterPaymentMethod, filterDate, selectedMonth)
    ) { array ->
        @Suppress("UNCHECKED_CAST")
        val list = array[0] as List<Transaccion>
        val query = array[1] as String
        val type = array[2] as String
        val emp = array[3] as String
        val payment = array[4] as String
        val date = array[5] as String?
        val month = array[6] as String

        val sdfMonth = SimpleDateFormat("yyyy-MM", Locale.getDefault())
        val sdfDay = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault())

        list.asSequence().filter { trans ->
            // Search match (concepto or nota)
            val matchesQuery = query.isBlank() ||
                    trans.concepto.contains(query, ignoreCase = true) ||
                    trans.nota.contains(query, ignoreCase = true)

            // Type match
            val matchesType = type == "TODOS" || trans.tipo == type

            // Employee match
            val matchesEmployee = emp == "TODOS" || trans.empleado == emp

            // Payment match
            val matchesPayment = payment == "TODOS" || trans.metodoPago == payment

            // Date or Month match
            val matchesDateOrMonth = if (date != null) {
                // If a specific date is selected, match that day
                try {
                    val transDateStr = sdfDay.format(Date(trans.timestamp))
                    transDateStr == date
                } catch (_: Exception) {
                    false
                }
            } else {
                // Default behavior: Only show transactions from the selected month
                try {
                    val transMonthStr = sdfMonth.format(Date(trans.timestamp))
                    transMonthStr == month
                } catch (_: Exception) {
                    false
                }
            }

            matchesQuery && matchesType && matchesEmployee && matchesPayment && matchesDateOrMonth
        }.sortedByDescending { trans -> trans.timestamp }.toList()
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
}

data class EmployeeCommissionInfo(
    val empleado: Empleado,
    val totalGenerado: Double,
    val comisionPorcentaje: Double,
    val comisionGanada: Double,
    val comisionPagada: Double,
    val pendientePago: Double
)

enum class LicenseState {
    LOADING,
    ACTIVE,
    LOCKED,
}

// Emitted by the ViewModel after a write is confirmed (Success) or fails (Error).
sealed interface AppEvent {
    data class Success(val message: String) : AppEvent
    data class Error(val message: String) : AppEvent
}
