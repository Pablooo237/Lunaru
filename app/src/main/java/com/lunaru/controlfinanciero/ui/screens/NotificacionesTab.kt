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
import com.lunaru.controlfinanciero.ui.components.appTextFieldColors
import com.lunaru.controlfinanciero.viewmodel.SaaSViewModel
import kotlinx.coroutines.launch
import java.text.NumberFormat
import java.util.*
import androidx.compose.foundation.isSystemInDarkTheme

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NotificacionesTabContent(viewModel: SaaSViewModel) {
    val localConfig by viewModel.config.collectAsState()
    val isAdmin by viewModel.isAdmin.collectAsState()

    var corteHour by remember { mutableStateOf(localConfig.corteHour.toString()) }
    var nightNotifyHour by remember { mutableStateOf(localConfig.nightNotifyHour.toString()) }
    var hoursAhead by remember { mutableStateOf(localConfig.hoursAhead.toString()) }
    var whatsappTemplateText by remember { mutableStateOf(localConfig.whatsappTemplate) }
    var appointmentWhatsappCopy by remember { mutableStateOf(localConfig.appointmentWhatsappCopy) }

    // Update form when state changes
    LaunchedEffect(localConfig) {
        corteHour = localConfig.corteHour.toString()
        nightNotifyHour = localConfig.nightNotifyHour.toString()
        hoursAhead = localConfig.hoursAhead.toString()
        whatsappTemplateText = localConfig.whatsappTemplate
        appointmentWhatsappCopy = localConfig.appointmentWhatsappCopy
    }

    val mainTextColor = MaterialTheme.colorScheme.onSurface
    val secondaryTextColor = MaterialTheme.colorScheme.onSurfaceVariant
    val borderColor = MaterialTheme.colorScheme.outlineVariant

    val context = androidx.compose.ui.platform.LocalContext.current
    // Lifecycle-aware: re-checks when the app resumes (e.g. after granting in settings).
    val hasNotificationPermission = com.lunaru.controlfinanciero.ui.components.rememberHasNotificationPermission()

    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedTextColor = mainTextColor,
        unfocusedTextColor = mainTextColor,
        focusedLabelColor = MaterialTheme.colorScheme.primary,
        unfocusedLabelColor = secondaryTextColor,
        focusedBorderColor = MaterialTheme.colorScheme.primary,
        unfocusedBorderColor = MaterialTheme.colorScheme.outline,
        cursorColor = MaterialTheme.colorScheme.primary
    )

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            AnimatedVisibility(visible = !hasNotificationPermission) {
                Surface(
                    color = MaterialTheme.colorScheme.errorContainer,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            Icons.Default.Warning,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.error
                        )
                        Text(
                            "Las notificaciones están desactivadas. No recibirás recordatorios en este dispositivo.",
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }
            }
        }

        item {
            Text("Lógica de Notificaciones Locales", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = mainTextColor)
        }

        item {
            OutlinedTextField(
                value = corteHour,
                onValueChange = { corteHour = it },
                label = { Text("Hora límite de corte") },
                placeholder = { Text("Ej: 11 (11:00 AM)") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Next),
                enabled = !isAdmin,
                colors = fieldColors,
                shape = RoundedCornerShape(12.dp),
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
        }

        item {
            OutlinedTextField(
                value = nightNotifyHour,
                onValueChange = { nightNotifyHour = it },
                label = { Text("Hora de envío nocturno") },
                placeholder = { Text("Ej: 19 (7:00 PM)") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Next),
                enabled = !isAdmin,
                colors = fieldColors,
                shape = RoundedCornerShape(12.dp),
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
        }

        item {
            OutlinedTextField(
                value = hoursAhead,
                onValueChange = { hoursAhead = it },
                label = { Text("Horas de antelación") },
                placeholder = { Text("Ej: 2") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Done),
                enabled = !isAdmin,
                colors = fieldColors,
                shape = RoundedCornerShape(12.dp),
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
        }

        item {
            HorizontalDivider(color = borderColor, modifier = Modifier.padding(vertical = 4.dp))
            Text("Plantilla de Texto para WhatsApp Business", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = mainTextColor)
        }

        item {
            OutlinedTextField(
                value = whatsappTemplateText,
                onValueChange = { whatsappTemplateText = it },
                label = { Text("Mensaje base") },
                minLines = 4,
                maxLines = 6,
                keyboardOptions = KeyboardOptions(
                    capitalization = KeyboardCapitalization.Sentences,
                    imeAction = ImeAction.Default,
                ),
                enabled = !isAdmin,
                colors = fieldColors,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            )
        }

        item {
            Surface(
                color = MaterialTheme.colorScheme.primaryContainer,
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(10.dp)) {
                    val labelColor = MaterialTheme.colorScheme.onPrimaryContainer
                    Text("Variables Soportadas:", fontWeight = FontWeight.Bold, fontSize = 11.sp, color = labelColor)
                    Text("{nombre_del_local} - Inserta el nombre de tu salón", fontSize = 11.sp, color = labelColor)
                    Text("{fecha_cita} - Inserta la fecha", fontSize = 11.sp, color = labelColor)
                    Text("{hora_cita} - Inserta la hora", fontSize = 11.sp, color = labelColor)
                }
            }
        }

        item {
            HorizontalDivider(color = borderColor, modifier = Modifier.padding(vertical = 4.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        "Copiar datos de la cita para WhatsApp",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        color = mainTextColor
                    )
                    Text(
                        "Al agendar, muestra un aviso para copiar el servicio y la colaboradora y abrir el chat de la clienta.",
                        fontSize = 12.sp,
                        color = secondaryTextColor,
                        modifier = Modifier.padding(top = 2.dp)
                    )
                }
                Switch(
                    checked = appointmentWhatsappCopy,
                    onCheckedChange = { appointmentWhatsappCopy = it },
                    enabled = !isAdmin,
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = MaterialTheme.colorScheme.onPrimary,
                        checkedTrackColor = MaterialTheme.colorScheme.primary
                    )
                )
            }
        }

        item {
            // Admin review mode: notification parameters cannot be changed.
            if (!isAdmin) {
                Button(
                    onClick = {
                        val corte = corteHour.toIntOrNull() ?: 11
                        val night = nightNotifyHour.toIntOrNull() ?: 19
                        val ahead = hoursAhead.toIntOrNull() ?: 2
                        viewModel.saveConfig(
                            corte,
                            night,
                            ahead,
                            whatsappTemplateText,
                            localConfig.paymentMethods,
                            localConfig.expenseCategories,
                            appointmentWhatsappCopy
                        )
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                ) {
                    Icon(Icons.Default.Save, "Guardar")
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Guardar Parámetros de Notificaciones", fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}
