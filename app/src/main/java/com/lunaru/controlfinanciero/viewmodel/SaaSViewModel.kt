package com.lunaru.controlfinanciero.viewmodel

import android.app.Application
import android.content.Context
import androidx.core.content.edit
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.lunaru.controlfinanciero.ControlFinancieroApp
import com.lunaru.controlfinanciero.data.*
import com.lunaru.controlfinanciero.notification.NotificationScheduler
import com.lunaru.controlfinanciero.ui.theme.AppAccent
import com.lunaru.controlfinanciero.util.Phone
import com.lunaru.controlfinanciero.widget.updateCitasWidget
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.*
class SaaSViewModel(application: Application) : AndroidViewModel(application) {

    private val container = (application as ControlFinancieroApp).container
    private val repository = container.repository
    private val startupCache = container.startupCache
    private val themePrefs = application.getSharedPreferences("app_theme_prefs", Context.MODE_PRIVATE)

    // Expose flows from Repository
    val currentUserId = repository.currentUserId
    val negocioInfo = repository.negocioInfo
    val clientes = repository.clientes
    val citas = repository.citas
    val transacciones = repository.transacciones
    val cierres = repository.cierres
    val aperturas = repository.aperturas
    val empleados = repository.empleados
    val servicios = repository.servicios
    val config = repository.config
    val initError = repository.initError
    val syncError = repository.syncError
    val isLoadingData = repository.isLoadingData

    // Admin review mode: business selector + read-only access to tenants.
    val adminCheckState = repository.adminCheckState
    val isAdmin = repository.isAdmin
    val activeNegocioId = repository.activeNegocioId
    val adminNegocios = repository.adminNegocios
    val adminNegociosLoading = repository.adminNegociosLoading
    val adminNegociosError = repository.adminNegociosError

    // UI events (snackbars): emitted only after a write is confirmed by Firestore.
    private val _events = MutableSharedFlow<AppEvent>(extraBufferCapacity = 8)
    val events: SharedFlow<AppEvent> = _events.asSharedFlow()

    // Cita recién creada para ofrecer copiar los datos y abrir WhatsApp.
    private val _appointmentCopyEvents = MutableSharedFlow<Cita>(extraBufferCapacity = 1)
    val appointmentCopyEvents: SharedFlow<Cita> = _appointmentCopyEvents.asSharedFlow()

