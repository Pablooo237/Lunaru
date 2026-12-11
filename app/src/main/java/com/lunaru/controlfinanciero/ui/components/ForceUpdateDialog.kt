package com.lunaru.controlfinanciero.ui.components

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.lunaru.controlfinanciero.ui.theme.AppTheme
import com.lunaru.controlfinanciero.update.UpdatePhase
import com.lunaru.controlfinanciero.update.UpdateUiState

/**
 * Mandatory update dialog. It cannot be dismissed (no back, no outside tap), so the
 * user must update before continuing to use the app.
 */
@Composable
fun ForceUpdateDialog(
    state: UpdateUiState,
    onUpdateClick: () -> Unit,
    onPermissionClick: () -> Unit,
    onRetryClick: () -> Unit,
) {
    Dialog(
        onDismissRequest = { /* Bloqueante: no se puede cerrar. */ },
        properties = DialogProperties(
            dismissOnBackPress = false,
            dismissOnClickOutside = false,
        ),
    ) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 6.dp,
            modifier = Modifier.widthIn(max = 520.dp),
        ) {
            Column(modifier = Modifier.padding(24.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.SystemUpdate,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(24.dp),
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = "Actualización requerida",
                        style = AppTheme.typography.sectionTitle,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }

                val info = state.info
                if (info != null) {
                    Text(
                        text = "Versión ${info.versionName}",
                        style = AppTheme.typography.meta,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(top = 8.dp),
                    )
                }

                if (info != null && info.notes.isNotBlank()) {
                    Text(
                        text = info.notes,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 12.dp)
                            .heightIn(max = 220.dp)
                            .verticalScroll(rememberScrollState()),
                    )
                }

                if (state.phase == UpdatePhase.DOWNLOADING) {
                    LinearProgressIndicator(
                        progress = { state.progress },
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 20.dp),
                    )
                    Text(
                        text = "Descargando… ${(state.progress * 100).toInt()}%",
                        style = AppTheme.typography.meta,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 8.dp),
                    )
                }

                if (state.message != null &&
                    (state.phase == UpdatePhase.ERROR || state.phase == UpdatePhase.AWAITING_PERMISSION)
                ) {
                    Text(
                        text = state.message,
                        style = AppTheme.typography.meta,
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.padding(top = 12.dp),
                    )
                }

                val (label, enabled, action) = when (state.phase) {
                    UpdatePhase.AVAILABLE -> Triple("Actualizar", true, onUpdateClick)
                    UpdatePhase.DOWNLOADING -> Triple("Descargando…", false, {})
                    UpdatePhase.AWAITING_PERMISSION -> Triple("Permitir instalación", true, onPermissionClick)
                    UpdatePhase.INSTALLING -> Triple("Instalando…", false, {})
                    UpdatePhase.ERROR -> Triple("Reintentar", true, onRetryClick)
                    else -> Triple("Actualizar", true, onUpdateClick)
                }

                Button(
                    onClick = action,
                    enabled = enabled,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 20.dp),
                ) {
                    Text(text = label, style = AppTheme.typography.buttonLabel)
                }
            }
        }
    }
}
