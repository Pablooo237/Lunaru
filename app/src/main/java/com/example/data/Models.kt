package com.example.data

import com.google.firebase.firestore.PropertyName
import java.util.Date

data class Negocio(
    @get:PropertyName("nombre_local") @set:PropertyName("nombre_local") var nombreLocal: String = "",
    var dueno: String = "",
    @get:PropertyName("estado_licencia") @set:PropertyName("estado_licencia") var estadoLicencia: String = "ACTIVO", // "ACTIVO" or "SUSPENDIDO"
    @get:PropertyName("fecha_vencimiento") @set:PropertyName("fecha_vencimiento") var fechaVencimiento: Date = Date(),
    @get:PropertyName("auth_id") @set:PropertyName("auth_id") var authId: String = "",
    var celular: String = "",
    @get:PropertyName("is_trial") @set:PropertyName("is_trial") var isTrial: Boolean = false,
    var plan: String = "BASIC"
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

data class Transaccion(
    var id: String = "",
    var tipo: String = "", // "INGRESOS" or "EGRESOS"
    var concepto: String = "",
    var categoria: String = "",
    var monto: Double = 0.0,
    var extra: Double = 0.0, // Additional amount for ingress
    var empleado: String = "", // Associated employee
    var metodoPago: String = "", // Cash, Transfer, etc.
    var nota: String = "",
    var timestamp: Long = 0L // System timestamp when created
)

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
    var paymentMethods: List<String> = listOf("Efectivo", "De Una", "Transferencia", "Tarjeta de Crédito"),
    var expenseCategories: List<String> = listOf("Servicios", "Alquiler", "Suministros", "Personal", "Otros")
)

data class Servicio(
    var id: String = "",
    var nombre: String = "",
    var precio: Double = 0.0,
    var descripcion: String = "",
    var esExtra: Boolean = false
)
