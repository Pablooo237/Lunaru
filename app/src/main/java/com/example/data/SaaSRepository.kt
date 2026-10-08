package com.example.data

import android.content.Context
import android.util.Log
import androidx.core.content.edit
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import com.squareup.moshi.Moshi
import com.squareup.moshi.Types
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import com.squareup.moshi.FromJson
import com.squareup.moshi.ToJson
import java.text.SimpleDateFormat
import java.util.Locale
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.Date
import java.util.UUID

class DateAdapter {
    private val dateFormat = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'", Locale.US)

    @ToJson
    @Suppress("unused")
    fun toJson(date: Date): String {
        return dateFormat.format(date)
    }

    @FromJson
    @Suppress("unused")
    fun fromJson(dateStr: String): Date {
        return try {
            dateFormat.parse(dateStr) ?: Date(0)
        } catch (_: Exception) {
            Date(0)
        }
    }
}

class SaaSRepository(context: Context) {
    private val tag = "SaaSRepository"

    private val moshi = Moshi.Builder()
        .add(DateAdapter())
        .add(KotlinJsonAdapterFactory())
        .build()
    private val sharedPrefs = context.getSharedPreferences("saas_local_db", Context.MODE_PRIVATE)

    // Firebase state flags
    private var isFirebaseEnabled = false
    private var firebaseAuth: FirebaseAuth? = null
    private var firestore: FirebaseFirestore? = null

    // Listeners for real-time Firebase tracking
    private var licenseListener: ListenerRegistration? = null
    private var clientsListener: ListenerRegistration? = null
    private var appointmentsListener: ListenerRegistration? = null
    private var transactionsListener: ListenerRegistration? = null
    private var employeesListener: ListenerRegistration? = null
    private var servicesListener: ListenerRegistration? = null
    private var configListener: ListenerRegistration? = null

    // Live Flow States
    private val _currentUserId = MutableStateFlow<String?>(null)
    val currentUserId: StateFlow<String?> = _currentUserId.asStateFlow()

    private val _currentUserEmail = MutableStateFlow<String?>(null)

    private val _negocioInfo = MutableStateFlow<Negocio?>(null)
    val negocioInfo: StateFlow<Negocio?> = _negocioInfo.asStateFlow()

    private val _clientes = MutableStateFlow<List<Cliente>>(emptyList())
    val clientes: StateFlow<List<Cliente>> = _clientes.asStateFlow()

    private val _citas = MutableStateFlow<List<Cita>>(emptyList())
    val citas: StateFlow<List<Cita>> = _citas.asStateFlow()

    private val _transacciones = MutableStateFlow<List<Transaccion>>(emptyList())
    val transacciones: StateFlow<List<Transaccion>> = _transacciones.asStateFlow()

    private val _empleados = MutableStateFlow<List<Empleado>>(emptyList())
    val empleados: StateFlow<List<Empleado>> = _empleados.asStateFlow()

    private val _servicios = MutableStateFlow<List<Servicio>>(emptyList())
    val servicios: StateFlow<List<Servicio>> = _servicios.asStateFlow()

    private val _config = MutableStateFlow(SaaSConfig())
    val config: StateFlow<SaaSConfig> = _config.asStateFlow()

    private val _isFirebaseActive = MutableStateFlow(value = false)
    val isFirebaseActive: StateFlow<Boolean> = _isFirebaseActive.asStateFlow()

    init {
        initFirebaseAndState()
    }

    private fun initFirebaseAndState() {
        try {
            // Check if Firebase is configured
            firebaseAuth = FirebaseAuth.getInstance()
            firestore = FirebaseFirestore.getInstance()
            isFirebaseEnabled = true
            _isFirebaseActive.value = isFirebaseEnabled
            Log.d(tag, "Firebase initialized successfully.")
        } catch (e: Exception) {
            isFirebaseEnabled = false
            _isFirebaseActive.value = false
            Log.w(tag, "Firebase not initialized. Falling back to high-fidelity offline preview: ${e.message}")
        }

        // Setup initial Auth listening
        if (isFirebaseEnabled) {
            firebaseAuth?.addAuthStateListener { auth ->
                val user = auth.currentUser
                if (user != null) {
                    _currentUserId.value = user.uid
                    _currentUserEmail.value = user.email
                    setupRealtimeFirebaseListeners(user.uid)
                } else {
                    clearFirebaseListeners()
                    _currentUserId.value = null
                    _currentUserEmail.value = null
                    _negocioInfo.value = null
                    _clientes.value = emptyList()
                    _citas.value = emptyList()
                    _transacciones.value = emptyList()
                    _empleados.value = emptyList()
                    _servicios.value = emptyList()
                }
            }
        } else {
            // Check local shared preferences for existing mocked login session
            val localUid = sharedPrefs.getString("logged_in_uid", null)
            val localEmail = sharedPrefs.getString("logged_in_email", null)
            if (localUid != null) {
                _currentUserId.value = localUid
                _currentUserEmail.value = localEmail
                loadLocalData(localUid)
            }
        }
    }

