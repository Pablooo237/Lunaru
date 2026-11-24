package com.lunaru.controlfinanciero.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import com.lunaru.controlfinanciero.viewmodel.AppEvent
import com.lunaru.controlfinanciero.viewmodel.SaaSViewModel

/**
 * Suscripción única a los eventos de UI del ViewModel.
 * Dibuja cada evento en el [ToastState] (toast superior verde/rojo).
 */
@Composable
fun CollectAppEvents(
    viewModel: SaaSViewModel,
    toastState: ToastState,
) {
    LaunchedEffect(viewModel, toastState) {
        viewModel.events.collect { event ->
            when (event) {
                is AppEvent.Success -> toastState.show(event.message, isError = false)
                is AppEvent.Error -> toastState.show(event.message, isError = true)
            }
        }
    }
}
