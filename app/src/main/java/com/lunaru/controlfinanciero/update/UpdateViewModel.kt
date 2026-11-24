package com.lunaru.controlfinanciero.update

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.lunaru.controlfinanciero.BuildConfig
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.io.File

enum class UpdatePhase {
    IDLE,
    CHECKING,
    AVAILABLE,
    DOWNLOADING,
    AWAITING_PERMISSION,
    INSTALLING,
    ERROR,
}

data class UpdateUiState(
    val phase: UpdatePhase = UpdatePhase.IDLE,
    val info: UpdateInfo? = null,
    val progress: Float = 0f,
    val message: String? = null,
) {
    /** True when the update dialog must be shown and block the app. */
    val shouldBlock: Boolean
        get() = phase == UpdatePhase.AVAILABLE ||
            phase == UpdatePhase.DOWNLOADING ||
            phase == UpdatePhase.AWAITING_PERMISSION ||
            phase == UpdatePhase.INSTALLING ||
            phase == UpdatePhase.ERROR
}

/**
 * Drives the mandatory in-app update flow: check on launch, download, and install.
 *
 * The check runs once per process. If it fails (offline / not configured) the app is
 * NOT blocked, so a client is never locked out by a transient network problem.
 */
class UpdateViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = AppUpdateRepository()
    private val _state = MutableStateFlow(UpdateUiState())
    val state: StateFlow<UpdateUiState> = _state.asStateFlow()

    private var downloadedApk: File? = null
    private var checked = false

    init {
        viewModelScope.launch {
            UpdateEvents.events.collect { event ->
                when (event) {
                    is UpdateEvent.Installed ->
                        _state.value = UpdateUiState(phase = UpdatePhase.IDLE)

                    is UpdateEvent.Failed ->
                        _state.value = _state.value.copy(
                            phase = UpdatePhase.ERROR,
                            message = event.message,
                        )
                }
            }
        }
    }

    fun checkForUpdate(force: Boolean = false) {
        // Debug builds are signed with the debug key and updated from Android Studio;
        // they must never be prompted to install the release APK (signature mismatch).
        if (BuildConfig.DEBUG) return
        if (checked && !force) return
        checked = true
        viewModelScope.launch {
            _state.value = UpdateUiState(phase = UpdatePhase.CHECKING)
            val latest = repository.fetchLatestRelease()
            if (latest == null) {
                _state.value = UpdateUiState(phase = UpdatePhase.IDLE)
                return@launch
            }
            _state.value = if (latest.versionCode > BuildConfig.VERSION_CODE) {
                UpdateUiState(phase = UpdatePhase.AVAILABLE, info = latest)
            } else {
                UpdateUiState(phase = UpdatePhase.IDLE)
            }
        }
    }

    /** Downloads the APK if needed and proceeds to install. */
    fun startUpdate() {
        val info = _state.value.info ?: return
        viewModelScope.launch {
            try {
                val file = downloadedApk ?: run {
                    _state.value = _state.value.copy(
                        phase = UpdatePhase.DOWNLOADING,
                        progress = 0f,
                        message = null,
                    )
                    UpdateInstaller.downloadApk(getApplication(), info.apkUrl) { p ->
                        _state.value = _state.value.copy(progress = p)
                    }.also { downloadedApk = it }
                }
                proceedToInstall(file)
            } catch (e: Exception) {
                _state.value = _state.value.copy(
                    phase = UpdatePhase.ERROR,
                    message = e.message ?: "Error al descargar la actualización.",
                )
            }
        }
    }

    private fun proceedToInstall(file: File) {
        if (UpdateInstaller.needsInstallPermission(getApplication())) {
            _state.value = _state.value.copy(phase = UpdatePhase.AWAITING_PERMISSION)
            return
        }
        _state.value = _state.value.copy(phase = UpdatePhase.INSTALLING)
        try {
            UpdateInstaller.install(getApplication(), file)
        } catch (e: Exception) {
            _state.value = _state.value.copy(
                phase = UpdatePhase.ERROR,
                message = e.message ?: "No se pudo iniciar la instalación.",
            )
        }
    }

    /** Called after the user returns from the "install unknown apps" settings screen. */
    fun onPermissionResult() {
        if (_state.value.phase != UpdatePhase.AWAITING_PERMISSION) return
        if (UpdateInstaller.needsInstallPermission(getApplication())) {
            _state.value = _state.value.copy(
                message = "Debes permitir la instalación para continuar.",
            )
            return
        }
        val file = downloadedApk ?: return
        proceedToInstall(file)
    }

    fun retry() {
        downloadedApk = null
        startUpdate()
    }
}
