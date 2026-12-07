package com.lunaru.controlfinanciero.ui.components

import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import com.lunaru.controlfinanciero.data.Cita
import com.lunaru.controlfinanciero.util.Phone

/**
 * Aviso posterior a agendar una cita (opción por local).
 *
 * Copia el mismo formato que usaba la app vieja de Nikitas Nails y, si la
 * clienta tiene teléfono, abre el chat de WhatsApp.
 */
@Composable
fun AppointmentWhatsAppCopyDialog(
    cita: Cita,
    localName: String,
    onCopied: () -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val details = buildString {
        appendLine("📌 Cita en $localName")
        appendLine("💅 Servicio: ${cita.servicio}")
        if (cita.empleadoNombre.isNotBlank()) {
            append("👩‍🎨 Atiende: ${cita.empleadoNombre}")
        }
    }.trim()

    val normalizedPhone = Phone.normalizeEcuadorPhone(cita.clienteCelular)
    val phoneDigits = (normalizedPhone ?: cita.clienteCelular).filter { it.isDigit() }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = "Cita agendada ✓",
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text =
                        if (phoneDigits.isNotBlank()) {
                            "¿Deseas abrir WhatsApp con ${cita.clienteNombre} para crear el evento y recordatorio?"
                        } else {
                            "¿Deseas copiar los datos de la cita para enviarlos por WhatsApp?"
                        },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text =
                        "Se copiarán los datos de la cita. Al crear el evento (+ → Evento) pégalos y define la fecha y hora en el evento. Pídele a la clienta que responda «Iré» para que reciba la notificación.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f),
                )
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = details,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(12.dp),
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    copyToClipboard(context, localName, details)
                    onCopied()
                    if (phoneDigits.isNotBlank()) {
                        openWhatsApp(context, phoneDigits)
                    }
                    onDismiss()
                },
                colors =
                    ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                    ),
            ) {
                Text(if (phoneDigits.isNotBlank()) "Abrir WhatsApp" else "Copiar datos")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Ahora no", color = MaterialTheme.colorScheme.onSurface)
            }
        },
        containerColor = MaterialTheme.colorScheme.surface,
    )
}

private fun copyToClipboard(
    context: Context,
    localName: String,
    details: String,
) {
    try {
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
        clipboard?.setPrimaryClip(
            ClipData.newPlainText("Cita en $localName", details),
        )
    } catch (_: Exception) {
        // Si el portapapeles falla, no bloqueamos el flujo de la cita.
    }
}

private fun openWhatsApp(context: Context, phoneDigits: String) {
    try {
        context.startActivity(
            Intent(
                Intent.ACTION_VIEW,
                "https://wa.me/$phoneDigits".toUri(),
            ),
        )
    } catch (_: ActivityNotFoundException) {
        Toast.makeText(context, "No se pudo abrir WhatsApp", Toast.LENGTH_SHORT).show()
    }
}
