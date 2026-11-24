package com.lunaru.controlfinanciero.update

import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow

/** Result events emitted by [InstallResultReceiver] and observed by the UI layer. */
sealed interface UpdateEvent {
    data object Installed : UpdateEvent
    data class Failed(val message: String) : UpdateEvent
}

/**
 * In-process event bus for install results. The receiver runs in the app process
 * (explicit PendingIntent), so a shared flow is enough to reach the ViewModel.
 */
object UpdateEvents {
    private val _events = MutableSharedFlow<UpdateEvent>(extraBufferCapacity = 1)
    val events: SharedFlow<UpdateEvent> = _events

    fun emit(event: UpdateEvent) {
        _events.tryEmit(event)
    }
}
