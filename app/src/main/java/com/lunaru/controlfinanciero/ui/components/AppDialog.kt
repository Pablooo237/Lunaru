package com.lunaru.controlfinanciero.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.window.Dialog
import kotlinx.coroutines.launch

/**
 * Dialog con entrada animada (fade + scale suave). API compatible con
 * `Dialog(onDismissRequest = …)` para sustituirlo directamente.
 *
 * La animación se aplica con [graphicsLayer] sobre el contenido ya medido. Antes
 * se usaba `AnimatedVisibility`, que arrancaba con tamaño cero: la ventana del
 * diálogo se calculaba con ese tamaño mínimo y el contenido aparecía recortado
 * hasta que el sistema volvía a medirlo.
 */
@Composable
fun AppDialog(
    onDismissRequest: () -> Unit,
    content: @Composable () -> Unit,
) {
    val scale = remember { Animatable(0.94f) }
    val alpha = remember { Animatable(0f) }

    LaunchedEffect(Unit) {
        launch {
            scale.animateTo(
                targetValue = 1f,
                animationSpec = spring(dampingRatio = 0.9f, stiffness = 700f),
            )
        }
        alpha.animateTo(targetValue = 1f, animationSpec = tween(140))
    }

    Dialog(onDismissRequest = onDismissRequest) {
        Box(
            modifier = Modifier.graphicsLayer {
                scaleX = scale.value
                scaleY = scale.value
                this.alpha = alpha.value
            },
        ) {
            content()
        }
    }
}
