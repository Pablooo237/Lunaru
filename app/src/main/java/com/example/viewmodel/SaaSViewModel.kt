package com.example.viewmodel

import android.app.Application
import android.content.Context
import androidx.core.content.edit
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.*
import com.example.notification.NotificationScheduler
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.*

class SaaSViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = SaaSRepository()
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

    // Theme state ("LIGHT", "DARK", "SYSTEM")
    private val _themeMode = MutableStateFlow(themePrefs.getString("theme_mode", "SYSTEM") ?: "SYSTEM")
    val themeMode: StateFlow<String> = _themeMode.asStateFlow()

    // Auth forms & UI state
    val loginError = MutableStateFlow<String?>(null)
    val loginLoading = MutableStateFlow(value = false)

    // History filter states
    val searchQueries = MutableStateFlow("")
    val filterType = MutableStateFlow("TODOS") // "TODOS", "INGRESOS", "EGRESOS"
    val filterEmployee = MutableStateFlow("TODOS")
    val filterPaymentMethod = MutableStateFlow("TODOS")
    val filterDate = MutableStateFlow<String?>(null) // Format: "YYYY-MM-DD"

    // Selected month for Dashboard/History filtering ("yyyy-MM"). Starts on current month.
    private val _selectedMonth = MutableStateFlow(SimpleDateFormat("yyyy-MM", Locale.getDefault()).format(Date()))
    val selectedMonth: StateFlow<String> = _selectedMonth.asStateFlow()

    fun setSelectedMonth(month: String) {
        if (_selectedMonth.value != month) {
            _selectedMonth.value = month
            // Clear the day filter so data from another month cannot leak into this view
            filterDate.value = null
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
        loginLoading.value = true
        loginError.value = null
        repository.firebaseLogin(
            email,
            pass,
            onSuccess = {
                loginLoading.value = false
                onSuccess()
            },
        ) { err ->
            loginLoading.value = false
            loginError.value = err
        }
    }

    fun logout() {
        repository.logout()
        // Reset view filters so the next session doesn't inherit the previous one
        setSelectedMonth(SimpleDateFormat("yyyy-MM", Locale.getDefault()).format(Date()))
        filterDate.value = null
        searchQueries.value = ""
        filterType.value = "TODOS"
        filterEmployee.value = "TODOS"
        filterPaymentMethod.value = "TODOS"
    }

    fun refreshLicenseManually() {
        repository.forceRefreshLicense()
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
        repository.addTransaccion(trans)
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
        repository.addTransaccion(trans)
    }

    fun deleteTransaction(id: String) {
        repository.deleteTransaccion(id)
    }

    // --- CLIENTE ACTIONS ---
    fun saveCliente(nombre: String, apellido: String, celular: String, onAlreadyExists: (() -> Unit)? = null, onSuccess: (() -> Unit)? = null) {
        val normalizedName = nombre.trim()
        val normalizedLastName = apellido.trim()
        val normalizedCell = celular.trim().replace(" ", "").replace("-", "")

        val exists = clientes.value.any {
            (it.nombre.equals(normalizedName, ignoreCase = true)) &&
            (it.apellido.equals(normalizedLastName, ignoreCase = true)) &&
            (it.celular.replace(" ", "").replace("-", "") == normalizedCell)
        }

        if (exists) {
            onAlreadyExists?.invoke()
            return
        }

        val cli = Cliente(nombre = normalizedName, apellido = normalizedLastName, celular = normalizedCell)
        repository.addCliente(cli)
        onSuccess?.invoke()
    }

    fun updateCliente(cliente: Cliente) {
        repository.updateCliente(cliente)
    }

    fun deleteCliente(clienteId: String) {
        repository.deleteCliente(clienteId)
    }

    // --- CITAS ACTIONS & SCHEDULING ---
    fun saveCita(cliente: Cliente?, clienteNombreManual: String, clienteCelularManual: String, servicio: String, empleado: Empleado?, fecha: String, hora: String, duracion: Int) {
        val cNombre = cliente?.fullName() ?: clienteNombreManual
        val cCelular = cliente?.celular ?: clienteCelularManual
        val cId = cliente?.id ?: ""

        // Create the client locally if registered inline
        if ((cliente == null) && (clienteNombreManual.isNotBlank())) {
            val names = clienteNombreManual.split(" ")
            val firstName = names.getOrNull(0) ?: clienteNombreManual
            val lastName = if (names.size > 1) names.subList(1, names.size).joinToString(" ") else ""
            saveCliente(firstName, lastName, clienteCelularManual)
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

        repository.addCita(
            cita,
            onComplete = { scheduledId ->
                cita.id = scheduledId
                // Schedule the background push notification via WorkManager
                NotificationScheduler.scheduleNotification(getApplication(), cita, config.value)
            },
        )
    }

    fun updateCita(cita: Cita) {
        repository.updateCita(cita)
        // Reschedule
        NotificationScheduler.scheduleNotification(getApplication(), cita, config.value)
    }

    fun deleteCita(citaId: String) {
        repository.deleteCita(citaId)
        NotificationScheduler.cancelNotification(getApplication(), citaId)
    }

    // --- EMPLEADO ACTIONS ---
    fun saveEmpleado(nombre: String, apellido: String, comision: Double, activa: Boolean, color: String = "#FF2563EB") {
        val emp = Empleado(nombre = nombre, apellido = apellido, comision = comision, activa = activa, color = color)
        repository.addEmpleado(emp)
    }

    fun updateEmpleado(empleado: Empleado) {
        repository.updateEmpleado(empleado)
    }

    fun deleteEmpleado(empleadoId: String) {
        repository.deleteEmpleado(empleadoId)
    }

    // --- SERVICIO ACTIONS ---
    fun saveServicio(nombre: String, precio: Double, descripcion: String, esExtra: Boolean = false) {
        val serv = Servicio(nombre = nombre, precio = precio, descripcion = descripcion, esExtra = esExtra)
        repository.addServicio(serv)
    }

    fun updateServicio(servicio: Servicio) {
        repository.updateServicio(servicio)
    }

    fun deleteServicio(servicioId: String) {
        repository.deleteServicio(servicioId)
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
        repository.updateConfig(currentCfg)

        // Reschedule upcoming appointments notifications with the new config parameters
        viewModelScope.launch {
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

    // 1. Balance General (Monthly aggregates)
    val monthlyBalance = combine(transacciones, selectedMonth) { transList, currentMonthStr ->
        var totalIngresos = 0.0
        var totalEgresos = 0.0

        transList.forEach { trans ->
            val transMonthStr = try {
                SimpleDateFormat("yyyy-MM", Locale.getDefault()).format(Date(trans.timestamp))
            } catch (_: Exception) {
                ""
            }

            if (transMonthStr == currentMonthStr) {
                if (trans.tipo == "INGRESOS") {
                    totalIngresos += (trans.monto + trans.extra)
                } else {
                    totalEgresos += trans.monto
                }
            }
        }

        Triple(totalIngresos, totalEgresos, totalIngresos - totalEgresos)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), Triple(0.0, 0.0, 0.0))

    // 2. Breakdown by Payment Method (Filtered by selected month)
    val paymentMethodBreakdown = combine(transacciones, selectedMonth) { transList, currentMonthStr ->
        val monthlyTrans = transList.filter {
            try {
                SimpleDateFormat("yyyy-MM", Locale.getDefault()).format(Date(it.timestamp)) == currentMonthStr
            } catch (_: Exception) { false }
        }

        val breakdown = mutableMapOf<String, Double>()
        monthlyTrans.forEach { trans ->
            val met = trans.metodoPago.ifBlank { "No especificado" }
            val amount = if (trans.tipo == "INGRESOS") {
                trans.monto + trans.extra
            } else {
                -trans.monto
            }
            breakdown[met] = (breakdown[met] ?: 0.0) + amount
        }
        breakdown.entries.asSequence()
            .map { it.key to it.value }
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
            val generated = monthlyTrans.asSequence()
                .filter { (it.tipo == "INGRESOS") && (it.empleado == empName) }
                .sumOf { it.monto + it.extra }

            // Earned commissions (based on commission % on total generated: base service + extra)
            val earned = monthlyTrans.asSequence()
                .filter { (it.tipo == "INGRESOS") && (it.empleado == empName) }
                .sumOf { (it.monto + it.extra) * (emp.comision / 100.0) }

            // Expenses associated to this employee under category "Personal"
            val paid = monthlyTrans.asSequence()
                .filter { it.tipo == "EGRESOS" && it.categoria == "Personal" && it.empleado == empName }
                .sumOf { it.monto }

            val pending = earned - paid

            EmployeeCommissionInfo(
                empleado = emp,
                totalGenerado = generated,
                comisionPorcentaje = emp.comision,
                comisionGanada = earned,
                comisionPagada = paid,
                pendientePago = pending
            )
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // --- FILTERED TRANSACTIONS HISTORY ---
    val filteredTransactions = combine(
        listOf(transacciones, searchQueries, filterType, filterEmployee, filterPaymentMethod, filterDate, selectedMonth)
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
