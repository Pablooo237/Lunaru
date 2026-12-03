package com.lunaru.controlfinanciero.data

/**
 * Reglas del pago dividido.
 *
 * Una transacción sigue siendo **un solo movimiento**: el total vive en
 * `monto` (+ `extra` en ingresos) y `pagos` solo reparte ese total entre
 * métodos. Las transacciones viejas no tienen `pagos`, así que se comportan
 * como siempre usando `metodoPago`.
 */
object Pagos {

    /** Total del movimiento en centavos (base + extra en ingresos). */
    fun totalCents(trans: Transaccion): Long =
        if (trans.tipo == "INGRESOS") Money.incomeCents(trans) else Money.expenseCents(trans)

    fun sumaCents(pagos: List<PagoParcial>): Long =
        pagos.sumOf { Money.toCents(it.monto) }

    /**
     * ¿El desglose es usable? Debe tener al menos un pago, métodos no vacíos,
     * montos positivos, ningún método repetido y sumar exactamente el total.
     */
    fun sonValidos(pagos: List<PagoParcial>, totalCents: Long): Boolean {
        if (pagos.isEmpty() || totalCents <= 0L) return false
        if (pagos.any { it.metodo.isBlank() || !it.monto.isFinite() || it.monto <= 0.0 }) return false
        val metodos = pagos.map { it.metodo.trim().lowercase() }
        if (metodos.toSet().size != metodos.size) return false
        return sumaCents(pagos) == totalCents
    }

    /**
     * Pagos efectivos de una transacción.
     *
     * Si el desglose guardado es válido se usa tal cual. Si no (venta vieja,
     * datos incompletos o una suma que no cuadra) se cae al método único
     * `metodoPago`, para que los totales de caja nunca se descuadren.
     */
    fun efectivos(trans: Transaccion): List<PagoParcial> {
        val total = totalCents(trans)
        val registrados = trans.pagos
        if (registrados.isNotEmpty() && sonValidos(registrados, total)) {
            return registrados
        }
        if (total <= 0L) return emptyList()
        return listOf(
            PagoParcial(
                metodo = trans.metodoPago.ifBlank { "No especificado" },
                monto = Money.fromCents(total),
            ),
        )
    }

    /** ¿La transacción se pagó (total o parcialmente) con [metodo]? */
    fun usaMetodo(trans: Transaccion, metodo: String): Boolean =
        efectivos(trans).any { it.metodo.trim().equals(metodo.trim(), ignoreCase = true) }

    /**
     * Texto para listas: el método solo si fue un pago único, o el desglose
     * completo ("Efectivo $15.00 + Transferencia $2.00") si fue dividido.
     */
    fun resumen(trans: Transaccion, formatMoney: (Double) -> String): String {
        val pagos = efectivos(trans)
        if (pagos.size <= 1) {
            return pagos.firstOrNull()?.metodo ?: trans.metodoPago.ifBlank { "No especificado" }
        }
        return pagos.joinToString(" + ") { pago ->
            "${pago.metodo} ${formatMoney(pago.monto)}"
        }
    }

    /**
     * Resumen compacto para listas: solo nombres, máximo dos métodos visibles
     * y "+N" si hay más. Evita que una venta dividida ocupe toda la fila.
     */
    fun resumenCorto(trans: Transaccion): String {
        val metodos = efectivos(trans)
            .map { it.metodo.trim() }
            .filter { it.isNotBlank() }
            .distinctBy { it.lowercase() }
        if (metodos.isEmpty()) {
            return trans.metodoPago.ifBlank { "No especificado" }
        }
        val visibles = metodos.take(2)
        val restantes = metodos.size - visibles.size
        return visibles.joinToString(" · ") + if (restantes > 0) " +$restantes" else ""
    }

    /** Desglose completo con montos (se usa solo cuando hay más de un método). */
    fun resumenConMontos(trans: Transaccion, formatMoney: (Double) -> String): String =
        efectivos(trans).joinToString(" · ") { pago ->
            "${pago.metodo} ${formatMoney(pago.monto)}"
        }

    /** Balance de ingresos/egresos por método para un conjunto de transacciones. */
    fun balancePorMetodo(transacciones: List<Transaccion>): List<BalanceMetodo> {
        val ingresos = mutableMapOf<String, Long>()
        val egresos = mutableMapOf<String, Long>()

        transacciones.forEach { trans ->
            val esIngreso = trans.tipo == "INGRESOS"
            efectivos(trans).forEach { pago ->
                val monto = Money.toCents(pago.monto)
                if (esIngreso) {
                    ingresos[pago.metodo] = (ingresos[pago.metodo] ?: 0L) + monto
                } else {
                    egresos[pago.metodo] = (egresos[pago.metodo] ?: 0L) + monto
                }
            }
        }

        return (ingresos.keys + egresos.keys)
            .map { metodo ->
                BalanceMetodo(
                    metodo = metodo,
                    ingresosCents = ingresos[metodo] ?: 0L,
                    egresosCents = egresos[metodo] ?: 0L,
                )
            }
            .sortedByDescending { it.netoCents }
    }
}

data class BalanceMetodo(
    val metodo: String,
    val ingresosCents: Long,
    val egresosCents: Long,
) {
    val netoCents: Long get() = ingresosCents - egresosCents
}
