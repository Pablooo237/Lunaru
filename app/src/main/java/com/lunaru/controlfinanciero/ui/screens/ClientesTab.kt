package com.lunaru.controlfinanciero.ui.screens

import androidx.compose.animation.*
import androidx.compose.animation.AnimatedVisibility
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
fun ClientesTabContent(viewModel: SaaSViewModel) {
    val clients by viewModel.clientes.collectAsState()
    val isLoadingData by viewModel.isLoadingData.collectAsState()
    val isAdmin by viewModel.isAdmin.collectAsState()

    var showAddClientDialog by remember { mutableStateOf(false) }
    var editTargetClient by remember { mutableStateOf<Cliente?>(null) }
    var clientToDelete by remember { mutableStateOf<Cliente?>(null) }
    var cliName by remember { mutableStateOf("") }
    var cliLastName by remember { mutableStateOf("") }
    var cliCell by remember { mutableStateOf("") }

    var duplicateError by remember { mutableStateOf(false) }

    val cardBgColor = MaterialTheme.colorScheme.surface
    val isDark = cardBgColor.luminance() < 0.5f
    val mainTextColor = MaterialTheme.colorScheme.onSurface
    val secondaryTextColor = MaterialTheme.colorScheme.onSurfaceVariant
    val borderColor = MaterialTheme.colorScheme.outlineVariant

    Column(modifier = Modifier.fillMaxSize()) {
        SectionHeader(
            title = "Clientes Registrados",
            subtitle = "Total: ${clients.size}",
            actionLabel = if (isAdmin) null else "Nuevo",
            onAction = {
                cliName = ""
                cliLastName = ""
                cliCell = ""
                editTargetClient = null
                duplicateError = false
                showAddClientDialog = true
            },
        )

        Spacer(modifier = Modifier.height(AppTheme.dimens.itemSpacing))

        if (clients.isEmpty()) {
            if (isLoadingData) {
                ShimmerList()
            } else {
                EmptyState(
                    icon = Icons.Outlined.People,
                    message = "No hay clientes registrados aún.\nRegistra a tu primera clienta con “Nuevo”.",
                )
            }
        } else {
            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(AppTheme.dimens.itemSpacing),
                modifier = Modifier.fillMaxSize()
            ) {
                items(clients) { client ->
                    ListRow(
                        modifier = Modifier.animateItem(),
                        title = client.fullName(),
                        subtitle = {
                            Text(
                                "Celular: ${client.celular}",
                                style = AppTheme.typography.meta,
                                color = secondaryTextColor,
                                modifier = Modifier.padding(top = 2.dp)
                            )
                        },
                        onEdit = {
                            editTargetClient = client
                            cliName = client.nombre
                            cliLastName = client.apellido
                            cliCell = client.celular
                            showAddClientDialog = true
                        },
                        onDelete = { clientToDelete = client },
                        readOnly = isAdmin,
                    )
                }
            }
        }
    }

    if (showAddClientDialog) {
        val isEditing = editTargetClient != null
        AppDialog(onDismissRequest = {
            showAddClientDialog = false
            editTargetClient = null
        }) {
            Card(
                shape = RoundedCornerShape(AppTheme.dimens.dialogRadius),
                colors = CardDefaults.cardColors(containerColor = cardBgColor),
                modifier = Modifier
                    .widthIn(max = 520.dp)
                    .fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = if (isEditing) "Editar Datos de Clienta" else "Agregar Nueva Clienta",
                        fontWeight = FontWeight.Bold,
                        fontSize = 16.sp,
                        color = mainTextColor
                    )

                    OutlinedTextField(
                        value = cliName,
                        onValueChange = { cliName = it },
                        label = { Text("Nombre") },
                        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words, imeAction = ImeAction.Next),
                        colors = appTextFieldColors(),
                        shape = RoundedCornerShape(AppTheme.dimens.fieldRadius),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    OutlinedTextField(
                        value = cliLastName,
                        onValueChange = { cliLastName = it },
                        label = { Text("Apellido") },
                        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words, imeAction = ImeAction.Next),
                        colors = appTextFieldColors(),
                        shape = RoundedCornerShape(AppTheme.dimens.fieldRadius),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    OutlinedTextField(
                        value = cliCell,
                        onValueChange = { cliCell = it },
                        label = { Text("Número Celular") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone, imeAction = ImeAction.Done),
                        colors = appTextFieldColors(),
                        shape = RoundedCornerShape(AppTheme.dimens.fieldRadius),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    AnimatedVisibility(visible = duplicateError) {
                        Surface(
                            color = MaterialTheme.colorScheme.errorContainer,
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(Icons.Default.Error, null, tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(16.dp))
                                Text(
                                    "Este cliente ya se encuentra registrado con estos datos.",
                                    color = MaterialTheme.colorScheme.onErrorContainer,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        OutlinedButton(
                            onClick = {
                                showAddClientDialog = false
                                editTargetClient = null
                                duplicateError = false
                            },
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
                                if (cliName.isNotBlank() && cliLastName.isNotBlank() && cliCell.isNotBlank()) {
                                    duplicateError = false
                                    if (isEditing) {
                                        viewModel.updateCliente(editTargetClient!!.copy(nombre = cliName, apellido = cliLastName, celular = cliCell))
                                        showAddClientDialog = false
                                        editTargetClient = null
                                    } else {
                                        viewModel.saveCliente(
                                            cliName,
                                            cliLastName,
                                            cliCell,
                                            onAlreadyExists = {
                                                duplicateError = true
                                            },
                                            onSuccess = {
                                                duplicateError = false
                                                showAddClientDialog = false
                                                editTargetClient = null
                                            }
                                        )
                                    }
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

    if (clientToDelete != null) {
        ConfirmDeleteDialog(
            message = "¿Deseas eliminar a ${clientToDelete?.fullName()}?",
            onConfirm = {
                viewModel.deleteCliente(clientToDelete!!.id)
                clientToDelete = null
            },
            onDismiss = { clientToDelete = null }
        )
    }
}
