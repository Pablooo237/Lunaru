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
import kotlinx.coroutines.launch
import java.text.NumberFormat
import java.util.*
import androidx.compose.foundation.isSystemInDarkTheme

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ClientesTabContent(viewModel: SaaSViewModel) {
    val clients by viewModel.clientes.collectAsState()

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
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text("Clientes Registrados", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = mainTextColor)
                Text("Total: ${clients.size}", fontSize = 13.sp, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Medium)
            }
            Button(
                onClick = {
                    cliName = ""
                    cliLastName = ""
                    cliCell = ""
                    editTargetClient = null
                    duplicateError = false
                    showAddClientDialog = true
                },
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                shape = RoundedCornerShape(12.dp)
            ) {
                Icon(Icons.Default.Add, "Agregar", tint = Color.White)
                Spacer(modifier = Modifier.width(4.dp))
                Text("Nuevo", color = Color.White)
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        if (clients.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text("No hay clientes registrados aún.", color = secondaryTextColor)
            }
        } else {
            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                items(clients) { client ->
                    Card(
                        shape = RoundedCornerShape(24.dp),
                        colors = CardDefaults.cardColors(containerColor = cardBgColor),
                        border = BorderStroke(1.dp, borderColor),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text(client.fullName(), fontWeight = FontWeight.Bold, color = mainTextColor)
                                Text("Celular: ${client.celular}", fontSize = 12.sp, color = secondaryTextColor, modifier = Modifier.padding(top = 2.dp))
                            }

                            Row {
                                IconButton(onClick = {
                                    editTargetClient = client
                                    cliName = client.nombre
                                    cliLastName = client.apellido
                                    cliCell = client.celular
                                    showAddClientDialog = true
                                }) {
                                    Icon(Icons.Default.Edit, "Editar", tint = secondaryTextColor)
                                }
                                IconButton(onClick = { clientToDelete = client }) {
                                    Icon(Icons.Default.Delete, "Eliminar", tint = Color(0xFFEF4444))
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAddClientDialog) {
        val isEditing = editTargetClient != null
        Dialog(onDismissRequest = {
            showAddClientDialog = false
            editTargetClient = null
        }) {
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = cardBgColor),
                modifier = Modifier.fillMaxWidth()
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
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    )

                    OutlinedTextField(
                        value = cliLastName,
                        onValueChange = { cliLastName = it },
                        label = { Text("Apellido") },
                        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words, imeAction = ImeAction.Next),
                        colors = appTextFieldColors(),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    )

                    OutlinedTextField(
                        value = cliCell,
                        onValueChange = { cliCell = it },
                        label = { Text("Número Celular") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone, imeAction = ImeAction.Done),
                        colors = appTextFieldColors(),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    )

                    if (duplicateError) {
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

                    Spacer(modifier = Modifier.height(8.dp))

                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                        TextButton(onClick = {
                            showAddClientDialog = false
                            editTargetClient = null
                            duplicateError = false
                        }) {
                            Text("Cancelar", color = secondaryTextColor)
                        }
                        Spacer(modifier = Modifier.width(8.dp))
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
                            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary)
                        ) {
                            Text("Guardar", color = Color.White)
                        }
                    }
                }
            }
        }
    }

    if (clientToDelete != null) {
        AlertDialog(
            onDismissRequest = { clientToDelete = null },
            title = { Text("Confirmar Eliminación") },
            text = { Text("¿Deseas eliminar a ${clientToDelete?.fullName()}?") },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.deleteCliente(clientToDelete!!.id)
                        clientToDelete = null
                    },
                    colors = ButtonDefaults.textButtonColors(contentColor = Color(0xFFEF4444))
                ) { Text("Eliminar") }
            },
            dismissButton = {
                TextButton(onClick = { clientToDelete = null }) { Text("Cancelar") }
            }
        )
    }
}
