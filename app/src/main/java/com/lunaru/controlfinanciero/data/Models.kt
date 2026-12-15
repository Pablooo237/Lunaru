package com.lunaru.controlfinanciero.data

import com.google.firebase.firestore.PropertyName
import java.util.Date

// NOTE: Firestore's toObject() maps via setters, so model properties must stay `var`.
// Repository code never mutates shared instances: it uses copy() before writing.

data class Negocio(
    @get:PropertyName("nombre_local") @set:PropertyName("nombre_local") var nombreLocal: String = "",
    var dueno: String = "",
    @get:PropertyName("estado_licencia") @set:PropertyName("estado_licencia") var estadoLicencia: String = "ACTIVO", // "ACTIVO" or "SUSPENDIDO"
    @get:PropertyName("fecha_vencimiento") @set:PropertyName("fecha_vencimiento") var fechaVencimiento: Date = Date(),
)

// Admin business picker: the Firestore document id is the owner's uid (tenant root).
data class NegocioListItem(
    val id: String = "",
    val negocio: Negocio = Negocio(),
)

data class Cliente(
    var id: String = "",
    var nombre: String = "",
    var apellido: String = "",
    var celular: String = ""
) {
    fun fullName() = "$nombre $apellido"
}

data class Cita(
    var id: String = "",
    var clienteId: String = "",
    var clienteNombre: String = "",
    var clienteCelular: String = "",
    var servicio: String = "",
    var empleadoId: String = "",
    var empleadoNombre: String = "",
    var fecha: String = "", // Format: YYYY-MM-DD
    var hora: String = "", // Format: HH:MM AM/PM
    var duracion: Int = 60, // Duration in minutes
    var timestamp: Long = 0L // Scheduling timestamp
)

/** Un pago parcial dentro de una transacción dividida entre varios métodos. */
data class PagoParcial(
    var metodo: String = "",
    var monto: Double = 0.0,
)

data class Transaccion(
    var id: String = "",
    var tipo: String = "", // "INGRESOS" or "EGRESOS"
    var concepto: String = "",
    var categoria: String = "",
    var monto: Double = 0.0,
    var extra: Double = 0.0, // Additional amount for ingress
    var empleado: String = "", // Associated employee (nombre, para compatibilidad)
    // Ficha de personal a la que pertenece el registro. Permite separar
    // comisiones aunque la colaboradora cambie de nombre o tenga dos fichas.
    var empleadoId: String = "",
    var metodoPago: String = "", // Cash, Transfer, etc. (legacy/primary method)
    var nota: String = "",
    var timestamp: Long = 0L, // System timestamp when created
    // Desglose cuando una venta se pagó con más de un método. Vacío en
    // transacciones viejas: en ese caso se usa `metodoPago` como siempre.
    var pagos: List<PagoParcial> = emptyList(),
)

/**
 * ¿Este registro pertenece a la ficha de personal? Se compara por id (lo nuevo)
 * y, si el registro es viejo y no tiene id, por nombre.
 */
fun Transaccion.esDeEmpleada(empleadoId: String, nombreCompleto: String): Boolean {
    if (this.empleadoId.isNotBlank()) return this.empleadoId == empleadoId
    return this.empleado.trim() == nombreCompleto.trim()
}

data class Empleado(
    var id: String = "",
    var nombre: String = "",
    var apellido: String = "",
    var comision: Double = 0.0, // Percentage, e.g. 10.0 for 10%
    var activa: Boolean = true,
    var color: String = "#FF2563EB"
) {
    fun fullName() = "$nombre $apellido"
}

data class SaaSConfig(
    var corteHour: Int = 11, // Limit cut-off hour (AM)
    var nightNotifyHour: Int = 19, // Night notify hour (PM)
    var hoursAhead: Int = 2, // Anticipation hours
    var whatsappTemplate: String = "Hola! Te recordamos que tienes una cita en {nombre_del_local} el día {fecha_cita} a la hora {hora_cita}. Te esperamos!",
    // Muestra un aviso al agendar para copiar el servicio/colaboradora y abrir WhatsApp.
    var appointmentWhatsappCopy: Boolean = false,
    var paymentMethods: List<String> = listOf("Efectivo", "De Una", "Transferencia", "Tarjeta de Crédito"),
    var expenseCategories: List<String> = listOf("Servicios", "Alquiler", "Suministros", "Personal", "Otros"),
    // Métodos que se cuentan físicamente en el arqueo de caja. El resto
    // (transferencias, tarjetas) solo se muestra como referencia.
    var cashMethods: List<String> = listOf("Efectivo"),
    // Acento visual del negocio (se sincroniza entre los dispositivos de la
    // cuenta). Valores válidos: EMERALD, ROSE, LAVENDER, CORAL, AQUA, GOLD, WINE.
    var themeAccent: String = "EMERALD",
)

/**
 * Cierre diario de caja. El id del documento en Firestore es la fecha
 * (`yyyy-MM-dd`), por lo que solo puede existir un cierre por día.
 *
 * Se guarda un resumen congelado del día para conservar lo que se contó,
 * aunque después se agreguen o borren movimientos. La app compara esos
 * totales contra el historial para detectar cierres desactualizados.
 */
data class CierreCaja(
    var id: String = "",
    var fecha: String = "", // yyyy-MM-dd
    var saldoInicial: Double = 0.0,
    var totalIngresos: Double = 0.0,
    var totalEgresos: Double = 0.0,
    var efectivoIngresos: Double = 0.0,
    var efectivoEgresos: Double = 0.0,
    var esperado: Double = 0.0,
    var contado: Double = 0.0,
    var diferencia: Double = 0.0,
    var cantidadMovimientos: Int = 0,
    var notas: String = "",
    var cerradoEn: Long = 0L,
    var actualizadoEn: Long = 0L,
)

/**
 * Apertura diaria de caja: el efectivo con el que se abre el cajón. El id del
 * documento en Firestore también es la fecha (`yyyy-MM-dd`), así que hay una
 * apertura por día. El cierre toma este monto como fondo inicial.
 */
data class AperturaCaja(
    var id: String = "",
    var fecha: String = "", // yyyy-MM-dd
    var montoInicial: Double = 0.0,
    var abiertoEn: Long = 0L,
    var actualizadoEn: Long = 0L,
)

data class Servicio(
    var id: String = "",
    var nombre: String = "",
    var precio: Double = 0.0,
    var descripcion: String = "",
    var esExtra: Boolean = false,
    // Duración estimada en minutos. 0 = sin duración configurada.
    var duracionMin: Int = 0,
)
