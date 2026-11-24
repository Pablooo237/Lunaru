package com.lunaru.controlfinanciero.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import java.text.NumberFormat
import java.util.Locale
import kotlin.math.abs

/**
 * Texto monetario que anima el número con un efecto de conteo (count-up) cada vez
 * que cambia [value]. La animación se dispara automáticamente al cambiar el valor,
 * igual que `MoneyText` en el proyecto Nikitas Nails.
 *
 * Se anima en centavos ([value] * 100) para lograr un conteo suave, y se reformatea
 * en cada frame. El [signPrefix] se antepone al monto ya formateado (p. ej. "+" / "-").
 */
@Composable
fun AnimatedMoneyText(
    value: Double,
    modifier: Modifier = Modifier,
    signPrefix: String = "",
    color: Color = Color.Unspecified,
    style: TextStyle = LocalTextStyle.current,
    formatter: NumberFormat = remember {
        NumberFormat.getCurrencyInstance(Locale.US).apply {
            minimumFractionDigits = 2
            maximumFractionDigits = 2
        }
    },
) {
    val targetCents = value * 100
    val animatedCents by animateFloatAsState(
        targetValue = targetCents.toFloat(),
        animationSpec = tween(durationMillis = 650, easing = FastOutSlowInEasing),
        label = "money",
    )
    // Al terminar la animación usa el Double exacto original: evita el redondeo de
    // Float en montos grandes (por encima de ~$167,772.16) para garantizar precisión al centavo.
    val shownCents = if (abs(targetCents - animatedCents) < 0.5) targetCents else animatedCents.toDouble()
    Text(
        text = signPrefix + formatter.format(shownCents / 100.0),
        color = color,
        style = style,
        modifier = modifier,
    )
}
