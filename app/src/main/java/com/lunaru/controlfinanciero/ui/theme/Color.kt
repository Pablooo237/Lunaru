package com.lunaru.controlfinanciero.ui.theme

import androidx.compose.ui.graphics.Color

// Brand: gris carbón premium + acentos menta/esmeralda
val BrandMintLight = Color(0xFF059669) // emerald-600: menta oscura, contraste sobre blanco
val BrandMintDark = Color(0xFF34D399) // emerald-400: menta brillante para tema oscuro
val BrandCharcoal = Color(0xFF3F3F46) // zinc-700: carbón claro (inicio degradado light)
val BrandCharcoalDark = Color(0xFF27272A) // zinc-800: carbón oscuro (inicio degradado dark)
val BrandEmeraldDeep = Color(0xFF065F46) // emerald-800: esmeralda profundo (fin degradado light)
val BrandEmeraldDeepDark = Color(0xFF064E3B) // emerald-900: esmeralda profundo (fin degradado dark)

// Semantic: positive / negative (light)
val PositiveLight = Color(0xFF16A34A)
val NegativeLight = Color(0xFFDC2626)
val PositiveContainerLight = Color(0xFFDCFCE7)
val NegativeContainerLight = Color(0xFFFEE2E2)
val OnPositiveContainerLight = Color(0xFF15803D)
val OnNegativeContainerLight = Color(0xFFB91C1C)

// Semantic: positive / negative (dark)
val PositiveDark = Color(0xFF4ADE80)
val NegativeDark = Color(0xFFF87171)
val PositiveContainerDark = Color(0xFF052E16)
val NegativeContainerDark = Color(0xFF450A0A)
val OnPositiveContainerDark = Color(0xFF86EFAC)
val OnNegativeContainerDark = Color(0xFFFCA5A5)

// Toast de éxito: verde profundo, deliberadamente distinto del mint de la app
// para que el mensaje no se confunda con los acentos de marca.
val ToastSuccessContainer = Color(0xFF065F46)
val ToastSuccessContent = Color(0xFFECFDF5)
val ToastSuccessIcon = Color(0xFFA7F3D0)

// Accent
val WhatsAppGreen = Color(0xFF22C55E)

// Surfaces: familia zinc (gris neutro, sin tinte azul) para coincidir con la marca carbón
val BackgroundLight = Color(0xFFF8F9FA)
val BackgroundDark = Color(0xFF0A0A0A) // zinc-950
val SurfaceLight = Color(0xFFFFFFFF)
val SurfaceDark = Color(0xFF171717) // zinc-900
val SurfaceElevatedLight = Color(0xFFFFFFFF)
val SurfaceElevatedDark = Color(0xFF2A2A2A) // zinc-800
