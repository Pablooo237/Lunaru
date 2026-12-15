package com.lunaru.controlfinanciero.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar

class CajaTest {

    private val cashMethods = listOf("Efectivo")

    private fun millisAt(year: Int, monthIndex: Int, day: Int, hour: Int = 12): Long =
        Calendar.getInstance().apply {
            set(year, monthIndex, day, hour, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis

    private fun transaccion(
        tipo: String,
        monto: Double,
        metodo: String,
        day: Long,
        extra: Double = 0.0,
        concepto: String = "Movimiento",
    ) = Transaccion(
        tipo = tipo,
        concepto = concepto,
        monto = monto,
        extra = extra,
        metodoPago = metodo,
        timestamp = day,
    )

    @Test
    fun `resumenDia only includes the selected day`() {
        val day = millisAt(2026, 10, 20)
        val other = millisAt(2026, 10, 21)
        val resumen = Caja.resumenDia(
            listOf(
                transaccion("INGRESOS", 10.0, "Efectivo", day),
                transaccion("INGRESOS", 99.0, "Efectivo", other),
            ),
            "2026-11-20",
            cashMethods,
        )

        assertEquals(1, resumen.cantidadMovimientos)
        assertEquals(1000L, resumen.totalIngresosCents)
    }

    @Test
    fun `resumenDia separates cash from other methods`() {
        val day = millisAt(2026, 10, 20)
        val resumen = Caja.resumenDia(
            listOf(
                transaccion("INGRESOS", 25.50, "Efectivo", day),
                transaccion("INGRESOS", 40.0, "Transferencia", day),
                transaccion("EGRESOS", 5.25, "Efectivo", day),
                transaccion("EGRESOS", 10.0, "Tarjeta de Crédito", day),
            ),
            "2026-11-20",
            cashMethods,
        )

        assertEquals(6550L, resumen.totalIngresosCents)
        assertEquals(1525L, resumen.totalEgresosCents)
        assertEquals(2550L, resumen.efectivoIngresosCents)
        assertEquals(525L, resumen.efectivoEgresosCents)
        assertEquals(6550L - 1525L, resumen.netoCents)
        assertEquals(2550L - 525L, resumen.efectivoNetoCents)
    }

    @Test
    fun `ingresos include the extra amount`() {
        val day = millisAt(2026, 10, 20)
        val resumen = Caja.resumenDia(
            listOf(transaccion("INGRESOS", 20.0, "Efectivo", day, extra = 2.5)),
            "2026-11-20",
            cashMethods,
        )

        assertEquals(2250L, resumen.totalIngresosCents)
        assertEquals(2250L, resumen.efectivoIngresosCents)
    }

    @Test
    fun `cash methods are matched ignoring case and spaces`() {
        val day = millisAt(2026, 10, 20)
        val resumen = Caja.resumenDia(
            listOf(
                transaccion("INGRESOS", 10.0, " efectivo ", day),
                transaccion("INGRESOS", 20.0, "DE UNA", day),
            ),
            "2026-11-20",
            listOf("Efectivo"),
        )

        assertEquals(1000L, resumen.efectivoIngresosCents)
    }

    @Test
    fun `split payment only counts the cash part in the cash drawer`() {
        val day = millisAt(2026, 10, 20)
        val resumen = Caja.resumenDia(
            listOf(
                Transaccion(
                    tipo = "INGRESOS",
                    monto = 15.0,
                    extra = 2.0,
                    metodoPago = "Efectivo",
                    pagos = listOf(
                        PagoParcial("Efectivo", 15.0),
                        PagoParcial("Transferencia", 2.0),
                    ),
                    timestamp = day,
                ),
            ),
            "2026-11-20",
            cashMethods,
        )

        assertEquals(1700L, resumen.totalIngresosCents)
        assertEquals(1500L, resumen.efectivoIngresosCents)
        assertEquals(1, resumen.cantidadMovimientos)

        val efectivo = resumen.metodos.first { it.metodo == "Efectivo" }
        val transferencia = resumen.metodos.first { it.metodo == "Transferencia" }
        assertEquals(1500L, efectivo.ingresosCents)
        assertEquals(200L, transferencia.ingresosCents)
        assertTrue(efectivo.esEfectivo)
        assertFalse(transferencia.esEfectivo)
    }

    @Test
    fun `esperado adds the opening float and difference is counted minus expected`() {
        val resumen = ResumenDia(
            fecha = "2026-11-20",
            totalIngresosCents = 10000,
            totalEgresosCents = 2000,
            efectivoIngresosCents = 7000,
            efectivoEgresosCents = 1000,
            cantidadMovimientos = 2,
            metodos = emptyList(),
            movimientos = emptyList(),
        )

        val esperado = Caja.esperadoCents(resumen, saldoInicialCents = 5000)
        assertEquals(11000L, esperado)
        assertEquals(1000L, Caja.diferenciaCents(12000L, esperado))
        assertEquals(EstadoDiferencia.SOBRA, Caja.estadoDiferencia(1000L))
        assertEquals(EstadoDiferencia.FALTA, Caja.estadoDiferencia(-1000L))
        assertEquals(EstadoDiferencia.CUADRA, Caja.estadoDiferencia(0L))
    }

    @Test
    fun `cierreDesactualizado detects added or removed movements`() {
        val day = millisAt(2026, 10, 20)
        val resumen = Caja.resumenDia(
            listOf(transaccion("INGRESOS", 10.0, "Efectivo", day)),
            "2026-11-20",
            cashMethods,
        )
        val cierre = CierreCaja(
            fecha = "2026-11-20",
            totalIngresos = 10.0,
            efectivoIngresos = 10.0,
            esperado = 10.0,
            contado = 10.0,
            cantidadMovimientos = 1,
        )
        assertFalse(Caja.cierreDesactualizado(cierre, resumen))

        val resumenConOtroMovimiento = Caja.resumenDia(
            listOf(
                transaccion("INGRESOS", 10.0, "Efectivo", day),
                transaccion("EGRESOS", 2.0, "Efectivo", day),
            ),
            "2026-11-20",
            cashMethods,
        )
        assertTrue(Caja.cierreDesactualizado(cierre, resumenConOtroMovimiento))
    }

    @Test
    fun `estadoDia marks past days with movements and no close`() {
        val day = millisAt(2026, 10, 20)
        val resumen = Caja.resumenDia(
            listOf(transaccion("INGRESOS", 10.0, "Efectivo", day)),
            "2026-11-20",
            cashMethods,
        )

        assertEquals(
            EstadoDia.SIN_CIERRE_CON_MOVIMIENTO,
            Caja.estadoDia("2026-11-20", resumen, null, hoy = "2026-11-21"),
        )
        assertEquals(
            EstadoDia.SIN_MOVIMIENTO,
            Caja.estadoDia(
                "2026-11-19",
                Caja.resumenDia(emptyList(), "2026-11-19", cashMethods),
                null,
                hoy = "2026-11-21",
            ),
        )
        assertEquals(
            EstadoDia.FUTURO,
            Caja.estadoDia("2026-11-22", resumen, null, hoy = "2026-11-21"),
        )
    }

    @Test
    fun `week starts on monday and includes seven days`() {
        // 2026-11-23 is a Monday.
        val week = DayKey.weekDates("2026-11-25")
        assertEquals("2026-11-23", week.first())
        assertEquals("2026-11-29", week.last())
        assertEquals(7, week.size)

        // Sunday belongs to the week that started the previous Monday.
        assertEquals("2026-11-23", DayKey.weekStart("2026-11-29"))
        assertEquals("2026-11-23", DayKey.weekStart("2026-11-23"))
    }

    @Test
    fun `week crosses month and year boundaries`() {
        val week = DayKey.weekDates("2026-01-01")
        assertEquals("2025-12-29", week.first())
        assertEquals("2026-01-04", week.last())
    }

    @Test
    fun `month lists every day and finds missing closes`() {
        val day = millisAt(2026, 10, 5)
        val mes = Caja.mes(
            listOf(transaccion("INGRESOS", 15.0, "Efectivo", day)),
            fecha = "2026-11-20",
            cashMethods = cashMethods,
            cierres = emptyMap(),
            hoy = "2026-11-30",
        )

        assertEquals(30, mes.dias.size)
        assertEquals(1, mes.faltantes.size)
        assertEquals("2026-11-05", mes.faltantes.first().fecha)
        assertEquals(0, mes.diferencias.size)
    }

    @Test
    fun `month does not flag future days or days without movements`() {
        val mes = Caja.mes(
            transacciones = emptyList(),
            fecha = "2026-11-20",
            cashMethods = cashMethods,
            cierres = emptyMap(),
            hoy = "2026-11-15",
        )

        assertEquals(0, mes.faltantes.size)
        assertTrue(mes.dias.take(15).all { it.estado == EstadoDia.SIN_MOVIMIENTO })
        assertTrue(mes.dias.drop(15).all { it.estado == EstadoDia.FUTURO })
    }

    @Test
    fun `closed day with difference appears in monthly differences`() {
        val day = millisAt(2026, 10, 5)
        val cierre = CierreCaja(
            fecha = "2026-11-05",
            esperado = 10.0,
            contado = 9.0,
            diferencia = -1.0,
            cantidadMovimientos = 1,
            totalIngresos = 10.0,
            efectivoIngresos = 10.0,
        )
        val mes = Caja.mes(
            transacciones = listOf(transaccion("INGRESOS", 10.0, "Efectivo", day)),
            fecha = "2026-11-20",
            cashMethods = cashMethods,
            cierres = mapOf("2026-11-05" to cierre),
            hoy = "2026-11-30",
        )

        assertEquals(0, mes.faltantes.size)
        assertEquals(1, mes.diferencias.size)
        assertEquals(-100L, mes.diferenciaTotalCents)
        assertEquals(EstadoDia.CERRADO_CON_DIFERENCIA, mes.diferencias.first().estado)
    }

    @Test
    fun `month flags a close whose movements changed`() {
        val day = millisAt(2026, 10, 5)
        val cierre = CierreCaja(
            fecha = "2026-11-05",
            esperado = 10.0,
            contado = 10.0,
            diferencia = 0.0,
            cantidadMovimientos = 1,
            totalIngresos = 10.0,
            efectivoIngresos = 10.0,
        )
        val mes = Caja.mes(
            transacciones = listOf(
                transaccion("INGRESOS", 10.0, "Efectivo", day),
                transaccion("INGRESOS", 15.0, "Efectivo", day),
            ),
            fecha = "2026-11-20",
            cashMethods = cashMethods,
            cierres = mapOf("2026-11-05" to cierre),
            hoy = "2026-11-30",
        )

        assertEquals(1, mes.desactualizados.size)
        assertEquals(EstadoDia.CERRADO_DESACTUALIZADO, mes.desactualizados.first().estado)
        assertEquals(0, mes.faltantes.size)
    }

    @Test
    fun `week totals include closed and open days`() {
        val monday = millisAt(2026, 10, 23)
        val tuesday = millisAt(2026, 10, 24)
        val cierreLunes = CierreCaja(
            fecha = "2026-11-23",
            saldoInicial = 0.0,
            esperado = 10.0,
            contado = 10.0,
            diferencia = 0.0,
            cantidadMovimientos = 1,
            totalIngresos = 10.0,
            efectivoIngresos = 10.0,
        )
        val semana = Caja.semana(
            transacciones = listOf(
                transaccion("INGRESOS", 10.0, "Efectivo", monday),
                transaccion("INGRESOS", 5.0, "Efectivo", tuesday),
            ),
            fecha = "2026-11-24",
            cashMethods = cashMethods,
            cierres = mapOf("2026-11-23" to cierreLunes),
            hoy = "2026-11-25",
        )

        assertEquals("2026-11-23", semana.inicio)
        assertEquals(7, semana.dias.size)
        assertEquals(1500L, semana.totalIngresosCents)
        assertEquals(1, semana.cierresCount)
        assertEquals(1, semana.faltantes.size)
        assertEquals("2026-11-24", semana.faltantes.first().fecha)
    }

    @Test
    fun `parseMonto accepts decimals and rejects negatives`() {
        assertEquals(12.5, Caja.parseMonto("12.50"))
        assertEquals(12.5, Caja.parseMonto("12,50"))
        assertEquals(0.0, Caja.parseMonto("0"))
        assertNull(Caja.parseMonto(""))
        assertNull(Caja.parseMonto("-1"))
        assertNull(Caja.parseMonto("abc"))
    }

    @Test
    fun `shift month keeps the day clamped to the last day`() {
        assertEquals("2026-02-28", DayKey.plusMonths("2026-01-31", 1))
        assertEquals("2026-01-28", DayKey.plusMonths("2026-02-28", -1))
    }

    @Test
    fun `diaCaja uses the opening amount as the initial cash`() {
        val day = millisAt(2026, 11, 14)
        val apertura = AperturaCaja(
            id = "2026-12-14",
            fecha = "2026-12-14",
            montoInicial = 50.0,
            abiertoEn = 1_000L,
            actualizadoEn = 1_000L,
        )

        val dia = Caja.diaCaja(
            transacciones = listOf(
                transaccion("INGRESOS", 20.0, "Efectivo", day),
                transaccion("EGRESOS", 5.0, "Efectivo", day),
            ),
            fecha = "2026-12-14",
            cashMethods = cashMethods,
            cierres = emptyMap(),
            hoy = "2026-12-14",
            aperturas = mapOf("2026-12-14" to apertura),
        )

        assertEquals(apertura, dia.apertura)
        assertEquals(6500L, dia.esperadoCents)
        assertNull(dia.cierre)
    }

    @Test
    fun `diaCaja keeps compatibility with legacy closes without opening`() {
        val day = millisAt(2026, 11, 14)
        val cierre = CierreCaja(
            id = "2026-12-14",
            fecha = "2026-12-14",
            saldoInicial = 30.0,
            totalIngresos = 20.0,
            efectivoIngresos = 20.0,
            esperado = 50.0,
            contado = 50.0,
            diferencia = 0.0,
            cantidadMovimientos = 1,
            cerradoEn = 2_000L,
        )

        val dia = Caja.diaCaja(
            transacciones = listOf(transaccion("INGRESOS", 20.0, "Efectivo", day)),
            fecha = "2026-12-14",
            cashMethods = cashMethods,
            cierres = mapOf("2026-12-14" to cierre),
            hoy = "2026-12-14",
        )

        assertEquals(cierre, dia.cierre)
        assertNull(dia.apertura)
        assertEquals(5000L, dia.esperadoCents)
    }
}
