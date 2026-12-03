package com.lunaru.controlfinanciero.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PagosTest {

    private fun ingreso(
        monto: Double,
        metodo: String = "Efectivo",
        extra: Double = 0.0,
        pagos: List<PagoParcial> = emptyList(),
    ) = Transaccion(
        tipo = "INGRESOS",
        monto = monto,
        extra = extra,
        metodoPago = metodo,
        pagos = pagos,
    )

    @Test
    fun `legacy transaction without split uses metodoPago with the full total`() {
        val trans = ingreso(monto = 15.0, metodo = "Transferencia", extra = 2.0)

        val pagos = Pagos.efectivos(trans)

        assertEquals(1, pagos.size)
        assertEquals("Transferencia", pagos.first().metodo)
        assertEquals(17.0, pagos.first().monto, 0.0)
    }

    @Test
    fun `valid split is returned as is`() {
        val trans = ingreso(
            monto = 15.0,
            pagos = listOf(
                PagoParcial("Efectivo", 15.0),
                PagoParcial("Transferencia", 2.0),
            ),
            extra = 2.0,
        )

        val pagos = Pagos.efectivos(trans)

        assertEquals(2, pagos.size)
        assertEquals(1500L, Money.toCents(pagos[0].monto))
        assertEquals(200L, Money.toCents(pagos[1].monto))
    }

    @Test
    fun `a split that does not add up falls back to the legacy method`() {
        val trans = ingreso(
            monto = 15.0,
            metodo = "Efectivo",
            pagos = listOf(PagoParcial("Transferencia", 2.0)),
        )

        val pagos = Pagos.efectivos(trans)

        assertEquals(1, pagos.size)
        assertEquals("Efectivo", pagos.first().metodo)
        assertEquals(15.0, pagos.first().monto, 0.0)
    }

    @Test
    fun `sonValidos rejects empty, duplicated and mismatched splits`() {
        assertEquals(false, Pagos.sonValidos(emptyList(), 1000L))
        assertEquals(
            false,
            Pagos.sonValidos(
                listOf(PagoParcial("Efectivo", 5.0), PagoParcial("efectivo", 5.0)),
                1000L,
            ),
        )
        assertEquals(false, Pagos.sonValidos(listOf(PagoParcial("Efectivo", 5.0)), 1000L))
        assertTrue(
            Pagos.sonValidos(
                listOf(PagoParcial("Efectivo", 5.0), PagoParcial("Transferencia", 5.0)),
                1000L,
            ),
        )
    }

    @Test
    fun `usaMetodo matches any part of a split payment`() {
        val trans = ingreso(
            monto = 15.0,
            pagos = listOf(PagoParcial("Efectivo", 13.0), PagoParcial("Transferencia", 2.0)),
        )

        assertTrue(Pagos.usaMetodo(trans, "Transferencia"))
        assertTrue(Pagos.usaMetodo(trans, " efectivo "))
        assertFalse(Pagos.usaMetodo(trans, "Tarjeta de Crédito"))
    }

    @Test
    fun `resumen shows amounts only for split payments`() {
        val simple = ingreso(monto = 15.0, metodo = "Efectivo")
        val split = ingreso(
            monto = 15.0,
            pagos = listOf(PagoParcial("Efectivo", 13.0), PagoParcial("Transferencia", 2.0)),
        )

        assertEquals("Efectivo", Pagos.resumen(simple) { "$$it" })
        assertEquals(
            "Efectivo $13.0 + Transferencia $2.0",
            Pagos.resumen(split) { "$$it" },
        )
    }

    @Test
    fun `resumenCorto lists up to two method names without amounts`() {
        val simple = ingreso(monto = 15.0, metodo = "Efectivo")
        val split = ingreso(
            monto = 15.0,
            pagos = listOf(
                PagoParcial("Efectivo", 13.0),
                PagoParcial("Transferencia", 2.0),
            ),
        )
        val three = ingreso(
            monto = 15.0,
            pagos = listOf(
                PagoParcial("Efectivo", 10.0),
                PagoParcial("Transferencia", 3.0),
                PagoParcial("Tarjeta de Crédito", 2.0),
            ),
        )

        assertEquals("Efectivo", Pagos.resumenCorto(simple))
        assertEquals("Efectivo · Transferencia", Pagos.resumenCorto(split))
        assertEquals("Efectivo · Transferencia +1", Pagos.resumenCorto(three))
    }

    @Test
    fun `resumenConMontos includes every method and its amount`() {
        val split = ingreso(
            monto = 15.0,
            pagos = listOf(
                PagoParcial("Efectivo", 13.0),
                PagoParcial("Transferencia", 2.0),
            ),
        )

        assertEquals(
            "Efectivo $13.0 · Transferencia $2.0",
            Pagos.resumenConMontos(split) { "$$it" },
        )
    }

    @Test
    fun `balancePorMetodo splits income and expenses per method`() {
        val transacciones = listOf(
            ingreso(
                monto = 15.0,
                pagos = listOf(PagoParcial("Efectivo", 13.0), PagoParcial("Transferencia", 2.0)),
            ),
            Transaccion(tipo = "EGRESOS", monto = 4.0, metodoPago = "Efectivo"),
        )

        val balance = Pagos.balancePorMetodo(transacciones).associateBy { it.metodo }

        assertEquals(1300L, balance.getValue("Efectivo").ingresosCents)
        assertEquals(400L, balance.getValue("Efectivo").egresosCents)
        assertEquals(900L, balance.getValue("Efectivo").netoCents)
        assertEquals(200L, balance.getValue("Transferencia").ingresosCents)
        assertEquals(0L, balance.getValue("Transferencia").egresosCents)
    }
}
