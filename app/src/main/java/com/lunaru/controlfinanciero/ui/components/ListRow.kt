package com.lunaru.controlfinanciero.ui.components

import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.lunaru.controlfinanciero.ui.theme.AppTheme

/**
 * Fila de listado reutilizable (tarjeta con título, subtítulo, trailing y acciones
 * de editar/eliminar). Base de las listas de Personal, Clientes, Servicios,
 * Métodos de pago y Categorías de gasto. Con `readOnly` (modo revisión de admin)
 * se ocultan las acciones de edición.
 */
@Composable
fun ListRow(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: (@Composable () -> Unit)? = null,
    titleTrailing: (@Composable () -> Unit)? = null,
    trailing: (@Composable RowScope.() -> Unit)? = null,
    onEdit: (() -> Unit)? = null,
    onDelete: (() -> Unit)? = null,
    rowTestTag: String? = null,
    readOnly: Boolean = false,
) {
    val editAction = if (readOnly) null else onEdit
    val deleteAction = if (readOnly) null else onDelete
    AppCard(
        modifier = if (rowTestTag != null) modifier.testTag(rowTestTag) else modifier,
        contentPadding = PaddingValues(AppTheme.dimens.compactPadding),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f, fill = false)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = title,
                        style = AppTheme.typography.cardTitle,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    titleTrailing?.invoke()
                }
                if (subtitle != null) {
                    subtitle()
                }
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                trailing?.invoke(this)
                if (editAction != null) {
                    val editInteraction = remember { MutableInteractionSource() }
                    IconButton(
                        onClick = editAction,
                        interactionSource = editInteraction,
                        modifier = Modifier.pressScale(editInteraction),
                    ) {
                        Icon(
                            Icons.Default.Edit,
                            contentDescription = "Editar",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                if (deleteAction != null) {
                    val deleteInteraction = remember { MutableInteractionSource() }
                    IconButton(
                        onClick = deleteAction,
                        interactionSource = deleteInteraction,
                        modifier = Modifier.pressScale(deleteInteraction),
                    ) {
                        Icon(
                            Icons.Default.Delete,
                            contentDescription = "Eliminar",
                            tint = MaterialTheme.colorScheme.error,
                        )
                    }
                }
            }
        }
    }
}
