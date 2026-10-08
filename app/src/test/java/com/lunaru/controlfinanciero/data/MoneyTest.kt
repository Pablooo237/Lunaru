package com.lunaru.controlfinanciero.data

import org.junit.Assert.assertEquals
import org.junit.Test

class MoneyTest {

    @Test
    fun `toCents rounds to nearest cent`() {
        // Values chosen to avoid binary-floating-point ambiguity at the .005 boundary.
        assertEquals(1235L, Money.toCents(12.346))
        assertEquals(1234L, Money.toCents(12.344))
        assertEquals(1234L, Money.toCents(12.34))
        assertEquals(0L, Money.toCents(0.0))
        assertEquals(1L, Money.toCents(0.005))
    }

    @Test
    fun `fromCents converts back to dollars`() {
        assertEquals(12.34, Money.fromCents(1234L), 0.0001)
        assertEquals(0.0, Money.fromCents(0L), 0.0001)
        assertEquals(1234.56, Money.fromCents(123456L), 0.0001)
    }

    @Test
    fun `toCents and fromCents round-trip without drift`() {
        // The classic binary-floating-point trap: 0.1 + 0.2 != 0.3 in Double.
        val a = Money.toCents(0.1)
        val b = Money.toCents(0.2)
        assertEquals(30L, a + b)
        assertEquals(0.3, Money.fromCents(a + b), 0.0001)
    }

    @Test
    fun `incomeCents sums base and extra without drift`() {
        val t = Transaccion(monto = 10.10, extra = 0.20)
        assertEquals(1030L, Money.incomeCents(t))
    }

    @Test
    fun `expenseCents uses only monto`() {
        val t = Transaccion(monto = 5.55, extra = 9.99)
        assertEquals(555L, Money.expenseCents(t))
    }

    @Test
    fun `commissionCents computes percentage of income`() {
        assertEquals(1000L, Money.commissionCents(10000L, 10.0))
        assertEquals(1575L, Money.commissionCents(10500L, 15.0))
        assertEquals(0L, Money.commissionCents(10000L, 0.0))
        // 10% of $10.10 (1010 cents) = 101 cents, rounded.
        assertEquals(101L, Money.commissionCents(1010L, 10.0))
    }

    @Test
    fun `summing many cents values stays exact`() {
        // 100 x $0.01 must be exactly $1.00, not 0.9999999999999999.
        val total = (1..100).sumOf { Money.toCents(0.01) }
        assertEquals(100L, total)
        assertEquals(1.0, Money.fromCents(total), 0.0001)
    }
}
