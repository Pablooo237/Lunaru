package com.lunaru.controlfinanciero.data

/**
 * Cálculos puros de la caja diaria/semanal/mensual.
 *
 * Regla del negocio: el arqueo físico solo compara **efectivo**. Los demás
 * métodos (transferencia, tarjeta, etc.) se muestran como referencia y no
 * entran en "debería haber", porque no están en el cajón.
 */
object Caja {

    /** ¿El método de pago suma al efectivo físico? Comparación sin distinguir mayúsculas. */
    fun esEfectivo(metodo: String, cashMethods: List<String>): Boolean {
        val normalized = metodo.trim()
        return cashMethods.any { it.trim().equals(normalized, ignoreCase = true) }
    }

    /** Resumen de todos los movimientos de un día. */
    fun resumenDia(
        transacciones: List<Transaccion>,
        fecha: String,
        cashMethods: List<String>,
    ): ResumenDia {
        val delDia = transacciones
            .filter { DayKey.matches(it.timestamp, fecha) }
            .sortedByDescending { it.timestamp }

        var totalIngresos = 0L
        var totalEgresos = 0L
        var efectivoIngresos = 0L
        var efectivoEgresos = 0L
        val porMetodo = linkedMapOf<String, MetodoResumen>()

        delDia.forEach { trans ->
            val esIngreso = trans.tipo == "INGRESOS"
            val monto = if (esIngreso) Money.incomeCents(trans) else Money.expenseCents(trans)
            if (esIngreso) {
                totalIngresos += monto
            } else {
                totalEgresos += monto
            }

            // Un pago dividido reparte el mismo movimiento entre varios métodos:
            // solo la parte en efectivo entra al arqueo, y cada método suma su parte.
            val pagos = Pagos.efectivos(trans).ifEmpty {
                listOf(PagoParcial(trans.metodoPago.ifBlank { "No especificado" }, 0.0))
            }
            pagos.forEach { pago ->
                val metodo = pago.metodo.ifBlank { "No especificado" }
                val montoPago = Money.toCents(pago.monto)
                val efectivo = esEfectivo(metodo, cashMethods)

                if (esIngreso) {
                    if (efectivo) efectivoIngresos += montoPago
                } else {
                    if (efectivo) efectivoEgresos += montoPago
                }

                val actual = porMetodo[metodo]
                porMetodo[metodo] = if (actual == null) {
                    MetodoResumen(
                        metodo = metodo,
                        ingresosCents = if (esIngreso) montoPago else 0L,
                        egresosCents = if (esIngreso) 0L else montoPago,
                        cantidad = 1,
                        esEfectivo = efectivo,
                    )
                } else {
                    actual.copy(
                        ingresosCents = actual.ingresosCents + if (esIngreso) montoPago else 0L,
                        egresosCents = actual.egresosCents + if (esIngreso) 0L else montoPago,
                        cantidad = actual.cantidad + 1,
                    )
                }
            }
        }

        return ResumenDia(
            fecha = fecha,
            totalIngresosCents = totalIngresos,
            totalEgresosCents = totalEgresos,
            efectivoIngresosCents = efectivoIngresos,
            efectivoEgresosCents = efectivoEgresos,
            cantidadMovimientos = delDia.size,
            metodos = porMetodo.values.toList(),
            movimientos = delDia,
        )
    }

    /** Esperado en el cajón: fondo inicial + entradas en efectivo - salidas en efectivo. */
    fun esperadoCents(resumen: ResumenDia, saldoInicialCents: Long): Long =
        saldoInicialCents + resumen.efectivoIngresosCents - resumen.efectivoEgresosCents

    fun diferenciaCents(contadoCents: Long, esperadoCents: Long): Long =
        contadoCents - esperadoCents

    fun estadoDiferencia(diferenciaCents: Long): EstadoDiferencia = when {
        diferenciaCents > 0 -> EstadoDiferencia.SOBRA
        diferenciaCents < 0 -> EstadoDiferencia.FALTA
        else -> EstadoDiferencia.CUADRA
    }

