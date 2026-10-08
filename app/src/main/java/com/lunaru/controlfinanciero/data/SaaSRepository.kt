package com.lunaru.controlfinanciero.data

import android.util.Log
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import java.util.Date
import java.util.UUID
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.tasks.await

class SaaSRepository {
    private val tag = "SaaSRepository"

    // Firebase state flags
    private var isFirebaseEnabled = false
    private var firebaseAuth: FirebaseAuth? = null
    private var firestore: FirebaseFirestore? = null

    // Listeners for real-time Firebase tracking
    private var authStateListener: FirebaseAuth.AuthStateListener? = null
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

    // Fatal initialization error (Firebase unavailable). Never falls back to open auth.
    private val _initError = MutableStateFlow<String?>(null)
    val initError: StateFlow<String?> = _initError.asStateFlow()

    // Realtime sync health: non-null when a listener fails (UI shows a banner).
    private val _syncError = MutableStateFlow<String?>(null)
    val syncError: StateFlow<String?> = _syncError.asStateFlow()

    // True once at least one snapshot per collection has arrived (distinguishes "loading" from "empty").
    private val _isLoadingData = MutableStateFlow(true)
    val isLoadingData: StateFlow<Boolean> = _isLoadingData.asStateFlow()

    init {
        initFirebaseAndState()
    }

