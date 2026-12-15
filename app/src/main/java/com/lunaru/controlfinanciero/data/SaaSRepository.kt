package com.lunaru.controlfinanciero.data

import android.util.Log
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import com.lunaru.controlfinanciero.util.Alphabetical
import java.util.Date
import java.util.UUID
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeoutOrNull

class SaaSRepository(private val startupCache: StartupCache) {
    private val tag = "SaaSRepository"
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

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
    private var cashClosesListener: ListenerRegistration? = null
    private var cashOpeningsListener: ListenerRegistration? = null
    private var employeesListener: ListenerRegistration? = null
    private var servicesListener: ListenerRegistration? = null
    private var configListener: ListenerRegistration? = null
    private var adminNegociosListener: ListenerRegistration? = null

    // Live Flow States
    private val _currentUserId = MutableStateFlow<String?>(null)
    val currentUserId: StateFlow<String?> = _currentUserId.asStateFlow()

    private val _currentUserEmail = MutableStateFlow<String?>(null)

    private val _negocioInfo = MutableStateFlow<Negocio?>(null)
    val negocioInfo: StateFlow<Negocio?> = _negocioInfo.asStateFlow()

    // --- Admin (review mode) state ---
    // PENDING: not looked up yet; CHECKING: reading admins/{uid}; DONE: resolved.
    private val _adminCheckState = MutableStateFlow(AdminCheckState.PENDING)
    val adminCheckState: StateFlow<AdminCheckState> = _adminCheckState.asStateFlow()

    private val _isAdmin = MutableStateFlow(false)
    val isAdmin: StateFlow<Boolean> = _isAdmin.asStateFlow()

    // Tenant being viewed. Null for admins until they pick a business (selector screen).
    private val _activeNegocioId = MutableStateFlow<String?>(null)
    val activeNegocioId: StateFlow<String?> = _activeNegocioId.asStateFlow()

    private val _adminNegocios = MutableStateFlow<List<NegocioListItem>>(emptyList())
    val adminNegocios: StateFlow<List<NegocioListItem>> = _adminNegocios.asStateFlow()

    private val _adminNegociosLoading = MutableStateFlow(false)
    val adminNegociosLoading: StateFlow<Boolean> = _adminNegociosLoading.asStateFlow()

    private val _adminNegociosError = MutableStateFlow<String?>(null)
    val adminNegociosError: StateFlow<String?> = _adminNegociosError.asStateFlow()

    private val _clientes = MutableStateFlow<List<Cliente>>(emptyList())
    val clientes: StateFlow<List<Cliente>> = _clientes.asStateFlow()

    private val _citas = MutableStateFlow<List<Cita>>(emptyList())
    val citas: StateFlow<List<Cita>> = _citas.asStateFlow()

    private val _transacciones = MutableStateFlow<List<Transaccion>>(emptyList())
    val transacciones: StateFlow<List<Transaccion>> = _transacciones.asStateFlow()

    private val _cierres = MutableStateFlow<List<CierreCaja>>(emptyList())
    val cierres: StateFlow<List<CierreCaja>> = _cierres.asStateFlow()

    private val _aperturas = MutableStateFlow<List<AperturaCaja>>(emptyList())
    val aperturas: StateFlow<List<AperturaCaja>> = _aperturas.asStateFlow()

    private val _empleados = MutableStateFlow<List<Empleado>>(emptyList())
    val empleados: StateFlow<List<Empleado>> = _empleados.asStateFlow()

    private val _servicios = MutableStateFlow<List<Servicio>>(emptyList())
    val servicios: StateFlow<List<Servicio>> = _servicios.asStateFlow()

    private val _config = MutableStateFlow(SaaSConfig())
    val config: StateFlow<SaaSConfig> = _config.asStateFlow()

    // True once the configuration document has been read (or created), so the UI
    // no distingue entre el valor por defecto y la configuración real del negocio.
    private val _configLoaded = MutableStateFlow(false)
    val configLoaded: StateFlow<Boolean> = _configLoaded.asStateFlow()