    /** ¿Los movimientos del día cambiaron desde que se cerró? */
    fun cierreDesactualizado(cierre: CierreCaja, resumen: ResumenDia): Boolean {
        return cierre.cantidadMovimientos != resumen.cantidadMovimientos ||
            Money.toCents(cierre.totalIngresos) != resumen.totalIngresosCents ||
            Money.toCents(cierre.totalEgresos) != resumen.totalEgresosCents ||
            Money.toCents(cierre.efectivoIngresos) != resumen.efectivoIngresosCents ||
            Money.toCents(cierre.efectivoEgresos) != resumen.efectivoEgresosCents
    }

    fun estadoDia(
        fecha: String,
        resumen: ResumenDia,
        cierre: CierreCaja?,
        hoy: String = DayKey.current(),
    ): EstadoDia {
        if (fecha > hoy) return EstadoDia.FUTURO
        if (cierre != null) {
            if (cierreDesactualizado(cierre, resumen)) return EstadoDia.CERRADO_DESACTUALIZADO
            return if (Money.toCents(cierre.diferencia) != 0L) {
                EstadoDia.CERRADO_CON_DIFERENCIA
            } else {
                EstadoDia.CERRADO_CUADRADO
            }
        }
        return if (resumen.cantidadMovimientos > 0) {
            EstadoDia.SIN_CIERRE_CON_MOVIMIENTO
        } else {
            EstadoDia.SIN_MOVIMIENTO
        }
    }

    fun diaCaja(
        transacciones: List<Transaccion>,
        fecha: String,
        cashMethods: List<String>,
        cierres: Map<String, CierreCaja>,
        hoy: String = DayKey.current(),
        aperturas: Map<String, AperturaCaja> = emptyMap(),
    ): DiaCaja {
        val resumen = resumenDia(transacciones, fecha, cashMethods)
        val cierre = cierres[fecha]
        val apertura = aperturas[fecha]
        // Compatibilidad: los cierres viejos guardaban el fondo inicial sin
        // documento de apertura.
        val saldoBaseCents = cierre?.let { Money.toCents(it.saldoInicial) }
            ?: apertura?.let { Money.toCents(it.montoInicial) }
            ?: 0L
        val esperado = cierre?.let { Money.toCents(it.esperado) }
            ?: esperadoCents(resumen, saldoBaseCents)
        return DiaCaja(
            fecha = fecha,
            resumen = resumen,
            cierre = cierre,
            apertura = apertura,
            estado = estadoDia(fecha, resumen, cierre, hoy),
            esperadoCents = esperado,
            diferenciaCents = cierre?.let { Money.toCents(it.diferencia) } ?: 0L,
        )
    }

    fun semana(
        transacciones: List<Transaccion>,
        fecha: String,
        cashMethods: List<String>,
        cierres: Map<String, CierreCaja>,
        hoy: String = DayKey.current(),
        aperturas: Map<String, AperturaCaja> = emptyMap(),
    ): SemanaCaja {
        val inicio = DayKey.weekStart(fecha)
        val dias = DayKey.weekDates(fecha).map { dia ->
            diaCaja(transacciones, dia, cashMethods, cierres, hoy, aperturas)
        }
        return SemanaCaja(
            inicio = inicio,
            fin = dias.lastOrNull()?.fecha ?: inicio,
            dias = dias,
            totalIngresosCents = dias.sumOf { it.resumen.totalIngresosCents },
            totalEgresosCents = dias.sumOf { it.resumen.totalEgresosCents },
            efectivoIngresosCents = dias.sumOf { it.resumen.efectivoIngresosCents },
            efectivoEgresosCents = dias.sumOf { it.resumen.efectivoEgresosCents },
            cierresCount = dias.count { it.cierre != null },
            faltantes = dias.filter { it.estado == EstadoDia.SIN_CIERRE_CON_MOVIMIENTO },
            diferencias = dias.filter {
                it.cierre != null && it.diferenciaCents != 0L
            },
            desactualizados = dias.filter { it.estado == EstadoDia.CERRADO_DESACTUALIZADO },
        )
    }

