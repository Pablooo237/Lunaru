package com.lunaru.controlfinanciero.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.lunaru.controlfinanciero.ui.components.AppToastHost
import com.lunaru.controlfinanciero.ui.components.AppTopBar
import com.lunaru.controlfinanciero.ui.components.CollectAppEvents
import com.lunaru.controlfinanciero.ui.components.DatePickerDialogCustom
import com.lunaru.controlfinanciero.ui.components.rememberToastState
import com.lunaru.controlfinanciero.ui.theme.AppTheme
import com.lunaru.controlfinanciero.viewmodel.CajaVista
import com.lunaru.controlfinanciero.viewmodel.SaaSViewModel

@Composable
fun CajaScreen(viewModel: SaaSViewModel) {
    val vista by viewModel.cajaVista.collectAsState()
    val fecha by viewModel.cajaFecha.collectAsState()
    val isAdmin by viewModel.isAdmin.collectAsState()
    val toastState = rememberToastState()
    var showDatePicker by rememberSaveable { mutableStateOf(false) }

    CollectAppEvents(viewModel, toastState)

    Box(modifier = Modifier.fillMaxSize()) {
        Scaffold(
            modifier = Modifier
                .fillMaxSize()
                .testTag("caja_screen"),
            containerColor = MaterialTheme.colorScheme.background,
            topBar = {
                AppTopBar(title = "Caja")
            },
        ) { innerPadding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .padding(horizontal = 16.dp),
            ) {
                Spacer(modifier = Modifier.height(8.dp))

                if (isAdmin) {
                    AdminReadOnlyBanner()
                    Spacer(modifier = Modifier.height(10.dp))
                }

                CajaModeSelector(
                    vista = vista,
                    onVista = { viewModel.setCajaVista(it) },
                )

                Spacer(modifier = Modifier.height(4.dp))

                CajaPeriodNavigator(
                    vista = vista,
                    fecha = fecha,
                    onPrev = { viewModel.moverCaja(-1) },
                    onNext = { viewModel.moverCaja(1) },
                    onToday = { viewModel.irAHoyCaja() },
                    onPickDate = { showDatePicker = true },
                )

                Spacer(modifier = Modifier.height(8.dp))

                when (vista) {
                    CajaVista.DIA -> CajaDiaView(
                        viewModel = viewModel,
                        fecha = fecha,
                        isAdmin = isAdmin,
                        modifier = Modifier.weight(1f),
                    )
                    CajaVista.SEMANA -> CajaSemanaView(
                        viewModel = viewModel,
                        fecha = fecha,
                        modifier = Modifier.weight(1f),
                    )
                    CajaVista.MES -> CajaMesView(
                        viewModel = viewModel,
                        fecha = fecha,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }

        if (showDatePicker) {
            DatePickerDialogCustom(
                initialDateStr = fecha,
                onDateSelected = { selected ->
                    viewModel.setCajaFecha(selected)
                    showDatePicker = false
                },
                onDismiss = { showDatePicker = false },
            )
        }

        AppToastHost(toastState)
    }
}

@Composable
private fun AdminReadOnlyBanner() {
    Surface(
        color = MaterialTheme.colorScheme.surfaceVariant,
        shape = RoundedCornerShape(AppTheme.dimens.cardRadius),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
        ) {
            androidx.compose.foundation.layout.Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(
                    imageVector = Icons.Outlined.Lock,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = "Modo revisión: solo lectura",
                    style = AppTheme.typography.cardTitle,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }
            Text(
                text = "Podés consultar la caja, pero no cerrar ni reabrir cierres.",
                style = AppTheme.typography.meta,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
