package com.lunaru.controlfinanciero.ui.screens

import androidx.compose.animation.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.*
import androidx.compose.material.icons.filled.*
import androidx.core.graphics.toColorInt
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.lunaru.controlfinanciero.data.*
import com.lunaru.controlfinanciero.ui.components.appTextFieldColors
import com.lunaru.controlfinanciero.viewmodel.SaaSViewModel
import com.lunaru.controlfinanciero.ui.components.AppTopBar
import com.lunaru.controlfinanciero.ui.components.CollectAppEvents
import com.lunaru.controlfinanciero.ui.components.AppToastHost
import com.lunaru.controlfinanciero.ui.components.rememberToastState
import kotlinx.coroutines.launch
import java.text.NumberFormat
import java.util.*
import androidx.compose.foundation.isSystemInDarkTheme

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ConfiguracionScreen(
    viewModel: SaaSViewModel,
    modifier: Modifier = Modifier
) {
    var selectedSettingTab by rememberSaveable { mutableIntStateOf(0) }
    val settingTabs = listOf(
        "Personal" to Icons.Default.People,
        "Clientes" to Icons.Default.Face,
        "Servicios" to Icons.AutoMirrored.Filled.ListAlt,
        "Pagos" to Icons.Default.Payment,
        "Gastos" to Icons.AutoMirrored.Filled.TrendingDown,
        "Notificaciones" to Icons.Default.Notifications,
        "Temas" to Icons.Default.Palette
    )

    val bgColor = MaterialTheme.colorScheme.background
    val mainTextColor = MaterialTheme.colorScheme.onSurface
    val secondaryTextColor = MaterialTheme.colorScheme.onSurfaceVariant

    val toastState = rememberToastState()
    var showLogoutDialog by remember { mutableStateOf(false) }
    val isAdmin by viewModel.isAdmin.collectAsState()

    // Surface confirmed write results (success + error) from the ViewModel.
    CollectAppEvents(viewModel, toastState)

    if (showLogoutDialog) {
        AlertDialog(
            onDismissRequest = { showLogoutDialog = false },
            title = { Text("Cerrar Sesión") },
            text = { Text("¿Estás segura de que deseas cerrar sesión?") },
            confirmButton = {
                TextButton(
                    onClick = {
                        showLogoutDialog = false
                        viewModel.logout()
                    },
                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)
                ) {
                    Text("Cerrar Sesión")
                }
            },
            dismissButton = {
                TextButton(onClick = { showLogoutDialog = false }) {
                    Text("Cancelar")
                }
            }
        )
    }

    Box(modifier = modifier.fillMaxSize()) {
    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = bgColor,
        topBar = {
            AppTopBar(
                title = "Panel de Gestión",
                actions = {
                    // Admin: back to the business selector without signing out.
                    if (isAdmin) {
                        TextButton(onClick = { viewModel.backToSelector() }) {
                            Icon(
                                imageVector = Icons.Default.SwapHoriz,
                                contentDescription = "Cambiar negocio",
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Cambiar",
                                fontSize = 13.sp,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }

                    TextButton(onClick = { showLogoutDialog = true }) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ExitToApp,
                            contentDescription = "Cerrar sesión",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Salir",
                            fontSize = 13.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(bgColor)
                .padding(innerPadding)
        ) {
            // Horizontal tabs selector
            ScrollableTabRow(
                selectedTabIndex = selectedSettingTab,
                containerColor = bgColor,
                contentColor = MaterialTheme.colorScheme.primary,
                edgePadding = 16.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                settingTabs.forEachIndexed { index, (label, icon) ->
                    Tab(
                        selected = selectedSettingTab == index,
                        onClick = { selectedSettingTab = index },
                        text = { Text(label, fontWeight = FontWeight.Bold, fontSize = 12.sp, color = if (selectedSettingTab == index) MaterialTheme.colorScheme.primary else secondaryTextColor) },
                        icon = { Icon(icon, contentDescription = label, tint = if (selectedSettingTab == index) MaterialTheme.colorScheme.primary else secondaryTextColor, modifier = Modifier.size(18.dp)) }
                    )
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .padding(16.dp)
            ) {
                when (selectedSettingTab) {
                    0 -> PersonalTabContent(viewModel)
                    1 -> ClientesTabContent(viewModel)
                    2 -> ServiciosTabContent(viewModel)
                    3 -> PagosTabContent(viewModel)
                    4 -> GastosTabContent(viewModel)
                    5 -> NotificacionesTabContent(viewModel)
                    6 -> TemasTabContent(viewModel)
                }
            }
        }
    }

    AppToastHost(toastState)
    }
}

// --- SUB-TAB: PERSONAL (EMPLOYEES) ---
