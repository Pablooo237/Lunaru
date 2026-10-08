package com.lunaru.controlfinanciero.data

/**
 * Money helper: storage stays as Double (Firestore schema is unchanged),
 * but sums/aggregations are computed in integer cents to avoid binary
 * floating point drift (e.g. 0.1 + 0.2 != 0.3).
 */
object Money {

    fun toCents(value: Double): Long = Math.round(value * 100.0)

    fun fromCents(cents: Long): Double = cents / 100.0

    /** Income amount of a transaction in cents (base + extra). */
    fun incomeCents(trans: Transaccion): Long = toCents(trans.monto) + toCents(trans.extra)

    /** Expense amount of a transaction in cents. */
    fun expenseCents(trans: Transaccion): Long = toCents(trans.monto)

    /** Commission earned on an income, in cents, given a percentage (e.g. 10.0 = 10%). */
    fun commissionCents(incomeCents: Long, commissionPercent: Double): Long =
        Math.round(incomeCents * commissionPercent / 100.0)
}
