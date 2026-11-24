package com.lunaru.controlfinanciero.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.unit.dp
import com.lunaru.controlfinanciero.ui.theme.AppTheme

/** Bloque con brillo animado (shimmer) para estados de carga. */
@Composable
fun ShimmerBox(
    modifier: Modifier = Modifier,
    shape: RoundedCornerShape = RoundedCornerShape(8.dp),
) {
    val transition = rememberInfiniteTransition(label = "shimmer")
    val progress by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1100, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "progress",
    )

    val base = MaterialTheme.colorScheme.surfaceVariant
    val brush = Brush.linearGradient(
        colors = listOf(base, base.copy(alpha = 0.45f), base),
        start = Offset(x = (progress - 0.5f) * 1600f, y = -200f),
        end = Offset(x = (progress + 0.5f) * 1600f, y = 1200f),
    )

    Box(modifier = modifier.background(brush, shape))
}

/** Tarjeta fantasma con dos líneas shimmer. */
@Composable
fun ShimmerCard(modifier: Modifier = Modifier) {
    AppCard(
        modifier = modifier,
        contentPadding = PaddingValues(AppTheme.dimens.compactPadding),
    ) {
        ShimmerBox(
            modifier = Modifier
                .fillMaxWidth(0.6f)
                .height(14.dp),
        )
        Spacer(modifier = Modifier.height(10.dp))
        ShimmerBox(
            modifier = Modifier
                .fillMaxWidth(0.35f)
                .height(12.dp),
        )
    }
}

/** Lista de tarjetas fantasma mientras Firestore carga. */
@Composable
fun ShimmerList(
    modifier: Modifier = Modifier,
    count: Int = 4,
) {
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(AppTheme.dimens.itemSpacing),
    ) {
        repeat(count) { ShimmerCard(Modifier.fillMaxWidth()) }
    }
}
