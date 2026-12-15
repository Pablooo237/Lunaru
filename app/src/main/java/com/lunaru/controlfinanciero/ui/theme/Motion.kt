package com.lunaru.controlfinanciero.ui.theme

import androidx.compose.animation.core.SpringSpec
import androidx.compose.animation.core.TweenSpec
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween

/**
 * Curvas de movimiento compartidas por toda la app.
 *
 * Los springs se basan en la física de d3motion-pro: respuesta rápida al tocar,
 * asentamiento suave al seleccionar y un overshoot leve solo en elementos
 * pequeños (íconos, checks, badges). Las opacidades usan tween corto para evitar
 * parpadeos.
 */
object Motion {
    /** Respuesta inmediata al presionar un control. Sin overshoot. */
    fun <T> press(): SpringSpec<T> = spring(dampingRatio = 0.72f, stiffness = 900f)

    /** Asentar selección, chips, colores y tamaños. */
    fun <T> settle(): SpringSpec<T> = spring(dampingRatio = 0.85f, stiffness = 500f)

    /** Paneles grandes, sheets, cambios de layout y conteos de dinero. */
    fun <T> soft(): SpringSpec<T> = spring(dampingRatio = 1f, stiffness = 260f)

    /** Pop de íconos, checks y badges con un overshoot muy leve. */
    fun <T> pop(): SpringSpec<T> = spring(dampingRatio = 0.55f, stiffness = 620f)

    /** Entrada de diálogos y overlays. */
    fun <T> overlay(): SpringSpec<T> = spring(dampingRatio = 0.88f, stiffness = 420f)

    val fadeFast: TweenSpec<Float> = tween(durationMillis = 140)
    val fadeMedium: TweenSpec<Float> = tween(durationMillis = 220)
}