    // --- MOCK / FALLBACK LOGIN (For UI testing in Emulator) ---
    fun mockLogin(email: String, name: String) {
        val uid = "local_tenant_" + email.hashCode().toString()
        sharedPrefs.edit {
            putString("logged_in_uid", uid)
            putString("logged_in_email", email)
        }

        _currentUserId.value = uid
        _currentUserEmail.value = email

        // Initialize mock business info if it doesn't exist
        val negocioKey = "negocio_$uid"
        if (!sharedPrefs.contains(negocioKey)) {
            val defaultNegocio = Negocio(
                nombreLocal = name.ifBlank { "Mi Negocio Elegante" },
                dueno = email,
                estadoLicencia = "ACTIVO",
                fechaVencimiento = Date(System.currentTimeMillis() + (30L * 24 * 60 * 60 * 1000)), // 30 days ahead
            )
            saveNegocioLocal(uid, defaultNegocio)
        }

        loadLocalData(uid)
    }

    fun mockLogout() {
        sharedPrefs.edit {
            remove("logged_in_uid")
            remove("logged_in_email")
        }
        _currentUserId.value = null
        _currentUserEmail.value = null
        _negocioInfo.value = null
        _clientes.value = emptyList()
        _citas.value = emptyList()
        _transacciones.value = emptyList()
        _empleados.value = emptyList()
        _servicios.value = emptyList()
    }

    // --- FIREBASE AUTHENTICATION ---
    fun firebaseLogin(email: String, pass: String, onSuccess: () -> Unit, onFailure: (String) -> Unit) {
        if (isFirebaseEnabled) {
            firebaseAuth?.signInWithEmailAndPassword(email, pass)
                ?.addOnSuccessListener {
                    onSuccess()
                }
                ?.addOnFailureListener { e ->
                    onFailure(e.localizedMessage ?: "Error de autenticación")
                }
        } else {
            // Local fallback login
            mockLogin(email, "Salón de Prueba")
            onSuccess()
        }
    }

    fun logout() {
        if (isFirebaseEnabled) {
            firebaseAuth?.signOut()
        } else {
            mockLogout()
        }
    }

