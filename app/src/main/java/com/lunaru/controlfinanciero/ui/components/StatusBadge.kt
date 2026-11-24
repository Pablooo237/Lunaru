package com.lunaru.controlfinanciero.ui.components

import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.lunaru.controlfinanciero.ui.theme.AppTheme

enum class BadgeTone { Positive, Negative, Primary, Neutral }

/**
 * Chip de estado unificado (INGRESO/GASTO, ACTIVA/INACTIVA, EXTRA…).
 * Los colores derivan del tema, así funciona en claro y oscuro.
 */
@Composable
fun StatusBadge(
    text: String,
    tone: BadgeTone,
    modifier: Modifier = Modifier,
) {
    val (container: Color, content: Color) = when (tone) {
        BadgeTone.Positive -> AppTheme.colors.positiveContainer to AppTheme.colors.onPositiveContainer
        BadgeTone.Negative -> AppTheme.colors.negativeContainer to AppTheme.colors.onNegativeContainer
        BadgeTone.Primary -> MaterialTheme.colorScheme.primaryContainer to MaterialTheme.colorScheme.onPrimaryContainer
        BadgeTone.Neutral -> MaterialTheme.colorScheme.surfaceVariant to MaterialTheme.colorScheme.onSurfaceVariant
    }

    Surface(
        color = container,
        shape = RoundedCornerShape(6.dp),
        modifier = modifier,
    ) {
        Text(
            text = text,
            style = AppTheme.typography.badge,
            color = content,
            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
        )
    }
}
