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
fun GastosTabContent(viewModel: SaaSViewModel) {
    val localConfig by viewModel.config.collectAsState()
    val isLoadingData by viewModel.isLoadingData.collectAsState()
    val isAdmin by viewModel.isAdmin.collectAsState()
    val categories = localConfig.expenseCategories

    var showAddDialog by remember { mutableStateOf(false) }
    var newCategory by remember { mutableStateOf("") }
    var categoryToDelete by remember { mutableStateOf<String?>(null) }

    val mainTextColor = MaterialTheme.colorScheme.onSurface
    val secondaryTextColor = MaterialTheme.colorScheme.onSurfaceVariant
    val borderColor = MaterialTheme.colorScheme.outlineVariant

    Column(modifier = Modifier.fillMaxSize()) {
        SectionHeader(
            title = "Categorías de Gastos",
            subtitle = "Total: ${categories.size}",
            actionLabel = if (isAdmin) null else "Nuevo",
            onAction = {
                newCategory = ""
                showAddDialog = true
            },
        )

        Spacer(modifier = Modifier.height(AppTheme.dimens.itemSpacing))

        if (categories.isEmpty()) {
            if (isLoadingData) {
                ShimmerList()
            } else {
                EmptyState(
                    icon = Icons.Outlined.Category,
                    message = "No hay categorías de gastos configuradas.",
                )
            }
        } else {
            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(AppTheme.dimens.itemSpacing),
                modifier = Modifier.fillMaxSize()
            ) {
                items(categories) { cat ->
                    ListRow(
                        modifier = Modifier.animateItem(),
                        title = cat,
                        trailing = {
                            if (cat == "Personal") {
                                Icon(
                                    imageVector = Icons.Default.Lock,
                                    contentDescription = "Protegido",
                                    tint = secondaryTextColor.copy(alpha = 0.6f),
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        },
                        onDelete = if (cat != "Personal") ({ categoryToDelete = cat }) else null,
                        readOnly = isAdmin,
                    )
                }
            }
        }
    }

    if (showAddDialog) {
        AppDialog(onDismissRequest = { showAddDialog = false }) {
            Card(
                shape = RoundedCornerShape(24.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                modifier = Modifier
                    .widthIn(max = 520.dp)
                    .fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text("Nueva Categoría de Gasto", fontWeight = FontWeight.Bold, fontSize = 16.sp, color = mainTextColor)
                    OutlinedTextField(
                        value = newCategory,
                        onValueChange = { newCategory = it },
                        label = { Text("Nombre de la Categoría") },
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
                                if (newCategory.isNotBlank()) {
                                    val newList = categories + newCategory
                                    viewModel.saveConfig(
                                        localConfig.corteHour,
                                        localConfig.nightNotifyHour,
                                        localConfig.hoursAhead,
                                        localConfig.whatsappTemplate,
                                        localConfig.paymentMethods,
                                        newList,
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

    if (categoryToDelete != null) {
        ConfirmDeleteDialog(
            message = "¿Deseas eliminar la categoría de gasto $categoryToDelete?",
            onConfirm = {
                if (categoryToDelete != "Personal") {
                    val newList = categories.filter { it != categoryToDelete }
                    viewModel.saveConfig(localConfig.corteHour, localConfig.nightNotifyHour, localConfig.hoursAhead, localConfig.whatsappTemplate, localConfig.paymentMethods, newList, localConfig.appointmentWhatsappCopy)
                }
                categoryToDelete = null
            },
            onDismiss = { categoryToDelete = null }
        )
    }
}