    // --- REALTIME FIREBASE LISTENERS ---
    private fun setupRealtimeFirebaseListeners(uid: String) {
        clearFirebaseListeners()

        // 1. Negocio license status
        licenseListener = firestore?.collection("negocios")?.document(uid)
            ?.addSnapshotListener { snapshot, error ->
                if (error != null) {
                    Log.e(tag, "Error listening license", error)
                    return@addSnapshotListener
                }
                if (snapshot?.exists() == true) {
                    val negocio = snapshot.toObject(Negocio::class.java)
                    _negocioInfo.value = negocio
                } else {
                    // Create if missing
                    val defaultNegocio = Negocio(
                        nombreLocal = "Mi Negocio",
                        dueno = _currentUserEmail.value ?: "Propietario",
                        estadoLicencia = "ACTIVO",
                        fechaVencimiento = Date(System.currentTimeMillis() + (30L * 24 * 60 * 60 * 1000)),
                    )
                    firestore?.collection("negocios")?.document(uid)?.set(defaultNegocio)
                    _negocioInfo.value = defaultNegocio
                }
            }

        // 2. Clientes
        clientsListener = firestore?.collection("negocios")?.document(uid)?.collection("clientes")
            ?.addSnapshotListener { snapshot, error ->
                if (error != null) return@addSnapshotListener
                val list = snapshot?.documents?.mapNotNull { it.toObject(Cliente::class.java)?.apply { id = it.id } } ?: emptyList()
                _clientes.value = list
            }

        // 3. Citas
        appointmentsListener = firestore?.collection("negocios")?.document(uid)?.collection("citas")
            ?.addSnapshotListener { snapshot, error ->
                if (error != null) return@addSnapshotListener
                val list = snapshot?.documents?.mapNotNull { it.toObject(Cita::class.java)?.apply { id = it.id } } ?: emptyList()
                _citas.value = list
            }

        // 4. Historial Financiero
        transactionsListener = firestore?.collection("negocios")?.document(uid)?.collection("historial")
            ?.addSnapshotListener { snapshot, error ->
                if (error != null) return@addSnapshotListener
                val list = snapshot?.documents?.mapNotNull { it.toObject(Transaccion::class.java)?.apply { id = it.id } } ?: emptyList()
                _transacciones.value = list
            }

        // 5. Personal (Empleados)
        employeesListener = firestore?.collection("negocios")?.document(uid)?.collection("personal")
            ?.addSnapshotListener { snapshot, error ->
                if (error != null) return@addSnapshotListener
                val list = snapshot?.documents?.mapNotNull { it.toObject(Empleado::class.java)?.apply { id = it.id } } ?: emptyList()
                _empleados.value = list
            }

        // 5b. Servicios
        servicesListener = firestore?.collection("negocios")?.document(uid)?.collection("servicios")
            ?.addSnapshotListener { snapshot, error ->
                if (error != null) return@addSnapshotListener
                val list = snapshot?.documents?.mapNotNull { it.toObject(Servicio::class.java)?.apply { id = it.id } } ?: emptyList()
                _servicios.value = list
            }

        // 6. Configurations
        configListener = firestore?.collection("negocios")?.document(uid)?.collection("configuracion")?.document("notificaciones")
            ?.addSnapshotListener { snapshot, error ->
                if (error != null) return@addSnapshotListener
                if (snapshot?.exists() == true) {
                    snapshot.toObject(SaaSConfig::class.java)?.let { configObj ->
                        _config.value = configObj
                    }
                } else {
                    // Create default
                    val defaultCfg = SaaSConfig()
                    firestore?.collection("negocios")?.document(uid)?.collection("configuracion")?.document("notificaciones")?.set(defaultCfg)
                    _config.value = defaultCfg
                }
            }
    }

    private fun clearFirebaseListeners() {
        licenseListener?.remove()
        clientsListener?.remove()
        appointmentsListener?.remove()
        transactionsListener?.remove()
        employeesListener?.remove()
        servicesListener?.remove()
        configListener?.remove()
    }