    private fun launchOp(successMessage: String? = null, block: suspend () -> Unit) {
        // Admin review mode never mutates tenant data (defense in depth: Firestore
        // rules already reject admin writes).
        if (isAdmin.value) {
            viewModelScope.launch {
                _events.emit(AppEvent.Error("Modo revisión: solo lectura."))
            }
            return
        }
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

    // Acento visual del negocio (se sincroniza vía SaaSConfig.themeAccent).
    // Si el repositorio ya resolvió el negocio activo, arrancamos con su acento
    // cacheado para no mostrar primero el color de otro negocio.
    private val _accentKey = MutableStateFlow(
        repository.activeNegocioId.value
            ?.let { startupCache.accent(it) }
            ?: startupCache.lastAccent(),
    )
    val accentKey: StateFlow<String> = _accentKey.asStateFlow()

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

    // Licensed state (fail-closed: LOADING until the license document is confirmed).
    // Si el repositorio ya tiene una licencia cacheada, arrancamos ACTIVE/LOCKED
    // sin esperar el primer snapshot y evitamos el parpadeo del spinner.
    private val _licenseState = MutableStateFlow(resolveLicenseState(repository.negocioInfo.value))
    val licenseState: StateFlow<LicenseState> = _licenseState.asStateFlow()

    // --- CAJA (arqueo y cierres) ---
    private val _cajaFecha = MutableStateFlow(DayKey.current())
    val cajaFecha: StateFlow<String> = _cajaFecha.asStateFlow()

    private val _cajaVista = MutableStateFlow(CajaVista.DIA)
    val cajaVista: StateFlow<CajaVista> = _cajaVista.asStateFlow()

    fun setCajaFecha(fecha: String) {
        if (fecha.isNotBlank()) _cajaFecha.value = fecha
    }

    fun setCajaVista(vista: CajaVista) {
        _cajaVista.value = vista
    }

    fun irAHoyCaja() {
        _cajaFecha.value = DayKey.current()
    }

    fun moverCaja(dias: Long) {
        _cajaFecha.value = when (_cajaVista.value) {
            CajaVista.DIA -> DayKey.plusDays(_cajaFecha.value, dias.toInt())
            CajaVista.SEMANA -> DayKey.plusDays(_cajaFecha.value, (dias * 7).toInt())
            CajaVista.MES -> DayKey.plusMonths(_cajaFecha.value, dias.toInt())
        }
    }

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
                _licenseState.value = resolveLicenseState(negocio)
            }
        }

        // El widget necesita saber cuándo cambió el negocio activo (por ejemplo,
        // al terminar el login de una dueña o al elegir otro negocio como admin).
        viewModelScope.launch {
            var previousNegocioId: String? = null
            activeNegocioId.collect { negocioId ->
                if (negocioId != previousNegocioId) {
                    previousNegocioId = negocioId
                    // También se refresca al cerrar sesión (null) para que el
                    // widget no siga mostrando la agenda anterior.
                    updateCitasWidget(getApplication())
                }
            }
        }

        // Programa recordatorios locales para todas las citas futuras, incluso
        // las creadas desde otro dispositivo. AlarmManager reemplaza al
        // WorkManager diferido para que no dependa de abrir la app.
        viewModelScope.launch {
            combine(
                citas,
                config,
                repository.configLoaded,
                repository.citasLoaded,
            ) { list, cfg, configLoaded, citasLoaded ->
                Triple(list, cfg, configLoaded && citasLoaded)
            }.collect { (list, cfg, ready) ->
                if (!ready || isAdmin.value) return@collect
                val today = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(Date())
                val futureCitas = list.filter { it.fecha >= today }
                futureCitas.forEach { cita ->
                    NotificationScheduler.scheduleNotification(getApplication(), cita, cfg)
                }
                NotificationScheduler.retainOnly(
                    getApplication(),
                    futureCitas.map { it.id }.toSet(),
                )
            }
        }

        // Keep the accent in sync with the business config. While the config is
        // still loading we use the local cache so the first frame already has
        // the right color instead of flashing the emerald default.
        viewModelScope.launch {
            combine(activeNegocioId, repository.configLoaded, config) { id, loaded, cfg ->
                Triple(id, loaded, cfg)
            }.collect { (id, loaded, cfg) ->
                when {
                    id == null -> _accentKey.value = startupCache.lastAccent()
                    !loaded -> {
                        _accentKey.value = startupCache.accent(id) ?: AppAccent.default.key
                    }
                    else -> {
                        val key = AppAccent.fromKey(cfg.themeAccent).key
                        val changed = _accentKey.value != key
                        _accentKey.value = key
                        startupCache.saveAccent(id, key)
                        if (changed) {
                            updateCitasWidget(getApplication())
                        }
                    }
                }
            }
        }
    }

    // NOTE: `repository` is Application-scoped (AppContainer), not owned by this
    // ViewModel. It must keep its auth + snapshot listeners alive for the whole
    // process; closing it here left the UI frozen (e.g. a newly added client never
    // showed up) until the process was restarted. Do not call repository.close().

    // --- THEME MANAGEMENT ---
    fun setThemeMode(mode: String) {
        themePrefs.edit { putString("theme_mode", mode) }
        _themeMode.value = mode
    }

    /**
     * Cambia el acento del negocio. Se aplica de inmediato en este teléfono y
     * se guarda en la configuración compartida para que las demás personas del
     * negocio lo reciban en tiempo real.
     */
    fun setThemeAccent(accentKey: String) {
        if (isAdmin.value) {
            viewModelScope.launch { _events.emit(AppEvent.Error("Modo revisión: solo lectura.")) }
            return
        }
        if (!repository.configLoaded.value) {
            viewModelScope.launch { _events.emit(AppEvent.Error("Esperá a que cargue la configuración.")) }
            return
        }
        val key = AppAccent.fromKey(accentKey).key
        val negocioId = activeNegocioId.value
        if (negocioId == null) {
            _accentKey.value = key
            startupCache.saveLastAccent(key)
            return
        }
        val previous = _accentKey.value
        if (previous == key) return
        _accentKey.value = key
        startupCache.saveAccent(negocioId, key)
        viewModelScope.launch {
            try {
                repository.updateThemeAccent(key)
                updateCitasWidget(getApplication())
            } catch (e: Exception) {
                _accentKey.value = previous
                startupCache.saveAccent(negocioId, previous)
                _events.emit(AppEvent.Error(e.localizedMessage ?: "No se pudo guardar el tema."))
            }
        }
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
                viewModelScope.launch { updateCitasWidget(getApplication()) }
            },
        ) { err ->
            _loginLoading.value = false
            _loginError.value = err
        }
    }

    fun logout() {
        NotificationScheduler.cancelAll(getApplication())
        repository.logout()
        // Reset view filters so the next session doesn't inherit the previous one
        resetSessionFilters()
        viewModelScope.launch { updateCitasWidget(getApplication()) }
    }

    // --- ADMIN BUSINESS SELECTION ---
    fun selectNegocio(negocioId: String) {
        NotificationScheduler.cancelAll(getApplication())
        repository.selectNegocio(negocioId)
        resetSessionFilters()
        viewModelScope.launch { updateCitasWidget(getApplication()) }
    }

    // Returns to the selector without signing out.
    fun backToSelector() {
        NotificationScheduler.cancelAll(getApplication())
        repository.backToNegocioSelector()
        resetSessionFilters()
        viewModelScope.launch { updateCitasWidget(getApplication()) }
    }

    fun retryAdminNegocios() {
        repository.retryAdminNegocios()
    }

    private fun resetSessionFilters() {
        setSelectedMonth(SimpleDateFormat("yyyy-MM", Locale.getDefault()).format(Date()))
        clearHistoryFilters()
        _cajaFecha.value = DayKey.current()
        _cajaVista.value = CajaVista.DIA
    }

    private fun resolveLicenseState(negocio: Negocio?): LicenseState {
        if (negocio == null) return LicenseState.LOADING
        val isSuspended = negocio.estadoLicencia == "SUSPENDIDO"
        val isExpired = (negocio.fechaVencimiento.time > 0) &&
            (System.currentTimeMillis() > negocio.fechaVencimiento.time)
        return if (isSuspended || isExpired) LicenseState.LOCKED else LicenseState.ACTIVE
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
    // Delegates to the pure helper so it can be unit tested on the JVM.
    fun normalizeEcuadorPhone(raw: String): String? = Phone.normalizeEcuadorPhone(raw)

    // --- TRANSACTION ACTIONS ---
    fun saveIncome(servicio: String, extra: Double, empleado: String, empleadoId: String = "", pagos: List<PagoParcial>, nota: String, montoBase: Double, timestamp: Long = 0L) {
        // El pago puede estar dividido, pero siempre debe identificar métodos y
        // sumar exactamente el total (base + extra).
        val totalCents = Money.toCents(montoBase) + Money.toCents(extra)
        val problema = when {
            pagos.isEmpty() -> "El método de pago es obligatorio."
            pagos.any { it.metodo.isBlank() } -> "Seleccioná un método para cada pago."
            pagos.any { !it.monto.isFinite() || it.monto <= 0.0 } ->
                "Cada método de pago debe tener un monto mayor a 0."
            pagos.map { it.metodo.trim().lowercase() }.toSet().size != pagos.size ->
                "No podés repetir el mismo método de pago."
            Pagos.sumaCents(pagos) != totalCents ->
                "Los montos de los métodos de pago deben sumar el total."
            else -> null
        }
        if (problema != null) {
            viewModelScope.launch {
                _events.emit(AppEvent.Error(problema))
            }
            return
        }

        val trans = Transaccion(
            tipo = "INGRESOS",
            concepto = "Servicio: $servicio",
            categoria = "Servicio",
            monto = montoBase,
            extra = extra,
            empleado = empleado,
            empleadoId = empleadoId,
            // Compatibilidad: las versiones viejas solo leen `metodoPago`.
            metodoPago = pagos.maxByOrNull { Money.toCents(it.monto) }?.metodo ?: "",
            nota = nota,
            timestamp = timestamp,
            pagos = pagos,
        )
        launchOp("Ingreso registrado con éxito") {
            repository.addTransaccion(trans)
        }
    }

    fun saveExpense(concepto: String, categoria: String, empleado: String, empleadoId: String = "", monto: Double, metodoPago: String, nota: String, timestamp: Long = 0L) {
        // Payment method is mandatory so it never shows up as "No especificado".
        if (metodoPago.isBlank()) {
            viewModelScope.launch {
                _events.emit(AppEvent.Error("La forma de pago es obligatoria."))
            }
            return
        }
        val trans = Transaccion(
            tipo = "EGRESOS",
            concepto = concepto,
            categoria = categoria,
            monto = monto,
            extra = 0.0,
            empleado = if (categoria == "Personal") empleado else "",
            empleadoId = if (categoria == "Personal") empleadoId else "",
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

    // --- CAJA ACTIONS ---
    private fun validarApertura(fecha: String, montoInicial: Double): Boolean {
        if (fecha > DayKey.current()) {
            viewModelScope.launch { _events.emit(AppEvent.Error("No se puede abrir un día futuro.")) }
            return false
        }
        if (montoInicial < 0.0 || !montoInicial.isFinite() || montoInicial > 1_000_000_000.0) {
            viewModelScope.launch { _events.emit(AppEvent.Error("El monto de apertura debe ser válido y no negativo.")) }
            return false
        }
        if (cierres.value.any { it.fecha == fecha }) {
            viewModelScope.launch { _events.emit(AppEvent.Error("Ese día ya tiene un cierre. Reabrilo para editarlo.")) }
            return false
        }
        return true
    }

    fun abrirCaja(fecha: String, montoInicial: Double) {
        if (!validarApertura(fecha, montoInicial)) return
        val ahora = System.currentTimeMillis()
        val apertura = AperturaCaja(
            id = fecha,
            fecha = fecha,
            montoInicial = Money.fromCents(Money.toCents(montoInicial)),
            abiertoEn = ahora,
            actualizadoEn = ahora,
        )
        launchOp("Apertura de caja guardada") {
            repository.saveApertura(apertura)
        }
    }

    fun actualizarApertura(fecha: String, montoInicial: Double) {
        if (!validarApertura(fecha, montoInicial)) return
        val existente = aperturas.value.firstOrNull { it.fecha == fecha }
        if (existente == null) {
            abrirCaja(fecha, montoInicial)
            return
        }
        launchOp("Apertura de caja actualizada") {
            repository.saveApertura(
                existente.copy(
                    montoInicial = Money.fromCents(Money.toCents(montoInicial)),
                    actualizadoEn = System.currentTimeMillis(),
                )
            )
        }
    }

    fun cerrarCaja(fecha: String, contado: Double, notas: String) {
        if (fecha > DayKey.current()) {
            viewModelScope.launch { _events.emit(AppEvent.Error("No se puede cerrar un día futuro.")) }
            return
        }
        if (contado < 0.0 || !contado.isFinite()) {
            viewModelScope.launch { _events.emit(AppEvent.Error("Los montos deben ser válidos y no negativos.")) }
            return
        }
        if (notas.length > 1000) {
            viewModelScope.launch { _events.emit(AppEvent.Error("Las notas no pueden superar 1000 caracteres.")) }
            return
        }
        if (cierres.value.any { it.fecha == fecha }) {
            viewModelScope.launch { _events.emit(AppEvent.Error("Ese día ya tiene un cierre. Reabrilo para volver a cerrar.")) }
            return
        }
        val apertura = aperturas.value.firstOrNull { it.fecha == fecha }
        if (apertura == null) {
            viewModelScope.launch { _events.emit(AppEvent.Error("Primero abrí la caja del día.")) }
            return
        }

        val cfg = config.value
        val resumen = Caja.resumenDia(transacciones.value, fecha, cfg.cashMethods)
        val saldoInicialCents = Money.toCents(apertura.montoInicial)
        val contadoCents = Money.toCents(contado)
        val esperadoCents = Caja.esperadoCents(resumen, saldoInicialCents)
        val ahora = System.currentTimeMillis()

        val cierre = CierreCaja(
            id = fecha,
            fecha = fecha,
            saldoInicial = Money.fromCents(saldoInicialCents),
            totalIngresos = Money.fromCents(resumen.totalIngresosCents),
            totalEgresos = Money.fromCents(resumen.totalEgresosCents),
            efectivoIngresos = Money.fromCents(resumen.efectivoIngresosCents),
            efectivoEgresos = Money.fromCents(resumen.efectivoEgresosCents),
            esperado = Money.fromCents(esperadoCents),
            contado = Money.fromCents(contadoCents),
            diferencia = Money.fromCents(Caja.diferenciaCents(contadoCents, esperadoCents)),
            cantidadMovimientos = resumen.cantidadMovimientos,
            notas = notas.trim(),
            cerradoEn = ahora,
            actualizadoEn = ahora,
        )
        launchOp("Cierre de caja guardado") {
            repository.saveCierre(cierre)
        }
    }

    fun reabrirCaja(fecha: String) {
        val cierre = cierres.value.firstOrNull { it.fecha == fecha }
        val tieneApertura = aperturas.value.any { it.fecha == fecha }
        launchOp("Cierre reabierto") {
            // Los cierres viejos no tenían documento de apertura: al reabrirlos
            // conservamos su fondo inicial como apertura para no perderlo.
            if (cierre != null && !tieneApertura) {
                repository.saveApertura(
                    AperturaCaja(
                        id = fecha,
                        fecha = fecha,
                        montoInicial = cierre.saldoInicial,
                        abiertoEn = cierre.cerradoEn.takeIf { it > 0 } ?: System.currentTimeMillis(),
                        actualizadoEn = System.currentTimeMillis(),
                    )
                )
            }
            repository.deleteCierre(fecha)
        }
    }

    fun toggleCashMethod(method: String) {
        val cfg = config.value
        val cash = if (cfg.cashMethods.any { it.equals(method, ignoreCase = true) }) {
            cfg.cashMethods.filterNot { it.equals(method, ignoreCase = true) }
        } else {
            cfg.cashMethods + method
        }
        launchOp("Método de efectivo actualizado") {
            repository.updateConfig(cfg.copy(cashMethods = cash.distinct()))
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

            val citaId = repository.addCita(cita)
            val savedCita = cita.copy(id = citaId)
            // Schedule the local reminder only after the write is confirmed.
            NotificationScheduler.scheduleNotification(getApplication(), savedCita, config.value)
            if (config.value.appointmentWhatsappCopy) {
                _appointmentCopyEvents.emit(savedCita)
            }
            updateCitasWidget(getApplication())
        }
    }

    fun updateCita(cita: Cita) {
        launchOp("Cita actualizada con éxito") {
            repository.updateCita(cita)
            NotificationScheduler.scheduleNotification(getApplication(), cita, config.value)
            updateCitasWidget(getApplication())
        }
    }

    fun deleteCita(citaId: String) {
        launchOp("Cita eliminada") {
            repository.deleteCita(citaId)
            NotificationScheduler.cancelNotification(getApplication(), citaId)
            updateCitasWidget(getApplication())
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
    fun saveServicio(
        nombre: String,
        precio: Double,
        descripcion: String,
        esExtra: Boolean = false,
        duracionMin: Int = 0,
    ) {
        val serv = Servicio(
            nombre = nombre,
            precio = precio,
            descripcion = descripcion,
            esExtra = esExtra,
            duracionMin = duracionMin,
        )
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
    fun saveConfig(
        corteHour: Int,
        nightNotifyHour: Int,
        hoursAhead: Int,
        template: String,
        paymentMethods: List<String>,
        expenseCategories: List<String>,
        appointmentWhatsappCopy: Boolean,
    ) {
        val currentCfg = config.value
        // Si se elimina un método de pago, también sale de los métodos de efectivo.
        val cashMethods = currentCfg.cashMethods.filter { method ->
            paymentMethods.any { it.equals(method, ignoreCase = true) }
        }
        val updatedCfg = currentCfg.copy(
            corteHour = corteHour,
            nightNotifyHour = nightNotifyHour,
            hoursAhead = hoursAhead,
            whatsappTemplate = template,
            appointmentWhatsappCopy = appointmentWhatsappCopy,
            paymentMethods = paymentMethods,
            expenseCategories = expenseCategories,
            cashMethods = cashMethods,
        )
        launchOp("Configuración guardada") {
            repository.updateConfig(updatedCfg)

            // Reschedule upcoming appointments notifications with the new config parameters
            val todayStr = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(Date())
            // Only reschedule if appointment is today or in the future
            citas.value
                .filter { it.fecha >= todayStr }
                .forEach { cita ->
                    NotificationScheduler.scheduleNotification(getApplication(), cita, updatedCfg)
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
                MonthKey.of(trans.timestamp)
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
                MonthKey.matches(it.timestamp, currentMonthStr)
            } catch (_: Exception) { false }
        }
        Pagos.balancePorMetodo(monthlyTrans)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList<BalanceMetodo>())

    // 3. Employee Commission Summary (Filtered by selected month)
    // - Commission earned: base service monto * commission%
    // - Paid commissions: expenses associated with employee where category = "Personal"
    // - Net pending: Commission earned - Paid commission
    val employeeCommissions = combine(transacciones, empleados, selectedMonth) { transList, empList, currentMonthStr ->
        val monthlyTrans = transList.filter {
            try {
                MonthKey.matches(it.timestamp, currentMonthStr)
            } catch (_: Exception) { false }
        }

        empList.map { emp ->
            val empName = emp.fullName()

            // Total generated from service sales
            val generatedCents = monthlyTrans.asSequence()
                .filter { (it.tipo == "INGRESOS") && it.esDeEmpleada(emp.id, empName) }
                .sumOf { Money.incomeCents(it) }

            // Earned commissions (based on commission % on total generated: base service + extra)
            val earnedCents = monthlyTrans.asSequence()
                .filter { (it.tipo == "INGRESOS") && it.esDeEmpleada(emp.id, empName) }
                .sumOf { Money.commissionCents(Money.incomeCents(it), emp.comision) }

            // Expenses associated to this employee under category "Personal"
            val paidCents = monthlyTrans.asSequence()
                .filter { it.tipo == "EGRESOS" && it.categoria == "Personal" && it.esDeEmpleada(emp.id, empName) }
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

    // --- CALCULATED CAJA METRICS ---
    // La vista Día usa `resumen` para el desglose y el cierre guardado (si existe).
    // El esperado final se recalcula en la UI con el fondo inicial que escribe
    // la persona (para días abiertos) o con el guardado en el cierre.
    val cajaDia: StateFlow<DiaCaja?> = combine(
        transacciones,
        cierres,
        aperturas,
        cajaFecha,
        config,
    ) { transList, closeList, openList, fecha, cfg ->
        Caja.diaCaja(
            transacciones = transList,
            fecha = fecha,
            cashMethods = cfg.cashMethods,
            cierres = closeList.associateBy { it.fecha },
            aperturas = openList.associateBy { it.fecha },
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    val cajaSemana: StateFlow<SemanaCaja?> = combine(
        transacciones,
        cierres,
        aperturas,
        cajaFecha,
        config,
    ) { transList, closeList, openList, fecha, cfg ->
        Caja.semana(
            transacciones = transList,
            fecha = fecha,
            cashMethods = cfg.cashMethods,
            cierres = closeList.associateBy { it.fecha },
            aperturas = openList.associateBy { it.fecha },
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    val cajaMes: StateFlow<MesCaja?> = combine(
        transacciones,
        cierres,
        aperturas,
        cajaFecha,
        config,
    ) { transList, closeList, openList, fecha, cfg ->
        Caja.mes(
            transacciones = transList,
            fecha = fecha,
            cashMethods = cfg.cashMethods,
            cierres = closeList.associateBy { it.fecha },
            aperturas = openList.associateBy { it.fecha },
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    // --- FILTERED TRANSACTIONS HISTORY ---
    val filteredTransactions = combine(
        listOf(transacciones, searchQuery, filterType, filterEmployee, filterPaymentMethod, filterDate, selectedMonth)
    ) { array ->
        @Suppress("UNCHECKED_CAST")
        val list = array[0] as List<Transaccion>
        val query = array[1] as String
        val type = array[2] as String
        val emp = array[3] as String
        val empId = empleados.value.firstOrNull { it.fullName() == emp }?.id ?: ""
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

            // Employee match: por ficha cuando el registro la tiene, si no por nombre.
            val matchesEmployee = emp == "TODOS" || trans.esDeEmpleada(empId, emp)

            // Payment match: a split sale matches any of its methods.
            val matchesPayment = payment == "TODOS" || Pagos.usaMetodo(trans, payment)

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

enum class CajaVista {
    DIA,
    SEMANA,
    MES,
}

// Emitted by the ViewModel after a write is confirmed (Success) or fails (Error).
sealed interface AppEvent {
    data class Success(val message: String) : AppEvent
    data class Error(val message: String) : AppEvent
}
