package com.lunaru.controlfinanciero.ui.theme

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat

private val BaseDarkColorScheme = darkColorScheme(
    primary = BrandMintDark,
    secondary = PositiveDark,
    tertiary = NegativeDark,
    background = BackgroundDark,
    surface = SurfaceDark,
    onPrimary = Color(0xFF052E16),
    onBackground = Color(0xFFFAFAFA), // zinc-50
    onSurface = Color(0xFFFAFAFA), // zinc-50
    surfaceVariant = Color(0xFF262626), // zinc-800
    onSurfaceVariant = Color(0xFFA1A1AA), // zinc-400
    outline = Color(0xFF3F3F46), // zinc-700
    outlineVariant = Color(0xFF2A2A2A), // zinc-800
    primaryContainer = Color(0xFF064E3B),
    onPrimaryContainer = Color(0xFFA7F3D0),
    secondaryContainer = Color(0xFF052E16),
    onSecondaryContainer = Color(0xFF86EFAC),
    tertiaryContainer = Color(0xFF450A0A),
    onTertiaryContainer = Color(0xFFFCA5A5),
    errorContainer = Color(0xFF450A0A),
    onErrorContainer = Color(0xFFFCA5A5),
)

private val BaseLightColorScheme = lightColorScheme(
    primary = BrandMintLight,
    secondary = PositiveLight,
    tertiary = NegativeLight,
    background = BackgroundLight,
    surface = SurfaceLight,
    onPrimary = Color(0xFFFFFFFF),
    onBackground = Color(0xFF18181B), // zinc-900
    onSurface = Color(0xFF18181B), // zinc-900
    surfaceVariant = Color(0xFFF4F4F5), // zinc-100
    onSurfaceVariant = Color(0xFF52525B), // zinc-600
    outline = Color(0xFFD4D4D8), // zinc-300
    outlineVariant = Color(0xFFE4E4E7), // zinc-200
    primaryContainer = Color(0xFFD1FAE5),
    onPrimaryContainer = Color(0xFF065F46),
    secondaryContainer = Color(0xFFDCFCE7),
    onSecondaryContainer = Color(0xFF15803D),
    tertiaryContainer = Color(0xFFFEE2E2),
    onTertiaryContainer = Color(0xFFB91C1C),
    errorContainer = Color(0xFFFEE2E2),
    onErrorContainer = Color(0xFFB91C1C),
)

private fun colorSchemeFor(accent: AppAccent, dark: Boolean): ColorScheme {
    val base = if (dark) BaseDarkColorScheme else BaseLightColorScheme
    val primary = if (dark) accent.darkPrimary else accent.lightPrimary
    return base.copy(
        primary = primary,
        onPrimary = if (dark) accent.darkOnPrimary else Color.White,
        primaryContainer = if (dark) accent.darkPrimaryContainer else accent.lightPrimaryContainer,
        onPrimaryContainer = if (dark) accent.darkOnPrimaryContainer else accent.lightOnPrimaryContainer,
        inversePrimary = if (dark) accent.lightPrimary else accent.darkPrimary,
        surfaceTint = primary,
    )
}

/** Acceso cómodo a los tokens de la app: `AppTheme.colors`, `AppTheme.typography`, `AppTheme.dimens`. */
object AppTheme {
    val colors: AppColors
        @Composable get() = LocalAppColors.current
    val typography: AppTypography
        @Composable get() = LocalAppTypography.current
    val dimens: Dimens
        @Composable get() = LocalDimens.current
}

@Composable
fun MyApplicationTheme(
    themeMode: String = "SYSTEM",
    accentKey: String = AppAccent.default.key,
    content: @Composable () -> Unit,
) {
    val darkTheme = when (themeMode) {
        "LIGHT" -> false
        "DARK" -> true
        else -> isSystemInDarkTheme()
    }

    val accent = remember(accentKey) { AppAccent.fromKey(accentKey) }
    val colorScheme = remember(accent, darkTheme) { colorSchemeFor(accent, darkTheme) }
    val appColors = remember(accent, darkTheme) { appColorsFor(accent, darkTheme) }

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as Activity).window
            // Since we use enableEdgeToEdge, we just need to control the icon appearance
            WindowCompat.getInsetsController(window, view).isAppearanceLightStatusBars = !darkTheme
        }
    }

    CompositionLocalProvider(
        LocalAppColors provides appColors,
        LocalAppTypography provides AppTypographyDefaults,
        LocalDimens provides DimensDefaults,
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = Typography,
            shapes = AppShapes,
            content = content,
        )
    }
}