    // --- LOCAL FALLBACK DATA IO (JSON SERIALIZED) ---
    private fun loadLocalData(uid: String) {
        val negocioKey = "negocio_$uid"
        val clientsKey = "clientes_$uid"
        val appointmentsKey = "citas_$uid"
        val transactionsKey = "transactions_$uid"
        val employeesKey = "employees_$uid"
        val configKey = "config_$uid"

        // Load Negocio
        val negocioJson = sharedPrefs.getString(negocioKey, null)
        if (negocioJson != null) {
            // Moshi might need a custom adapter for Date if we continue using it this way
            // For now, let's assume it works or we'll add the adapter
            moshi.adapter(Negocio::class.java).fromJson(negocioJson)?.let { loaded ->
                if ((loaded.fechaVencimiento.time > 0) && (System.currentTimeMillis() > loaded.fechaVencimiento.time)) {
                    val renewed = loaded.copy(
                        fechaVencimiento = Date(System.currentTimeMillis() + (30L * 24 * 60 * 60 * 1000)),
                        estadoLicencia = "ACTIVO",
                    )
                    saveNegocioLocal(uid, renewed)
                } else {
                    _negocioInfo.value = loaded
                }
            }
        } else {
            val defaultNegocio = Negocio(
                nombreLocal = "Salón Bella Vista",
                dueno = _currentUserEmail.value ?: "Usuario Demo",
                estadoLicencia = "ACTIVO",
                fechaVencimiento = Date(System.currentTimeMillis() + (30L * 24 * 60 * 60 * 1000)),
            )
            saveNegocioLocal(uid, defaultNegocio)
        }

        // Load Clientes
        val clientsJson = sharedPrefs.getString(clientsKey, null)
        if (clientsJson != null) {
            val type = Types.newParameterizedType(List::class.java, Cliente::class.java)
            _clientes.value = moshi.adapter<List<Cliente>>(type).fromJson(clientsJson) ?: emptyList()
        } else {
            _clientes.value = emptyList()
        }

        // Load Citas
        val appointmentsJson = sharedPrefs.getString(appointmentsKey, null)
        if (appointmentsJson != null) {
            val type = Types.newParameterizedType(List::class.java, Cita::class.java)
            _citas.value = moshi.adapter<List<Cita>>(type).fromJson(appointmentsJson) ?: emptyList()
        } else {
            _citas.value = emptyList()
        }

        // Load Transactions
        val transactionsJson = sharedPrefs.getString(transactionsKey, null)
        if (transactionsJson != null) {
            val type = Types.newParameterizedType(List::class.java, Transaccion::class.java)
            _transacciones.value = moshi.adapter<List<Transaccion>>(type).fromJson(transactionsJson) ?: emptyList()
        } else {
            _transacciones.value = emptyList()
        }

        // Load Employees
        val employeesJson = sharedPrefs.getString(employeesKey, null)
        if (employeesJson != null) {
            val type = Types.newParameterizedType(List::class.java, Empleado::class.java)
            _empleados.value = moshi.adapter<List<Empleado>>(type).fromJson(employeesJson) ?: emptyList()
        } else {
            // Seed a default employee to look good out of the box
            val defaultList = listOf(
                Empleado(UUID.randomUUID().toString(), "María", "López", 15.0, activa = true, color = "#FF7C3AED"), // Violet
                Empleado(UUID.randomUUID().toString(), "Carlos", "Pérez", 20.0, activa = true, color = "#FF2563EB") // Blue
            )
            saveEmployeesLocal(uid, defaultList)
        }

        // Load Services
        val servicesKey = "services_$uid"
        val servicesJson = sharedPrefs.getString(servicesKey, null)
        if (servicesJson != null) {
            val type = Types.newParameterizedType(List::class.java, Servicio::class.java)
            _servicios.value = moshi.adapter<List<Servicio>>(type).fromJson(servicesJson) ?: emptyList()
        } else {
            // Seed default services
            val defaultList = listOf(
                Servicio(UUID.randomUUID().toString(), "Corte de Cabello", 15.0, "Servicio de corte estándar"),
                Servicio(UUID.randomUUID().toString(), "Lavado & Peinado", 12.0, "Lavado y peinado profesional"),
                Servicio(UUID.randomUUID().toString(), "Tinte Completo", 45.0, "Coloración completa"),
                Servicio(UUID.randomUUID().toString(), "Manicura & Pedicura", 18.0, "Cuidado de uñas de manos y pies"),
                Servicio(UUID.randomUUID().toString(), "Masaje Facial", 30.0, "Masaje relajante y exfoliación")
            )
            saveServicesLocal(uid, defaultList)
        }

        // Load Config
        val configJson = sharedPrefs.getString(configKey, null)
        if (configJson != null) {
            _config.value = moshi.adapter(SaaSConfig::class.java).fromJson(configJson) ?: SaaSConfig()
        } else {
            _config.value = SaaSConfig()
        }
    }

    private fun saveNegocioLocal(uid: String, negocio: Negocio) {
        _negocioInfo.value = negocio
        val json = moshi.adapter(Negocio::class.java).toJson(negocio)
        sharedPrefs.edit { putString("negocio_$uid", json) }
    }

    private fun saveClientesLocal(uid: String, list: List<Cliente>) {
        _clientes.value = list
        val type = Types.newParameterizedType(List::class.java, Cliente::class.java)
        val json = moshi.adapter<List<Cliente>>(type).toJson(list)
        sharedPrefs.edit { putString("clientes_$uid", json) }
    }

    private fun saveCitasLocal(uid: String, list: List<Cita>) {
        _citas.value = list
        val type = Types.newParameterizedType(List::class.java, Cita::class.java)
        val json = moshi.adapter<List<Cita>>(type).toJson(list)
        sharedPrefs.edit { putString("citas_$uid", json) }
    }

    private fun saveTransactionsLocal(uid: String, list: List<Transaccion>) {
        _transacciones.value = list
        val type = Types.newParameterizedType(List::class.java, Transaccion::class.java)
        val json = moshi.adapter<List<Transaccion>>(type).toJson(list)
        sharedPrefs.edit { putString("transactions_$uid", json) }
    }

    private fun saveEmployeesLocal(uid: String, list: List<Empleado>) {
        _empleados.value = list
        val type = Types.newParameterizedType(List::class.java, Empleado::class.java)
        val json = moshi.adapter<List<Empleado>>(type).toJson(list)
        sharedPrefs.edit { putString("employees_$uid", json) }
    }