    private fun initFirebaseAndState() {
        try {
            firebaseAuth = FirebaseAuth.getInstance()
            firestore = FirebaseFirestore.getInstance()
            isFirebaseEnabled = true
            Log.d(tag, "Firebase initialized successfully.")
        } catch (e: Exception) {
            isFirebaseEnabled = false
            _initError.value = "Firebase no está disponible en este dispositivo. " +
                "Verificá la configuración de la app e intenentalo de nuevo."
            Log.e(tag, "Firebase initialization failed", e)
            return
        }

        // Setup initial Auth listening
        val listener = FirebaseAuth.AuthStateListener { auth ->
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
                _isLoadingData.value = true
                _syncError.value = null
            }
        }
        authStateListener = listener
        firebaseAuth?.addAuthStateListener(listener)
    }

    // --- FIREBASE AUTHENTICATION ---
    fun firebaseLogin(email: String, pass: String, onSuccess: () -> Unit, onFailure: (String) -> Unit) {
        val auth = firebaseAuth
        if (!isFirebaseEnabled || auth == null) {
            onFailure(_initError.value ?: "Firebase no está disponible. No se puede iniciar sesión.")
            return
        }
        auth.signInWithEmailAndPassword(email, pass)
            .addOnSuccessListener {
                onSuccess()
            }
            .addOnFailureListener { e ->
                onFailure(e.localizedMessage ?: "Error de autenticación")
            }
    }

    fun logout() {
        firebaseAuth?.signOut()
    }

    // Release listeners when the ViewModel is cleared.
    fun close() {
        authStateListener?.let { firebaseAuth?.removeAuthStateListener(it) }
        authStateListener = null
        clearFirebaseListeners()
    }

    // Re-attach realtime listeners after a sync failure.
    fun retrySync() {
        val uid = _currentUserId.value ?: return
        _syncError.value = null
        setupRealtimeFirebaseListeners(uid)
    }

    // --- REALTIME FIREBASE LISTENERS ---
    private fun setupRealtimeFirebaseListeners(uid: String) {
        clearFirebaseListeners()
        _isLoadingData.value = true

        // 1. Negocio license status
        licenseListener = firestore?.collection("negocios")?.document(uid)
            ?.addSnapshotListener { snapshot, error ->
                if (error != null) {
                    Log.e(tag, "Error listening license", error)
                    _syncError.value = "No se pudo verificar la licencia. Revisá tu conexión."
                    return@addSnapshotListener
                }
                if (snapshot?.exists() == true) {
                    val negocio = snapshot.toObject(Negocio::class.java)
                    _negocioInfo.value = negocio
                } else {
                    // Create if missing. License bootstrap is bounded by Firestore rules
                    // (ACTIVO, max +35 days); extensions are admin-only.
                    val defaultNegocio = Negocio(
                        nombreLocal = "Mi Negocio",
                        dueno = _currentUserEmail.value ?: "Propietario",
                        estadoLicencia = "ACTIVO",
                        fechaVencimiento = Date(System.currentTimeMillis() + (30L * 24 * 60 * 60 * 1000)),
                    )
                    firestore?.collection("negocios")?.document(uid)?.set(defaultNegocio)
                        ?.addOnFailureListener { e ->
                            Log.e(tag, "Error creating negocio doc", e)
                            _syncError.value = "No se pudo inicializar tu negocio. Revisá tu conexión."
                        }
                    _negocioInfo.value = defaultNegocio
                }
            }

        // 2. Clientes
        clientsListener = firestore?.collection("negocios")?.document(uid)?.collection("clientes")
            ?.addSnapshotListener { snapshot, error ->
                if (error != null) {
                    Log.e(tag, "Error listening clientes", error)
                    _syncError.value = "No se pudieron sincronizar los clientes."
                    return@addSnapshotListener
                }
                val list = snapshot?.documents?.mapNotNull { it.toObject(Cliente::class.java)?.apply { id = it.id } } ?: emptyList()
                _syncError.value = null
                _isLoadingData.value = false
                _clientes.value = list
            }

        // 3. Citas
        appointmentsListener = firestore?.collection("negocios")?.document(uid)?.collection("citas")
            ?.addSnapshotListener { snapshot, error ->
                if (error != null) {
                    Log.e(tag, "Error listening citas", error)
                    _syncError.value = "No se pudieron sincronizar las citas."
                    return@addSnapshotListener
                }
                val list = snapshot?.documents?.mapNotNull { it.toObject(Cita::class.java)?.apply { id = it.id } } ?: emptyList()
                _syncError.value = null
                _isLoadingData.value = false
                _citas.value = list
            }

        // 4. Historial Financiero
        transactionsListener = firestore?.collection("negocios")?.document(uid)?.collection("historial")
            ?.addSnapshotListener { snapshot, error ->
                if (error != null) {
                    Log.e(tag, "Error listening historial", error)
                    _syncError.value = "No se pudo sincronizar el historial."
                    return@addSnapshotListener
                }
                val list = snapshot?.documents?.mapNotNull { it.toObject(Transaccion::class.java)?.apply { id = it.id } } ?: emptyList()
                _syncError.value = null
                _isLoadingData.value = false
                _transacciones.value = list
            }

        // 5. Personal (Empleados)
        employeesListener = firestore?.collection("negocios")?.document(uid)?.collection("personal")
            ?.addSnapshotListener { snapshot, error ->
                if (error != null) {
                    Log.e(tag, "Error listening personal", error)
                    _syncError.value = "No se pudo sincronizar el personal."
                    return@addSnapshotListener
                }
                val list = snapshot?.documents?.mapNotNull { it.toObject(Empleado::class.java)?.apply { id = it.id } } ?: emptyList()
                _syncError.value = null
                _isLoadingData.value = false
                _empleados.value = list
            }

        // 5b. Servicios
        servicesListener = firestore?.collection("negocios")?.document(uid)?.collection("servicios")
            ?.addSnapshotListener { snapshot, error ->
                if (error != null) {
                    Log.e(tag, "Error listening servicios", error)
                    _syncError.value = "No se pudieron sincronizar los servicios."
                    return@addSnapshotListener
                }
                val list = snapshot?.documents?.mapNotNull { it.toObject(Servicio::class.java)?.apply { id = it.id } } ?: emptyList()
                _syncError.value = null
                _isLoadingData.value = false
                _servicios.value = list
            }

        // 6. Configurations
        configListener = firestore?.collection("negocios")?.document(uid)?.collection("configuracion")?.document("notificaciones")
            ?.addSnapshotListener { snapshot, error ->
                if (error != null) {
                    Log.e(tag, "Error listening config", error)
                    _syncError.value = "No se pudo sincronizar la configuración."
                    return@addSnapshotListener
                }
                if (snapshot?.exists() == true) {
                    snapshot.toObject(SaaSConfig::class.java)?.let { configObj ->
                        _syncError.value = null
                        _isLoadingData.value = false
                        _config.value = configObj
                    }
                } else {
                    // Create default
                    val defaultCfg = SaaSConfig()
                    firestore?.collection("negocios")?.document(uid)?.collection("configuracion")?.document("notificaciones")?.set(defaultCfg)
                        ?.addOnFailureListener { e ->
                            Log.e(tag, "Error creating default config", e)
                        }
                    _syncError.value = null
                    _isLoadingData.value = false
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
        licenseListener = null
        clientsListener = null
        appointmentsListener = null
        transactionsListener = null
        employeesListener = null
        servicesListener = null
        configListener = null
    }

    private fun negociosRef(uid: String) =
        firestore?.collection("negocios")?.document(uid)
            ?: throw IllegalStateException("Firestore no disponible")

    // --- OPERATIONS (SUSPEND: throw on failure so the UI never reports fake success) ---

    suspend fun forceRefreshLicense() {
        val uid = _currentUserId.value ?: return
        val doc = negociosRef(uid).get().await()
        if (doc.exists()) {
            _negocioInfo.value = doc.toObject(Negocio::class.java)
        }
    }

    // CLIENTES
    suspend fun addCliente(cliente: Cliente): String {
        val uid = _currentUserId.value ?: throw IllegalStateException("No hay sesión activa")
        val docRef = negociosRef(uid).collection("clientes").document()
        val toSave = cliente.copy(id = docRef.id)
        docRef.set(toSave).await()
        return docRef.id
    }

    suspend fun updateCliente(cliente: Cliente) {
        val uid = _currentUserId.value ?: throw IllegalStateException("No hay sesión activa")
        negociosRef(uid).collection("clientes").document(cliente.id).set(cliente).await()
    }

    suspend fun deleteCliente(clienteId: String) {
        val uid = _currentUserId.value ?: throw IllegalStateException("No hay sesión activa")
        negociosRef(uid).collection("clientes").document(clienteId).delete().await()
    }

    // CITAS
    suspend fun addCita(cita: Cita): String {
        val uid = _currentUserId.value ?: throw IllegalStateException("No hay sesión activa")
        val uniqueId = UUID.randomUUID().toString()
        val toSave = cita.copy(id = uniqueId, timestamp = System.currentTimeMillis())
        negociosRef(uid).collection("citas").document(uniqueId).set(toSave).await()
        return uniqueId
    }

    suspend fun updateCita(cita: Cita) {
        val uid = _currentUserId.value ?: throw IllegalStateException("No hay sesión activa")
        negociosRef(uid).collection("citas").document(cita.id).set(cita).await()
    }

    suspend fun deleteCita(citaId: String) {
        val uid = _currentUserId.value ?: throw IllegalStateException("No hay sesión activa")
        negociosRef(uid).collection("citas").document(citaId).delete().await()
    }

    // TRANSACCIONES
    suspend fun addTransaccion(transaccion: Transaccion): String {
        val uid = _currentUserId.value ?: throw IllegalStateException("No hay sesión activa")
        val ts = if (transaccion.timestamp == 0L) System.currentTimeMillis() else transaccion.timestamp
        val docRef = negociosRef(uid).collection("historial").document()
        val toSave = transaccion.copy(id = docRef.id, timestamp = ts)
        docRef.set(toSave).await()
        return docRef.id
    }

    suspend fun deleteTransaccion(id: String) {
        val uid = _currentUserId.value ?: throw IllegalStateException("No hay sesión activa")
        negociosRef(uid).collection("historial").document(id).delete().await()
    }

    // EMPLEADOS
    suspend fun addEmpleado(empleado: Empleado): String {
        val uid = _currentUserId.value ?: throw IllegalStateException("No hay sesión activa")
        val docRef = negociosRef(uid).collection("personal").document()
        val toSave = empleado.copy(id = docRef.id)
        docRef.set(toSave).await()
        return docRef.id
    }

    suspend fun updateEmpleado(empleado: Empleado) {
        val uid = _currentUserId.value ?: throw IllegalStateException("No hay sesión activa")
        negociosRef(uid).collection("personal").document(empleado.id).set(empleado).await()
    }

    suspend fun deleteEmpleado(empleadoId: String) {
        val uid = _currentUserId.value ?: throw IllegalStateException("No hay sesión activa")
        negociosRef(uid).collection("personal").document(empleadoId).delete().await()
    }

    // SERVICIOS
    suspend fun addServicio(servicio: Servicio): String {
        val uid = _currentUserId.value ?: throw IllegalStateException("No hay sesión activa")
        val docRef = negociosRef(uid).collection("servicios").document()
        val toSave = servicio.copy(id = docRef.id)
        docRef.set(toSave).await()
        return docRef.id
    }

    suspend fun updateServicio(servicio: Servicio) {
        val uid = _currentUserId.value ?: throw IllegalStateException("No hay sesión activa")
        negociosRef(uid).collection("servicios").document(servicio.id).set(servicio).await()
    }

    suspend fun deleteServicio(servicioId: String) {
        val uid = _currentUserId.value ?: throw IllegalStateException("No hay sesión activa")
        negociosRef(uid).collection("servicios").document(servicioId).delete().await()
    }

    // CONFIGURACION
    suspend fun updateConfig(configObj: SaaSConfig) {
        val uid = _currentUserId.value ?: throw IllegalStateException("No hay sesión activa")
        negociosRef(uid).collection("configuracion").document("notificaciones").set(configObj).await()
    }
}
