package com.lunaru.controlfinanciero.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Error
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.lunaru.controlfinanciero.ui.theme.AppTheme
import com.lunaru.controlfinanciero.ui.theme.Motion
import kotlinx.coroutines.delay

/**
 * Estado de un toast superior (éxito verde / error rojo).
 * Se crea con [rememberToastState] y se drena desde [CollectAppEvents].
 */
class ToastState internal constructor() {
    internal var message by mutableStateOf<String?>(null)
    internal var isError by mutableStateOf(false)
    internal var visible by mutableStateOf(false)

    fun show(message: String, isError: Boolean) {
        this.message = message
        this.isError = isError
        visible = true
    }

    fun dismiss() {
        visible = false
    }
}

@Composable
fun rememberToastState(): ToastState = remember { ToastState() }

/**
 * Toast superior animado: entra deslizando desde arriba, se auto-oculta a los 3s
 * y se puede cerrar tocándolo.
 */
@Composable
fun AppToastHost(
    state: ToastState,
    modifier: Modifier = Modifier,
    autoDismissMs: Long = 3000L,
) {
    if (autoDismissMs > 0) {
        LaunchedEffect(state.visible, state.message) {
            if (state.visible) {
                delay(autoDismissMs)
                state.dismiss()
            }
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .statusBarsPadding(),
        contentAlignment = Alignment.TopCenter,
    ) {
        AnimatedVisibility(
            visible = state.visible && state.message != null,
            enter = slideInVertically(animationSpec = Motion.soft()) { -it } + fadeIn(animationSpec = Motion.fadeFast),
            exit = slideOutVertically(animationSpec = Motion.soft()) { -it } + fadeOut(animationSpec = Motion.fadeFast),
        ) {
            val colors = AppTheme.colors
            val background = if (state.isError) {
                colors.negativeContainer
            } else {
                colors.toastSuccessContainer
            }
            val contentColor = if (state.isError) {
                colors.onNegativeContainer
            } else {
                colors.toastSuccessContent
            }
            val iconTint = if (state.isError) contentColor else colors.toastSuccessIcon

            Row(
                modifier = Modifier
                    .padding(horizontal = 16.dp, vertical = 12.dp)
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(background)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = state::dismiss,
                    )
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Icon(
                    imageVector = if (state.isError) Icons.Default.Error else Icons.Default.CheckCircle,
                    contentDescription = null,
                    tint = iconTint,
                    modifier = Modifier.size(20.dp),
                )
                Text(
                    text = state.message.orEmpty(),
                    color = contentColor,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}
