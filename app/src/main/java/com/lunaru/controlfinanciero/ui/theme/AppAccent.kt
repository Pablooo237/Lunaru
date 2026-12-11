package com.lunaru.controlfinanciero.ui.theme

import androidx.compose.ui.graphics.Color

/**
 * Paletas de acento disponibles para la app. La clave estable ([key]) es la que
 * se guarda en Firestore (`themeAccent`) y en la caché local; el nombre visible
 * ([label]) solo se usa en la pantalla de Temas.
 *
 * Los colores semánticos de ingresos (verde) y egresos (rojo) no cambian con el
 * acento: siguen viviendo en [PositiveLight]/[NegativeLight] y sus variantes.
 */
enum class AppAccent(
    val key: String,
    val label: String,
    val hint: String,
    val swatch: Color,
    val lightPrimary: Color,
    val lightPrimaryContainer: Color,
    val lightOnPrimaryContainer: Color,
    val darkPrimary: Color,
    val darkPrimaryContainer: Color,
    val darkOnPrimaryContainer: Color,
    val darkOnPrimary: Color,
    val lightGradientEnd: Color,
    val darkGradientEnd: Color,
) {
    EMERALD(
        key = "EMERALD",
        label = "Esmeralda",
        hint = "Clásico",
        swatch = BrandMintLight,
        lightPrimary = BrandMintLight,
        lightPrimaryContainer = Color(0xFFD1FAE5),
        lightOnPrimaryContainer = Color(0xFF065F46),
        darkPrimary = BrandMintDark,
        darkPrimaryContainer = Color(0xFF064E3B),
        darkOnPrimaryContainer = Color(0xFFA7F3D0),
        darkOnPrimary = Color(0xFF052E16),
        lightGradientEnd = BrandEmeraldDeep,
        darkGradientEnd = BrandEmeraldDeepDark,
    ),
    ROSE(
        key = "ROSE",
        label = "Rosa",
        hint = "Femenino",
        swatch = Color(0xFFBE185D),
        lightPrimary = Color(0xFFBE185D),
        lightPrimaryContainer = Color(0xFFFCE7F3),
        lightOnPrimaryContainer = Color(0xFF831843),
        darkPrimary = Color(0xFFF472B6),
        darkPrimaryContainer = Color(0xFF500724),
        darkOnPrimaryContainer = Color(0xFFFBCFE8),
        darkOnPrimary = Color(0xFF500724),
        lightGradientEnd = Color(0xFF831843),
        darkGradientEnd = Color(0xFF500724),
    ),
    LAVENDER(
        key = "LAVENDER",
        label = "Lavanda",
        hint = "Suave",
        swatch = Color(0xFF6D28D9),
        lightPrimary = Color(0xFF6D28D9),
        lightPrimaryContainer = Color(0xFFEDE9FE),
        lightOnPrimaryContainer = Color(0xFF4C1D95),
        darkPrimary = Color(0xFFA78BFA),
        darkPrimaryContainer = Color(0xFF2E1065),
        darkOnPrimaryContainer = Color(0xFFC4B5FD),
        darkOnPrimary = Color(0xFF2E1065),
        lightGradientEnd = Color(0xFF4C1D95),
        darkGradientEnd = Color(0xFF2E1065),
    ),
    CORAL(
        key = "CORAL",
        label = "Coral",
        hint = "Cálido",
        swatch = Color(0xFFC2410C),
        lightPrimary = Color(0xFFC2410C),
        lightPrimaryContainer = Color(0xFFFFEDD5),
        lightOnPrimaryContainer = Color(0xFF7C2D12),
        darkPrimary = Color(0xFFFB923C),
        darkPrimaryContainer = Color(0xFF431407),
        darkOnPrimaryContainer = Color(0xFFFDBA74),
        darkOnPrimary = Color(0xFF431407),
        lightGradientEnd = Color(0xFF7C2D12),
        darkGradientEnd = Color(0xFF431407),
    ),
    AQUA(
        key = "AQUA",
        label = "Aqua",
        hint = "Fresco",
        swatch = Color(0xFF0E7490),
        lightPrimary = Color(0xFF0E7490),
        lightPrimaryContainer = Color(0xFFCFFAFE),
        lightOnPrimaryContainer = Color(0xFF155E75),
        darkPrimary = Color(0xFF22D3EE),
        darkPrimaryContainer = Color(0xFF083344),
        darkOnPrimaryContainer = Color(0xFFA5F3FC),
        darkOnPrimary = Color(0xFF083344),
        lightGradientEnd = Color(0xFF155E75),
        darkGradientEnd = Color(0xFF083344),
    ),
    GOLD(
        key = "GOLD",
        label = "Dorado",
        hint = "Elegante",
        swatch = Color(0xFFB45309),
        lightPrimary = Color(0xFFB45309),
        lightPrimaryContainer = Color(0xFFFEF3C7),
        lightOnPrimaryContainer = Color(0xFF78350F),
        darkPrimary = Color(0xFFFBBF24),
        darkPrimaryContainer = Color(0xFF451A03),
        darkOnPrimaryContainer = Color(0xFFFDE68A),
        darkOnPrimary = Color(0xFF451A03),
        lightGradientEnd = Color(0xFF78350F),
        darkGradientEnd = Color(0xFF451A03),
    ),
    WINE(
        key = "WINE",
        label = "Vino",
        hint = "Intenso",
        swatch = Color(0xFF9F1239),
        lightPrimary = Color(0xFF9F1239),
        lightPrimaryContainer = Color(0xFFFFE4E6),
        lightOnPrimaryContainer = Color(0xFF881337),
        darkPrimary = Color(0xFFFB7185),
        darkPrimaryContainer = Color(0xFF4C0519),
        darkOnPrimaryContainer = Color(0xFFFDA4AF),
        darkOnPrimary = Color(0xFF4C0519),
        lightGradientEnd = Color(0xFF881337),
        darkGradientEnd = Color(0xFF4C0519),
    ),
    ;

    companion object {
        val default: AppAccent = EMERALD

        fun fromKey(key: String?): AppAccent =
            entries.firstOrNull { it.key.equals(key?.trim(), ignoreCase = true) } ?: default
    }
}