    private fun saveServicesLocal(uid: String, list: List<Servicio>) {
        _servicios.value = list
        val type = Types.newParameterizedType(List::class.java, Servicio::class.java)
        val json = moshi.adapter<List<Servicio>>(type).toJson(list)
        sharedPrefs.edit { putString("services_$uid", json) }
    }

    private fun saveConfigLocal(uid: String, configObj: SaaSConfig) {
        _config.value = configObj
        val json = moshi.adapter(SaaSConfig::class.java).toJson(configObj)
        sharedPrefs.edit { putString("config_$uid", json) }
    }


    // --- OPERATIONS (DATA WRITING IN BOTH MODES) ---

    // Update business info
    fun updateNegocio(negocio: Negocio) {
        val uid = _currentUserId.value ?: return
        if (isFirebaseEnabled) {
            firestore?.collection("negocios")?.document(uid)?.set(negocio)
        } else {
            saveNegocioLocal(uid, negocio)
        }
    }

    // Force refresh license or fetch business info
    fun forceRefreshLicense() {
        val uid = _currentUserId.value ?: return
        if (isFirebaseEnabled) {
            firestore?.collection("negocios")?.document(uid)?.get()?.addOnSuccessListener { doc ->
                if ((doc != null) && doc.exists()) {
                    _negocioInfo.value = doc.toObject(Negocio::class.java)
                }
            }
        } else {
            // Re-read local state to verify
            loadLocalData(uid)
        }
    }

    // CLIENTES
    fun addCliente(cliente: Cliente) {
        val uid = _currentUserId.value ?: return
        if (isFirebaseEnabled) {
            val docRef = firestore?.collection("negocios")?.document(uid)?.collection("clientes")?.document()
            cliente.id = docRef?.id ?: UUID.randomUUID().toString()
            docRef?.set(cliente)
        } else {
            val list = _clientes.value.toMutableList()
            cliente.id = UUID.randomUUID().toString()
            list.add(cliente)
            saveClientesLocal(uid, list)
        }
    }

    fun updateCliente(cliente: Cliente) {
        val uid = _currentUserId.value ?: return
        if (isFirebaseEnabled) {
            firestore?.collection("negocios")?.document(uid)?.collection("clientes")?.document(cliente.id)?.set(cliente)
        } else {
            val list = _clientes.value.map { if (it.id == cliente.id) cliente else it }
            saveClientesLocal(uid, list)
        }
    }

    fun deleteCliente(clienteId: String) {
        val uid = _currentUserId.value ?: return
        if (isFirebaseEnabled) {
            firestore?.collection("negocios")?.document(uid)?.collection("clientes")?.document(clienteId)?.delete()
        } else {
            val list = _clientes.value.filterNot { it.id == clienteId }
            saveClientesLocal(uid, list)
        }
    }

    // CITAS
    fun addCita(cita: Cita, onComplete: (String) -> Unit) {
        val uid = _currentUserId.value ?: return
        val uniqueId = UUID.randomUUID().toString()
        cita.id = uniqueId
        cita.timestamp = System.currentTimeMillis()

        if (isFirebaseEnabled) {
            val docRef = firestore?.collection("negocios")?.document(uid)?.collection("citas")?.document(uniqueId)
            docRef?.set(cita)?.addOnSuccessListener {
                onComplete(uniqueId)
            }
        } else {
            val list = _citas.value.toMutableList()
            list.add(cita)
            saveCitasLocal(uid, list)
            onComplete(uniqueId)
        }
    }

    fun updateCita(cita: Cita) {
        val uid = _currentUserId.value ?: return
        if (isFirebaseEnabled) {
            firestore?.collection("negocios")?.document(uid)?.collection("citas")?.document(cita.id)?.set(cita)
        } else {
            val list = _citas.value.map { if (it.id == cita.id) cita else it }
            saveCitasLocal(uid, list)
        }
    }

    fun deleteCita(citaId: String) {
        val uid = _currentUserId.value ?: return
        if (isFirebaseEnabled) {
            firestore?.collection("negocios")?.document(uid)?.collection("citas")?.document(citaId)?.delete()
        } else {
            val list = _citas.value.filterNot { it.id == citaId }
            saveCitasLocal(uid, list)
        }
    }

