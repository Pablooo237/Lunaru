package com.lunaru.controlfinanciero.data

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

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

/**
 * Month-key helpers. [SimpleDateFormat] is relatively expensive to create, so
 * aggregates that touch every transaction should reuse a single instance instead
 * of allocating one per row. Format matches the app's canonical `yyyy-MM` keys.
 */
object MonthKey {
    // SimpleDateFormat isn't thread-safe, so back the shared instance with a
    // ThreadLocal: one formatter per thread, allocated lazily, reused forever.
    private val format = ThreadLocal.withInitial {
        SimpleDateFormat("yyyy-MM", Locale.getDefault())
    }

    /** Canonical month key (`yyyy-MM`) for an epoch-millis timestamp. */
    fun of(timestamp: Long): String = format.get()!!.format(Date(timestamp))

    /** Canonical month key for "now". */
    fun current(): String = format.get()!!.format(Date())

    /** True if [timestamp] falls in the month identified by [monthKey] (`yyyy-MM`). */
    fun matches(timestamp: Long, monthKey: String): Boolean = of(timestamp) == monthKey
}
