package com.lunaru.controlfinanciero.ui.theme

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

/**
 * Colores semánticos adicionales al esquema Material 3.
 * Se resuelven según el tema (claro/oscuro) y el acento elegido en [MyApplicationTheme].
 */
@Immutable
data class AppColors(
    val positive: Color = Color.Unspecified,
    val negative: Color = Color.Unspecified,
    val positiveContainer: Color = Color.Unspecified,
    val negativeContainer: Color = Color.Unspecified,
    val onPositiveContainer: Color = Color.Unspecified,
    val onNegativeContainer: Color = Color.Unspecified,
    val whatsapp: Color = Color.Unspecified,
    val gradientStart: Color = Color.Unspecified,
    val gradientEnd: Color = Color.Unspecified,
    val surfaceElevated: Color = Color.Unspecified,
    val toastSuccessContainer: Color = Color.Unspecified,
    val toastSuccessContent: Color = Color.Unspecified,
    val toastSuccessIcon: Color = Color.Unspecified,
)

internal fun appColorsFor(accent: AppAccent, dark: Boolean): AppColors = if (dark) {
    AppColors(
        positive = PositiveDark,
        negative = NegativeDark,
        positiveContainer = PositiveContainerDark,
        negativeContainer = NegativeContainerDark,
        onPositiveContainer = OnPositiveContainerDark,
        onNegativeContainer = OnNegativeContainerDark,
        whatsapp = WhatsAppGreen,
        gradientStart = BrandCharcoalDark,
        gradientEnd = accent.darkGradientEnd,
        surfaceElevated = SurfaceElevatedDark,
        toastSuccessContainer = ToastSuccessContainer,
        toastSuccessContent = ToastSuccessContent,
        toastSuccessIcon = ToastSuccessIcon,
    )
} else {
    AppColors(
        positive = PositiveLight,
        negative = NegativeLight,
        positiveContainer = PositiveContainerLight,
        negativeContainer = NegativeContainerLight,
        onPositiveContainer = OnPositiveContainerLight,
        onNegativeContainer = OnNegativeContainerLight,
        whatsapp = WhatsAppGreen,
        gradientStart = BrandCharcoal,
        gradientEnd = accent.lightGradientEnd,
        surfaceElevated = SurfaceElevatedLight,
        toastSuccessContainer = ToastSuccessContainer,
        toastSuccessContent = ToastSuccessContent,
        toastSuccessIcon = ToastSuccessIcon,
    )
}

/** Valores por defecto para previews o usos fuera de [MyApplicationTheme]. */
internal val DefaultAppColors = appColorsFor(AppAccent.default, dark = false)

val LocalAppColors = staticCompositionLocalOf { DefaultAppColors }
