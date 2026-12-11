package com.lunaru.controlfinanciero.util

import java.text.Collator
import java.util.Locale

/**
 * Orden alfabético en español: ignora mayúsculas/minúsculas y trata los acentos
 * como su letra base (Á = A, É = E), manteniendo la Ñ en su lugar.
 */
object Alphabetical {
    fun <T> comparator(selector: (T) -> String): Comparator<T> {
        val collator = Collator.getInstance(Locale("es", "ES")).apply {
            strength = Collator.PRIMARY
        }
        return Comparator { first, second ->
            collator.compare(selector(first).trim(), selector(second).trim())
        }
    }
}
