package com.lunaru.controlfinanciero.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** Tokens de medida para que espaciados y radios sean consistentes en toda la app. */
@Immutable
data class Dimens(
    val screenPadding: Dp = 16.dp,
    val cardPadding: Dp = 16.dp,
    val compactPadding: Dp = 12.dp,
    val itemSpacing: Dp = 12.dp,
    val sectionSpacing: Dp = 20.dp,
    val cardRadius: Dp = 24.dp,
    val innerRadius: Dp = 16.dp,
    val dialogRadius: Dp = 24.dp,
    val fieldRadius: Dp = 12.dp,
    val chipRadius: Dp = 12.dp,
    val smallRadius: Dp = 10.dp,
    val buttonHeight: Dp = 48.dp,
    val iconTouchTarget: Dp = 40.dp,
)

val DimensDefaults = Dimens()

val LocalDimens = staticCompositionLocalOf { DimensDefaults }

/** Radios Material 3 alineados con los tokens de la app. */
val AppShapes = androidx.compose.material3.Shapes(
    small = RoundedCornerShape(DimensDefaults.smallRadius),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(DimensDefaults.cardRadius),
)
