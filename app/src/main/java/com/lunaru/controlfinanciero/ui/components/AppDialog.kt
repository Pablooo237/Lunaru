package com.lunaru.controlfinanciero.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.window.Dialog

/**
 * Dialog con entrada animada (fade + scale suave). API compatible con
 * `Dialog(onDismissRequest = …)` para sustituirlo directamente.
 */
@Composable
fun AppDialog(
    onDismissRequest: () -> Unit,
    content: @Composable () -> Unit,
) {
    var visible by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { visible = true }

    Dialog(onDismissRequest = onDismissRequest) {
        AnimatedVisibility(
            visible = visible,
            enter = fadeIn(animationSpec = tween(160)) +
                scaleIn(initialScale = 0.94f, animationSpec = tween(180)),
            exit = fadeOut(animationSpec = tween(120)),
        ) {
            content()
        }
    }
}
