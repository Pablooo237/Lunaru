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
import com.lunaru.controlfinanciero.ui.components.ConfirmDeleteDialog
import com.lunaru.controlfinanciero.ui.components.BadgeTone
import com.lunaru.controlfinanciero.ui.components.StatusBadge
import com.lunaru.controlfinanciero.ui.components.EmptyState
import com.lunaru.controlfinanciero.ui.components.ListRow
import com.lunaru.controlfinanciero.ui.components.SectionHeader
import com.lunaru.controlfinanciero.ui.components.appTextFieldColors
import com.lunaru.controlfinanciero.ui.theme.AppTheme
import com.lunaru.controlfinanciero.viewmodel.SaaSViewModel
import com.lunaru.controlfinanciero.ui.components.AppDialog
import com.lunaru.controlfinanciero.ui.components.ShimmerList
import kotlinx.coroutines.launch
import java.text.NumberFormat
import java.util.*
import androidx.compose.foundation.isSystemInDarkTheme

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PagosTabContent(viewModel: SaaSViewModel) {
    val localConfig by viewModel.config.collectAsState()
    val isLoadingData by viewModel.isLoadingData.collectAsState()
    val isAdmin by viewModel.isAdmin.collectAsState()
    val paymentMethods = localConfig.paymentMethods
    val cashMethods = localConfig.cashMethods

    var showAddDialog by remember { mutableStateOf(false) }
    var newMethod by remember { mutableStateOf("") }
    var methodToDelete by remember { mutableStateOf<String?>(null) }

    val mainTextColor = MaterialTheme.colorScheme.onSurface
    val secondaryTextColor = MaterialTheme.colorScheme.onSurfaceVariant
    val borderColor = MaterialTheme.colorScheme.outlineVariant

    Column(modifier = Modifier.fillMaxSize()) {
        SectionHeader(
            title = "Métodos de Pago",
            subtitle = "Total: ${paymentMethods.size} · estrella = efectivo",
            actionLabel = if (isAdmin) null else "Nuevo",
            onAction = {
                newMethod = ""
                showAddDialog = true
            },
        )

        Spacer(modifier = Modifier.height(AppTheme.dimens.itemSpacing))

        if (paymentMethods.isEmpty()) {
            if (isLoadingData) {
                ShimmerList()
            } else {
                EmptyState(
                    icon = Icons.Outlined.CreditCard,
                    message = "No hay métodos de pago configurados.\nAgrega el primero con “Nuevo”.",
                )
            }
        } else {
            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(AppTheme.dimens.itemSpacing),
                modifier = Modifier.fillMaxSize()
            ) {
                items(paymentMethods) { method ->
                    val esEfectivo = cashMethods.any { it.equals(method, ignoreCase = true) }
                    ListRow(
                        modifier = Modifier.animateItem(),
                        title = method,
                        titleTrailing = {
                            if (esEfectivo) {
                                StatusBadge(text = "EFECTIVO", tone = BadgeTone.Primary)
                            }
                        },
                        trailing = {
                            if (!isAdmin) {
                                IconButton(onClick = { viewModel.toggleCashMethod(method) }) {
                                    Icon(
                                        imageVector = if (esEfectivo) Icons.Filled.Star else Icons.Filled.StarBorder,
                                        contentDescription = if (esEfectivo) {
                                            "Quitar $method del arqueo de caja"
                                        } else {
                                            "Marcar $method como efectivo"
                                        },
                                        tint = if (esEfectivo) {
                                            MaterialTheme.colorScheme.primary
                                        } else {
                                            MaterialTheme.colorScheme.onSurfaceVariant
                                        },
                                    )
                                }
                            }
                        },
                        onDelete = { methodToDelete = method },
                        readOnly = isAdmin,
                    )
                }
            }
        }
    }

    if (showAddDialog) {
        AppDialog(onDismissRequest = { showAddDialog = false }) {
            Card(
                shape = RoundedCornerShape(AppTheme.dimens.dialogRadius),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                modifier = Modifier
                    .widthIn(max = 520.dp)
                    .fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text("Nuevo Método de Pago", fontWeight = FontWeight.Bold, fontSize = 16.sp, color = mainTextColor)
                    OutlinedTextField(
                        value = newMethod,
                        onValueChange = { newMethod = it },
                        label = { Text("Nombre del Método") },
                        keyboardOptions = KeyboardOptions(
                            capitalization = KeyboardCapitalization.Words,
                            imeAction = ImeAction.Done,
                        ),
                        colors = appTextFieldColors(),
                        shape = RoundedCornerShape(12.dp),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        OutlinedButton(
                            onClick = { showAddDialog = false },
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = secondaryTextColor),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp),
                        ) {
                            Text("Cancelar")
                        }
                        Button(
                            onClick = {
                                if (newMethod.isNotBlank()) {
                                    val newList = paymentMethods + newMethod
                                    viewModel.saveConfig(
                                        localConfig.corteHour,
                                        localConfig.nightNotifyHour,
                                        localConfig.hoursAhead,
                                        localConfig.whatsappTemplate,
                                        newList,
                                        localConfig.expenseCategories,
                                        localConfig.appointmentWhatsappCopy
                                    )
                                    showAddDialog = false
                                }
                            },
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                            modifier = Modifier
                                .weight(1.2f)
                                .height(48.dp),
                        ) {
                            Text("Guardar", color = MaterialTheme.colorScheme.onPrimary)
                        }
                    }
                }
            }
        }
    }

    if (methodToDelete != null) {
        ConfirmDeleteDialog(
            message = "¿Deseas eliminar el método de pago $methodToDelete?",
            onConfirm = {
                val newList = paymentMethods.filter { it != methodToDelete }
                viewModel.saveConfig(localConfig.corteHour, localConfig.nightNotifyHour, localConfig.hoursAhead, localConfig.whatsappTemplate, newList, localConfig.expenseCategories, localConfig.appointmentWhatsappCopy)
                methodToDelete = null
            },
            onDismiss = { methodToDelete = null }
        )
    }
}
