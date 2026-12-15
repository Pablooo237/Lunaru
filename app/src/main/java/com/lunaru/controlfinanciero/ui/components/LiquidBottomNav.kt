package com.lunaru.controlfinanciero.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lunaru.controlfinanciero.ui.theme.Motion

/** Elemento de la barra inferior con animación líquida. */
data class LiquidNavItem(
    val route: String,
    val label: String,
    val icon: ImageVector,
    val testTag: String,
)

/**
 * Barra inferior con indicador tipo "gota de agua": un único óvalo que se
 * estira horizontalmente (squash & stretch) mientras viaja de una pestaña a
 * otra y se cierra en círculo al asentar, con un spring fluido.
 */
@Composable
fun LiquidBottomNav(
    items: List<LiquidNavItem>,
    currentRoute: String?,
    onNavigate: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val selectedIndex = remember(currentRoute, items) {
        items.indexOfFirst { it.route == currentRoute }.coerceAtLeast(0)
    }

    // Posición fraccionaria del indicador (0f .. items.lastIndex).
    // Animatable retiene la velocidad entre taps: viajes rápidos y fluidos.
    val animPos = remember { Animatable(0f) }
    LaunchedEffect(selectedIndex) {
        animPos.animateTo(
            targetValue = selectedIndex.toFloat(),
            animationSpec = Motion.settle(),
        )
    }

    val indicatorColor = MaterialTheme.colorScheme.primaryContainer
    val barHeight = 80.dp
    val iconCenterY = 26.dp

    Box(
        modifier = modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surface)
            .navigationBarsPadding()
            .height(barHeight)
            .testTag("saas_bottom_nav"),
    ) {
        // Indicador gota, dibujado detrás de los íconos.
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(barHeight),
        ) {
            val tabWidth = size.width / items.size
            val cy = iconCenterY.toPx()
            val r = 17.dp.toPx()
            val pos = animPos.value

            // Centro interpolado entre pestañas.
            val x = tabWidth * pos + tabWidth / 2f

            // Factor de estiramiento: pico al 50% del viaje, cero en los extremos.
            val frac = pos - kotlin.math.floor(pos)
            val goingOut = 4f * frac * (1f - frac)
            val scaleX = 1f + 0.55f * goingOut
            val scaleY = 1f - 0.18f * goingOut

            drawOval(
                color = indicatorColor,
                topLeft = Offset(x - r * scaleX, cy - r * scaleY),
                size = androidx.compose.ui.geometry.Size(
                    width = 2f * r * scaleX,
                    height = 2f * r * scaleY,
                ),
            )
        }

        Row(modifier = Modifier.fillMaxSize()) {
            items.forEachIndexed { index, item ->
                val selected = index == selectedIndex
                val interactionSource = remember { MutableInteractionSource() }
                val pressed by interactionSource.collectIsPressedAsState()
                val pressScale by animateFloatAsState(
                    targetValue = if (pressed) 0.92f else 1f,
                    animationSpec = Motion.press(),
                    label = "navPress",
                )
                val iconScale by animateFloatAsState(
                    targetValue = if (selected) 1.06f else 1f,
                    animationSpec = Motion.pop(),
                    label = "iconScale",
                )
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .padding(top = 14.dp)
                        .selectable(
                            selected = selected,
                            interactionSource = interactionSource,
                            indication = null,
                            role = Role.Tab,
                            onClick = { onNavigate(item.route) },
                        )
                        .semantics { this.selected = selected }
                        .testTag(item.testTag),
                ) {
                    Icon(
                        imageVector = item.icon,
                        contentDescription = item.label,
                        tint = if (selected) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.graphicsLayer {
                            val scale = iconScale * pressScale
                            scaleX = scale
                            scaleY = scale
                        },
                    )
                    Text(
                        text = item.label,
                        fontSize = 11.sp,
                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                        color = if (selected) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 2.dp),
                    )
                }
            }
        }
    }
}