    // True once the first citas snapshot arrived. Sirve para no borrar
    // recordatorios antes de saber si realmente no hay citas.
    private val _citasLoaded = MutableStateFlow(false)
    val citasLoaded: StateFlow<Boolean> = _citasLoaded.asStateFlow()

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

        // Resolve the existing session before Compose draws the first frame.
        // This is what removes the "Verificando cuenta" spinner for returning
        // users: the cached role/license are applied synchronously here.
        firebaseAuth?.currentUser?.let { user ->
            _currentUserId.value = user.uid
            _currentUserEmail.value = user.email
            routeSession(user.uid)
        }

        // Setup initial Auth listening
        val listener = FirebaseAuth.AuthStateListener { auth ->
            val user = auth.currentUser
            if (user != null) {
                _currentUserId.value = user.uid
                _currentUserEmail.value = user.email
                // Route to owner mode or the admin business selector. If the
                // role is cached, this resolves instantly and revalidates later.
                routeSession(user.uid)
            } else {
                clearFirebaseListeners()
                resetAdminState()
                clearTenantData()
                _currentUserId.value = null
                _currentUserEmail.value = null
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

    // --- ADMIN ROUTING & BUSINESS SELECTION ---
    // Reads admins/{uid} (self-readable per rules). Missing doc or a failed read
    // routes the session as a regular owner, so the app never gets stuck.
    private var lastRoutedUid: String? = null

    private fun routeSession(uid: String) {
        // Auth state can re-emit for the same user; never drop an active selection
        // and never launch a second admin lookup while one is already running.
        if (lastRoutedUid == uid && _adminCheckState.value != AdminCheckState.PENDING) return
        val cachedRole = startupCache.role(uid)
        if (cachedRole != null) {
            val cachedIsAdmin = cachedRole == "admin"
            applyCachedRole(uid, isAdmin = cachedIsAdmin)
            revalidateAdminRole(uid, previousIsAdmin = cachedIsAdmin)
        } else {
            checkAdminAndRoute(uid)
        }
    }

    private fun applyCachedRole(uid: String, isAdmin: Boolean) {
        lastRoutedUid = uid
        _adminCheckState.value = AdminCheckState.DONE
        _isAdmin.value = isAdmin
        detachAdminNegociosListener()
        if (isAdmin) {
            // El admin vuelve siempre al selector; el último negocio queda
            // guardado solo para el widget de escritorio.
            _activeNegocioId.value = null
            attachAdminNegociosListener()
        } else {
            attachAdminNegociosAsOwner(uid)
        }
    }

    private fun checkAdminAndRoute(uid: String) {
        // Auth state can re-emit for the same user; never drop an active selection
        // and never launch a second admin lookup while one is already running.
        if (lastRoutedUid == uid && _adminCheckState.value != AdminCheckState.PENDING) return
        lastRoutedUid = uid
        _adminCheckState.value = AdminCheckState.CHECKING
        _isAdmin.value = false
        _activeNegocioId.value = null
        detachAdminNegociosListener()

        val adminDoc = firestore?.collection("admins")?.document(uid)
        if (!isFirebaseEnabled || adminDoc == null) {
            finishAdminCheck(uid, isAdmin = false)
            return
        }
        scope.launch {
            var shouldRevalidate = false
            val isAdmin = try {
                val result = withTimeoutOrNull(ADMIN_CHECK_TIMEOUT_MS) {
                    adminDoc.get().await().exists()
                }
                if (result == null) {
                    shouldRevalidate = true
                    Log.w(tag, "Admin check timed out, routing as owner")
                }
                result == true
            } catch (e: Exception) {
                shouldRevalidate = true
                Log.w(tag, "Admin check failed, routing as owner", e)
                false
            }
            finishAdminCheck(uid, isAdmin)
            if (shouldRevalidate) {
                revalidateAdminRole(uid, previousIsAdmin = isAdmin)
            }
        }
    }

    private fun finishAdminCheck(uid: String, isAdmin: Boolean) {
        if (_currentUserId.value != uid) return // session changed while checking
        startupCache.saveRole(uid, isAdmin)
        _isAdmin.value = isAdmin
        _adminCheckState.value = AdminCheckState.DONE
        if (isAdmin) {
            // Wait for an explicit selection: no tenant data is attached yet.
            _activeNegocioId.value = null
            attachAdminNegociosListener()
        } else {
            attachAdminNegociosAsOwner(uid)
        }
    }

    /**
     * Vuelve a consultar admins/{uid} sin bloquear la UI. Si el rol cambió
     * (raro: ascender o revocar un admin), reacomoda la sesión.
     */
    private fun revalidateAdminRole(uid: String, previousIsAdmin: Boolean) {
        val adminDoc = firestore?.collection("admins")?.document(uid) ?: return
        adminDoc.get()
            .addOnSuccessListener { snapshot ->
                if (_currentUserId.value != uid) return@addOnSuccessListener
                val freshIsAdmin = snapshot.exists()
                startupCache.saveRole(uid, freshIsAdmin)
                if (freshIsAdmin == previousIsAdmin) return@addOnSuccessListener
                if (freshIsAdmin) {
                    clearFirebaseListeners()
                    clearTenantData()
                    _isAdmin.value = true
                    _activeNegocioId.value = null
                    attachAdminNegociosListener()
                } else {
                    detachAdminNegociosListener()
                    _isAdmin.value = false
                    attachAdminNegociosAsOwner(uid)
                }
            }
            .addOnFailureListener { e ->
                Log.w(tag, "Admin revalidation failed", e)
            }
    }

    private fun attachAdminNegociosAsOwner(uid: String) {
        clearTenantData()
        _activeNegocioId.value = uid
        startupCache.saveLastNegocioId(uid)
        loadCachedLicense(uid)
        setupRealtimeFirebaseListeners(uid)
    }

    private fun loadCachedLicense(negocioId: String) {
        if (!startupCache.isLicenseCacheFresh(negocioId)) return
        startupCache.license(negocioId)?.let { _negocioInfo.value = it }
    }

    // Admin picks a business from the selector screen (never signs out to switch).
    fun selectNegocio(negocioId: String) {
        if (!_isAdmin.value || negocioId.isBlank()) return
        clearFirebaseListeners()
        clearTenantData()
        _activeNegocioId.value = negocioId
        startupCache.saveLastNegocioId(negocioId)
        loadCachedLicense(negocioId)
        setupRealtimeFirebaseListeners(negocioId)
    }

    // Back to the selector: detach everything but keep the session alive.
    fun backToNegocioSelector() {
        if (!_isAdmin.value) return
        clearFirebaseListeners()
        clearTenantData()
        _activeNegocioId.value = null
    }

    private fun attachAdminNegociosListener() {
        detachAdminNegociosListener()
        _adminNegociosLoading.value = true
        _adminNegociosError.value = null
        adminNegociosListener = firestore?.collection("negocios")
            ?.addSnapshotListener { snapshot, error ->
                if (error != null) {
                    Log.e(tag, "Error listing negocios", error)
                    _adminNegociosError.value = "No se pudieron cargar los negocios. Revisá tu conexión."
                    _adminNegociosLoading.value = false
                    return@addSnapshotListener
                }
                val list = snapshot?.documents?.mapNotNull { doc ->
                    val negocio = doc.toObject(Negocio::class.java) ?: return@mapNotNull null
                    NegocioListItem(id = doc.id, negocio = negocio)
                }.orEmpty()
                _adminNegocios.value = list.sortedBy { it.negocio.nombreLocal.lowercase() }
                _adminNegociosError.value = null
                _adminNegociosLoading.value = false
            }
    }

    private fun detachAdminNegociosListener() {
        adminNegociosListener?.remove()
        adminNegociosListener = null
        _adminNegociosLoading.value = false
    }

    // Re-attach the selector list after a sync failure.
    fun retryAdminNegocios() {
        if (!_isAdmin.value) return
        attachAdminNegociosListener()
    }

    private fun resetAdminState() {
        detachAdminNegociosListener()
        lastRoutedUid = null
        _isAdmin.value = false
        _adminCheckState.value = AdminCheckState.PENDING
        _activeNegocioId.value = null
        _adminNegocios.value = emptyList()
        _adminNegociosError.value = null
    }

    private fun clearTenantData() {
        _negocioInfo.value = null
        _clientes.value = emptyList()
        _citas.value = emptyList()
        _transacciones.value = emptyList()
        _cierres.value = emptyList()
        _aperturas.value = emptyList()
        _empleados.value = emptyList()
        _servicios.value = emptyList()
        _config.value = SaaSConfig()
        _configLoaded.value = false
        _citasLoaded.value = false
        _isLoadingData.value = true
        _syncError.value = null
    }

    private fun activeNegocioIdOrThrow(): String =
        _activeNegocioId.value ?: throw IllegalStateException("No hay negocio seleccionado")

    // Release listeners when the ViewModel is cleared.
    fun close() {
        authStateListener?.let { firebaseAuth?.removeAuthStateListener(it) }
        authStateListener = null
        clearFirebaseListeners()
        detachAdminNegociosListener()
        scope.cancel()
    }

    // Re-attach realtime listeners after a sync failure.
    fun retrySync() {
        val negocioId = _activeNegocioId.value ?: return
        _syncError.value = null
        setupRealtimeFirebaseListeners(negocioId)
    }

    // --- REALTIME FIREBASE LISTENERS ---
    private fun setupRealtimeFirebaseListeners(negocioId: String) {
        clearFirebaseListeners()
        _isLoadingData.value = true

        // 1. Negocio license status
        licenseListener = firestore?.collection("negocios")?.document(negocioId)
            ?.addSnapshotListener { snapshot, error ->
                if (error != null) {
                    Log.e(tag, "Error listening license", error)
                    _syncError.value = "No se pudo verificar la licencia. Revisá tu conexión."
                    return@addSnapshotListener
                }
                if (snapshot?.exists() == true) {
                    val negocio = snapshot.toObject(Negocio::class.java)
                    _negocioInfo.value = negocio
                    if (negocio != null) {
                        startupCache.saveLicense(negocioId, negocio)
                    }
                } else if (negocioId == _currentUserId.value) {
                    // Create if missing (owner bootstrap only; admins never create
                    // tenants). License bootstrap is bounded by Firestore rules
                    // (ACTIVO, max +35 days); extensions are admin-only via console.
                    val defaultNegocio = Negocio(
                        nombreLocal = "Mi Negocio",
                        dueno = _currentUserEmail.value ?: "Propietario",
                        estadoLicencia = "ACTIVO",
                        fechaVencimiento = Date(System.currentTimeMillis() + (30L * 24 * 60 * 60 * 1000)),
                    )
                    firestore?.collection("negocios")?.document(negocioId)?.set(defaultNegocio)
                        ?.addOnFailureListener { e ->
                            Log.e(tag, "Error creating negocio doc", e)
                            _syncError.value = "No se pudo inicializar tu negocio. Revisá tu conexión."
                        }
                    _negocioInfo.value = defaultNegocio
                    startupCache.saveLicense(negocioId, defaultNegocio)
                } else {
                    // Admin reviewing a tenant whose root doc no longer exists:
                    // drop the selection so the gate returns to the selector
                    // instead of staying stuck on the license spinner.
                    _negocioInfo.value = null
                    _activeNegocioId.value = null
                }
            }

        // 2. Clientes
        clientsListener = firestore?.collection("negocios")?.document(negocioId)?.collection("clientes")
            ?.addSnapshotListener { snapshot, error ->
                if (error != null) {
                    Log.e(tag, "Error listening clientes", error)
                    _syncError.value = "No se pudieron sincronizar los clientes."
                    return@addSnapshotListener
                }
                val list = snapshot?.documents
                    ?.mapNotNull { it.toObject(Cliente::class.java)?.apply { id = it.id } }
                    ?.sortedWith(Alphabetical.comparator { it.fullName() })
                    ?: emptyList()
                _syncError.value = null
                _isLoadingData.value = false
                _clientes.value = list
            }

        // 3. Citas
        appointmentsListener = firestore?.collection("negocios")?.document(negocioId)?.collection("citas")
            ?.addSnapshotListener { snapshot, error ->
                if (error != null) {
                    Log.e(tag, "Error listening citas", error)
                    _syncError.value = "No se pudieron sincronizar las citas."
                    _citasLoaded.value = false
                    return@addSnapshotListener
                }
                val list = snapshot?.documents?.mapNotNull { it.toObject(Cita::class.java)?.apply { id = it.id } } ?: emptyList()
                _syncError.value = null
                _isLoadingData.value = false
                _citas.value = list
                _citasLoaded.value = true
            }

        // 4. Historial Financiero
        transactionsListener = firestore?.collection("negocios")?.document(negocioId)?.collection("historial")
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

        // 4b. Cierres de caja (un documento por día)
        cashClosesListener = firestore?.collection("negocios")?.document(negocioId)?.collection("cierres")
            ?.addSnapshotListener { snapshot, error ->
                if (error != null) {
                    Log.e(tag, "Error listening cierres", error)
                    _syncError.value = "No se pudieron sincronizar los cierres de caja."
                    return@addSnapshotListener
                }
                val list = snapshot?.documents
                    ?.mapNotNull { it.toObject(CierreCaja::class.java)?.apply { id = it.id } }
                    ?.sortedByDescending { it.fecha }
                    ?: emptyList()
                _syncError.value = null
                _isLoadingData.value = false
                _cierres.value = list
            }

        // 4c. Aperturas de caja (un documento por día)
        cashOpeningsListener = firestore?.collection("negocios")?.document(negocioId)?.collection("aperturas")
            ?.addSnapshotListener { snapshot, error ->
                if (error != null) {
                    Log.e(tag, "Error listening aperturas", error)
                    _syncError.value = "No se pudieron sincronizar las aperturas de caja."
                    return@addSnapshotListener
                }
                val list = snapshot?.documents
                    ?.mapNotNull { it.toObject(AperturaCaja::class.java)?.apply { id = it.id } }
                    ?.sortedByDescending { it.fecha }
                    ?: emptyList()
                _syncError.value = null
                _isLoadingData.value = false
                _aperturas.value = list
            }

        // 5. Personal (Empleados)
        employeesListener = firestore?.collection("negocios")?.document(negocioId)?.collection("personal")
            ?.addSnapshotListener { snapshot, error ->
                if (error != null) {
                    Log.e(tag, "Error listening personal", error)
                    _syncError.value = "No se pudo sincronizar el personal."
                    return@addSnapshotListener
                }
                val list = snapshot?.documents?.mapNotNull { it.toObject(Empleado::class.java)?.apply { id = it.id } } ?: emptyList()
                _syncError.value = null
                _isLoadingData.value = false
                _empleados.value = list.sortedWith(Alphabetical.comparator { it.fullName() })
            }

        // 5b. Servicios
        servicesListener = firestore?.collection("negocios")?.document(negocioId)?.collection("servicios")
            ?.addSnapshotListener { snapshot, error ->
                if (error != null) {
                    Log.e(tag, "Error listening servicios", error)
                    _syncError.value = "No se pudieron sincronizar los servicios."
                    return@addSnapshotListener
                }
                val list = snapshot?.documents?.mapNotNull { it.toObject(Servicio::class.java)?.apply { id = it.id } } ?: emptyList()
                _syncError.value = null
                _isLoadingData.value = false
                _servicios.value = list.sortedWith(Alphabetical.comparator { it.nombre })
            }

        // 6. Configurations
        configListener = firestore?.collection("negocios")?.document(negocioId)?.collection("configuracion")?.document("notificaciones")
            ?.addSnapshotListener { snapshot, error ->
                if (error != null) {
                    Log.e(tag, "Error listening config", error)
                    _syncError.value = "No se pudo sincronizar la configuración."
                    return@addSnapshotListener
                }
                if (snapshot?.exists() == true) {
                    val configObj = snapshot.toObject(SaaSConfig::class.java) ?: SaaSConfig()
                    // Configs created before the cash-close feature don't have
                    // cashMethods. Default to the method literally called
                    // "Efectivo" so the first close is not left without cash.
                    if (!snapshot.contains("cashMethods")) {
                        configObj.cashMethods = configObj.paymentMethods
                            .filter { it.equals("Efectivo", ignoreCase = true) }
                    }
                    _syncError.value = null
                    _isLoadingData.value = false
                    _config.value = configObj
                    _configLoaded.value = true
                } else {
                    // Create default
                    val defaultCfg = SaaSConfig()
                    firestore?.collection("negocios")?.document(negocioId)?.collection("configuracion")?.document("notificaciones")?.set(defaultCfg)
                        ?.addOnFailureListener { e ->
                            Log.e(tag, "Error creating default config", e)
                        }
                    _syncError.value = null
                    _isLoadingData.value = false
                    _config.value = defaultCfg
                    _configLoaded.value = true
                }
            }
    }

    private fun clearFirebaseListeners() {
        licenseListener?.remove()
        clientsListener?.remove()
        appointmentsListener?.remove()
        transactionsListener?.remove()
        cashClosesListener?.remove()
        cashOpeningsListener?.remove()
        employeesListener?.remove()
        servicesListener?.remove()
        configListener?.remove()
        licenseListener = null
        clientsListener = null
        appointmentsListener = null
        transactionsListener = null
        cashClosesListener = null
        cashOpeningsListener = null
        employeesListener = null
        servicesListener = null
        configListener = null
    }

    private fun negociosRef(negocioId: String) =
        firestore?.collection("negocios")?.document(negocioId)
            ?: throw IllegalStateException("Firestore no disponible")

    // --- OPERATIONS (SUSPEND: throw on failure so the UI never reports fake success) ---

    suspend fun forceRefreshLicense() {
        val negocioId = _activeNegocioId.value ?: return
        val doc = negociosRef(negocioId).get().await()
        if (doc.exists()) {
            val negocio = doc.toObject(Negocio::class.java)
            _negocioInfo.value = negocio
            if (negocio != null) startupCache.saveLicense(negocioId, negocio)
        }
    }

    // CLIENTES
    suspend fun addCliente(cliente: Cliente): String {
        val negocioId = activeNegocioIdOrThrow()
        val docRef = negociosRef(negocioId).collection("clientes").document()
        val toSave = cliente.copy(id = docRef.id)
        docRef.set(toSave).await()
        // Optimistic local insert so the UI reflects the new client immediately,
        // without waiting for the realtime listener to (re)deliver the snapshot.
        upsertClienteLocal(toSave)
        return docRef.id
    }

    // Idempotent: ignores the client if the listener already delivered it.
    private fun upsertClienteLocal(cliente: Cliente) {
        if (_clientes.value.none { it.id == cliente.id }) {
            _clientes.value = (_clientes.value + cliente)
                .sortedWith(Alphabetical.comparator { it.fullName() })
        }
    }

    suspend fun updateCliente(cliente: Cliente) {
        val negocioId = activeNegocioIdOrThrow()
        negociosRef(negocioId).collection("clientes").document(cliente.id).set(cliente).await()
    }

    suspend fun deleteCliente(clienteId: String) {
        val negocioId = activeNegocioIdOrThrow()
        negociosRef(negocioId).collection("clientes").document(clienteId).delete().await()
    }

    // CITAS
    suspend fun addCita(cita: Cita): String {
        val negocioId = activeNegocioIdOrThrow()
        val uniqueId = UUID.randomUUID().toString()
        val toSave = cita.copy(id = uniqueId, timestamp = System.currentTimeMillis())
        negociosRef(negocioId).collection("citas").document(uniqueId).set(toSave).await()
        return uniqueId
    }

    suspend fun updateCita(cita: Cita) {
        val negocioId = activeNegocioIdOrThrow()
        negociosRef(negocioId).collection("citas").document(cita.id).set(cita).await()
    }

    suspend fun deleteCita(citaId: String) {
        val negocioId = activeNegocioIdOrThrow()
        negociosRef(negocioId).collection("citas").document(citaId).delete().await()
    }

    // TRANSACCIONES
    suspend fun addTransaccion(transaccion: Transaccion): String {
        val negocioId = activeNegocioIdOrThrow()
        val ts = if (transaccion.timestamp == 0L) System.currentTimeMillis() else transaccion.timestamp
        val docRef = negociosRef(negocioId).collection("historial").document()
        val toSave = transaccion.copy(id = docRef.id, timestamp = ts)
        docRef.set(toSave).await()
        return docRef.id
    }

    suspend fun deleteTransaccion(id: String) {
        val negocioId = activeNegocioIdOrThrow()
        negociosRef(negocioId).collection("historial").document(id).delete().await()
    }

    // CIERRES DE CAJA (document id = fecha yyyy-MM-dd)
    suspend fun saveCierre(cierre: CierreCaja) {
        val negocioId = activeNegocioIdOrThrow()
        val toSave = cierre.copy(id = cierre.fecha)
        negociosRef(negocioId).collection("cierres").document(cierre.fecha).set(toSave).await()
        _cierres.value = (_cierres.value.filterNot { it.fecha == cierre.fecha } + toSave)
            .sortedByDescending { it.fecha }
    }

    suspend fun deleteCierre(fecha: String) {
        val negocioId = activeNegocioIdOrThrow()
        negociosRef(negocioId).collection("cierres").document(fecha).delete().await()
        _cierres.value = _cierres.value.filterNot { it.fecha == fecha }
    }

    // APERTURAS DE CAJA (document id = fecha yyyy-MM-dd)
    suspend fun saveApertura(apertura: AperturaCaja) {
        val negocioId = activeNegocioIdOrThrow()
        val toSave = apertura.copy(id = apertura.fecha)
        negociosRef(negocioId).collection("aperturas").document(apertura.fecha).set(toSave).await()
        _aperturas.value = (_aperturas.value.filterNot { it.fecha == apertura.fecha } + toSave)
            .sortedByDescending { it.fecha }
    }

    // EMPLEADOS
    suspend fun addEmpleado(empleado: Empleado): String {
        val negocioId = activeNegocioIdOrThrow()
        val docRef = negociosRef(negocioId).collection("personal").document()
        val toSave = empleado.copy(id = docRef.id)
        docRef.set(toSave).await()
        return docRef.id
    }

    suspend fun updateEmpleado(empleado: Empleado) {
        val negocioId = activeNegocioIdOrThrow()
        negociosRef(negocioId).collection("personal").document(empleado.id).set(empleado).await()
    }

    suspend fun deleteEmpleado(empleadoId: String) {
        val negocioId = activeNegocioIdOrThrow()
        negociosRef(negocioId).collection("personal").document(empleadoId).delete().await()
    }

    // SERVICIOS
    suspend fun addServicio(servicio: Servicio): String {
        val negocioId = activeNegocioIdOrThrow()
        val docRef = negociosRef(negocioId).collection("servicios").document()
        val toSave = servicio.copy(id = docRef.id)
        docRef.set(toSave).await()
        return docRef.id
    }

    suspend fun updateServicio(servicio: Servicio) {
        val negocioId = activeNegocioIdOrThrow()
        negociosRef(negocioId).collection("servicios").document(servicio.id).set(servicio).await()
    }

    suspend fun deleteServicio(servicioId: String) {
        val negocioId = activeNegocioIdOrThrow()
        negociosRef(negocioId).collection("servicios").document(servicioId).delete().await()
    }

    // CONFIGURACION
    suspend fun updateConfig(configObj: SaaSConfig) {
        val negocioId = activeNegocioIdOrThrow()
        negociosRef(negocioId).collection("configuracion").document("notificaciones").set(configObj).await()
    }

    /**
     * Actualiza solo el acento. Se usa un update parcial para no pisar cambios
     * de otros campos que otra persona del negocio haya hecho desde otro equipo.
     */
    suspend fun updateThemeAccent(accentKey: String) {
        val negocioId = activeNegocioIdOrThrow()
        negociosRef(negocioId)
            .collection("configuracion")
            .document("notificaciones")
            .update("themeAccent", accentKey)
            .await()
    }

    private companion object {
        /** Si la lectura del rol tarda más, se entra como dueña y se revalida. */
        const val ADMIN_CHECK_TIMEOUT_MS = 7_000L
    }
}

// Resolves whether the signed-in account is an admin (business selector screen)
// or a regular owner (direct access to their own tenant).
enum class AdminCheckState {
    PENDING,
    CHECKING,
    DONE,
}
