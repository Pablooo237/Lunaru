package com.lunaru.controlfinanciero.util

/**
 * Pure phone-number helpers (no Android dependencies) so they can be unit tested
 * on the JVM.
 */
object Phone {

    /**
     * Normalizes an Ecuadorian phone number to international format with `+593`.
     *
     * Accepts local (`09XXXXXXXX`), national without leading zero (`9XXXXXXXX`)
     * and full international (`593XXXXXXXX`) input, ignoring spaces, dashes,
     * parentheses and a leading `+`.
     *
     * Returns the normalized phone with country code, `""` for blank input, or
     * `null` if the input can't be interpreted as a valid number.
     */
    fun normalizeEcuadorPhone(raw: String): String? {
        val digits = raw.filter { it.isDigit() }
        return when {
            digits.isEmpty() -> ""
            digits.startsWith("593") && digits.length == 12 -> "+$digits"
            digits.startsWith("0") && digits.length == 10 -> "+593" + digits.drop(1)
            digits.length == 9 -> "+593$digits"
            digits.length >= 8 -> "+$digits"
            else -> null
        }
    }
}