    fun mes(
        transacciones: List<Transaccion>,
        fecha: String,
        cashMethods: List<String>,
        cierres: Map<String, CierreCaja>,
        hoy: String = DayKey.current(),
        aperturas: Map<String, AperturaCaja> = emptyMap(),
    ): MesCaja {
        val mes = DayKey.month(fecha)
        val dias = DayKey.datesOfMonth(fecha).map { dia ->
            diaCaja(transacciones, dia, cashMethods, cierres, hoy, aperturas)
        }
        return MesCaja(
            mes = mes,
            dias = dias,
            totalIngresosCents = dias.sumOf { it.resumen.totalIngresosCents },
            totalEgresosCents = dias.sumOf { it.resumen.totalEgresosCents },
            efectivoIngresosCents = dias.sumOf { it.resumen.efectivoIngresosCents },
            efectivoEgresosCents = dias.sumOf { it.resumen.efectivoEgresosCents },
            cierresCount = dias.count { it.cierre != null },
            faltantes = dias.filter { it.estado == EstadoDia.SIN_CIERRE_CON_MOVIMIENTO },
            diferencias = dias.filter { it.diferenciaCents != 0L },
            desactualizados = dias.filter { it.estado == EstadoDia.CERRADO_DESACTUALIZADO },
            diferenciaTotalCents = dias.sumOf { it.diferenciaCents },
        )
    }

    /** Detecta si el texto ingresado en "contado" es un monto válido (>= 0). */
    fun parseMonto(texto: String): Double? {
        val clean = texto.trim().replace(" ", "").replace(",", ".")
        if (clean.isEmpty()) return null
        val value = clean.toDoubleOrNull() ?: return null
        return if (value.isFinite() && value >= 0.0) value else null
    }
}

data class MetodoResumen(
    val metodo: String,
    val ingresosCents: Long,
    val egresosCents: Long,
    val cantidad: Int,
    val esEfectivo: Boolean,
) {
    val netoCents: Long get() = ingresosCents - egresosCents
}

data class ResumenDia(
    val fecha: String,
    val totalIngresosCents: Long,
    val totalEgresosCents: Long,
    val efectivoIngresosCents: Long,
    val efectivoEgresosCents: Long,
    val cantidadMovimientos: Int,
    val metodos: List<MetodoResumen>,
    val movimientos: List<Transaccion>,
) {
    val netoCents: Long get() = totalIngresosCents - totalEgresosCents
    val efectivoNetoCents: Long get() = efectivoIngresosCents - efectivoEgresosCents
}

data class DiaCaja(
    val fecha: String,
    val resumen: ResumenDia,
    val cierre: CierreCaja?,
    val estado: EstadoDia,
    val esperadoCents: Long,
    val diferenciaCents: Long,
    val apertura: AperturaCaja? = null,
)

data class SemanaCaja(
    val inicio: String,
    val fin: String,
    val dias: List<DiaCaja>,
    val totalIngresosCents: Long,
    val totalEgresosCents: Long,
    val efectivoIngresosCents: Long,
    val efectivoEgresosCents: Long,
    val cierresCount: Int,
    val faltantes: List<DiaCaja>,
    val diferencias: List<DiaCaja>,
    val desactualizados: List<DiaCaja>,
)

data class MesCaja(
    val mes: String,
    val dias: List<DiaCaja>,
    val totalIngresosCents: Long,
    val totalEgresosCents: Long,
    val efectivoIngresosCents: Long,
    val efectivoEgresosCents: Long,
    val cierresCount: Int,
    val faltantes: List<DiaCaja>,
    val diferencias: List<DiaCaja>,
    val desactualizados: List<DiaCaja>,
    val diferenciaTotalCents: Long,
)

enum class EstadoDia {
    CERRADO_CUADRADO,
    CERRADO_CON_DIFERENCIA,
    CERRADO_DESACTUALIZADO,
    SIN_CIERRE_CON_MOVIMIENTO,
    SIN_MOVIMIENTO,
    FUTURO,
}

enum class EstadoDiferencia {
    CUADRA,
    SOBRA,
    FALTA,
}