    // TRANSACCIONES
    fun addTransaccion(transaccion: Transaccion) {
        val uid = _currentUserId.value ?: return
        if (transaccion.timestamp == 0L) {
            transaccion.timestamp = System.currentTimeMillis()
        }
        if (isFirebaseEnabled) {
            val docRef = firestore?.collection("negocios")?.document(uid)?.collection("historial")?.document()
            transaccion.id = docRef?.id ?: UUID.randomUUID().toString()
            docRef?.set(transaccion)
        } else {
            val list = _transacciones.value.toMutableList()
            transaccion.id = UUID.randomUUID().toString()
            list.add(transaccion)
            saveTransactionsLocal(uid, list)
        }
    }

    fun deleteTransaccion(id: String) {
        val uid = _currentUserId.value ?: return
        if (isFirebaseEnabled) {
            firestore?.collection("negocios")?.document(uid)?.collection("historial")?.document(id)?.delete()
        } else {
            val list = _transacciones.value.filterNot { it.id == id }
            saveTransactionsLocal(uid, list)
        }
    }

    // EMPLEADOS
    fun addEmpleado(empleado: Empleado) {
        val uid = _currentUserId.value ?: return
        if (isFirebaseEnabled) {
            val docRef = firestore?.collection("negocios")?.document(uid)?.collection("personal")?.document()
            empleado.id = docRef?.id ?: UUID.randomUUID().toString()
            docRef?.set(empleado)
        } else {
            val list = _empleados.value.toMutableList()
            empleado.id = UUID.randomUUID().toString()
            list.add(empleado)
            saveEmployeesLocal(uid, list)
        }
    }

    fun updateEmpleado(empleado: Empleado) {
        val uid = _currentUserId.value ?: return
        if (isFirebaseEnabled) {
            firestore?.collection("negocios")?.document(uid)?.collection("personal")?.document(empleado.id)?.set(empleado)
        } else {
            val list = _empleados.value.map { if (it.id == empleado.id) empleado else it }
            saveEmployeesLocal(uid, list)
        }
    }

    fun deleteEmpleado(empleadoId: String) {
        val uid = _currentUserId.value ?: return
        if (isFirebaseEnabled) {
            firestore?.collection("negocios")?.document(uid)?.collection("personal")?.document(empleadoId)?.delete()
        } else {
            val list = _empleados.value.filterNot { it.id == empleadoId }
            saveEmployeesLocal(uid, list)
        }
    }

    // SERVICIOS
    fun addServicio(servicio: Servicio) {
        val uid = _currentUserId.value ?: return
        if (isFirebaseEnabled) {
            val docRef = firestore?.collection("negocios")?.document(uid)?.collection("servicios")?.document()
            servicio.id = docRef?.id ?: UUID.randomUUID().toString()
            docRef?.set(servicio)
        } else {
            val list = _servicios.value.toMutableList()
            servicio.id = UUID.randomUUID().toString()
            list.add(servicio)
            saveServicesLocal(uid, list)
        }
    }

    fun updateServicio(servicio: Servicio) {
        val uid = _currentUserId.value ?: return
        if (isFirebaseEnabled) {
            firestore?.collection("negocios")?.document(uid)?.collection("servicios")?.document(servicio.id)?.set(servicio)
        } else {
            val list = _servicios.value.map { if (it.id == servicio.id) servicio else it }
            saveServicesLocal(uid, list)
        }
    }

    fun deleteServicio(servicioId: String) {
        val uid = _currentUserId.value ?: return
        if (isFirebaseEnabled) {
            firestore?.collection("negocios")?.document(uid)?.collection("servicios")?.document(servicioId)?.delete()
        } else {
            val list = _servicios.value.filterNot { it.id == servicioId }
            saveServicesLocal(uid, list)
        }
    }

    // CONFIGURACION
    fun updateConfig(configObj: SaaSConfig) {
        val uid = _currentUserId.value ?: return
        if (isFirebaseEnabled) {
            firestore?.collection("negocios")?.document(uid)?.collection("configuracion")?.document("notificaciones")?.set(configObj)
        } else {
            saveConfigLocal(uid, configObj)
        }
    }

    // Helper method to toggle license for testing
    @Suppress("unused")
    fun simulateLicenseState(isActive: Boolean) {
        val current = _negocioInfo.value ?: Negocio(dueno = _currentUserEmail.value ?: "")
        val nextState = current.copy(
            estadoLicencia = if (isActive) "ACTIVO" else "SUSPENDIDO",
            fechaVencimiento = if (isActive) Date(System.currentTimeMillis() + (30L * 24 * 60 * 60 * 1000)) else Date(System.currentTimeMillis() - 1000)
        )
        updateNegocio(nextState)
    }
}
