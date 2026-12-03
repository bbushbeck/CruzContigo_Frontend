package com.bushbeck.cruzcontigo.model

import java.time.Duration
import java.time.Instant
import kotlinx.serialization.Serializable

@Serializable
data class InvitacionEnviada(
    val id: ID,
    val telefono: String? = null,
    val rol: RolAcceso,
    val relacion: String? = null,
    val accesoHasta: Fecha? = null,
    val permisoFicha: Boolean,
    val expiraEn: Fecha,
) {
    val destino: String get() = telefono ?: "Con enlace"
}

@Serializable
data class RespuestaRed(
    val puedeInvitar: Boolean,
    val miembros: List<MiembroAcceso>,
    val invitaciones: List<InvitacionEnviada>,
)

@Serializable
data class SolicitudInvitacion(
    val telefono: String? = null,
    val rol: RolAcceso = RolAcceso.cocuidador,
    val relacion: String? = null,
    val accesoHasta: Fecha? = null,
    val permisoFicha: Boolean = false,
    val versionAviso: String = AvisoPrivacidad.version,
    val aceptaAviso: Boolean = false,
) {
    val errores: List<String>
        get() = buildList {
            if (telefono != null && telefono.digitos().length != 10) add("Escribe un teléfono de 10 dígitos.")
            if (rol !in RolAcceso.invitables) add("Elige qué podrá hacer.")
            if (rol == RolAcceso.temporal) {
                val ahora = Instant.now()
                if (accesoHasta == null) {
                    add("Elige hasta cuándo dura el acceso.")
                } else {
                    if (accesoHasta <= ahora) add("La fecha de vencimiento debe ser futura.")
                    if (accesoHasta > ahora + Duration.ofDays(diasMaximos)) {
                        add("El acceso temporal dura como máximo un año.")
                    }
                }
            }
            if ((relacion?.length ?: 0) > 40) add("La relación no puede superar 40 caracteres.")
            if (!aceptaAviso) add("Debes aceptar el aviso de privacidad.")
        }

    val esValida: Boolean get() = errores.isEmpty()

    /** Lo que se envía: sin formato y sin datos que no aplican al rol. */
    val limpia: SolicitudInvitacion
        get() = copy(
            telefono = telefono?.digitos(),
            relacion = relacion?.oNulo(),
            accesoHasta = accesoHasta.takeIf { rol == RolAcceso.temporal },
            permisoFicha = permisoFicha && rol == RolAcceso.temporal,
            versionAviso = AvisoPrivacidad.version,
        )

    companion object {
        const val diasMaximos = 365L
    }
}

@Serializable
data class InvitacionCreada(val invitacion: InvitacionEnviada, val codigo: String, val enlace: String) {
    fun mensaje(nombre: String): String =
        """
        Te invito a cuidar a $nombre conmigo en CruzContigo.

        Abre este enlace en tu teléfono: $enlace

        O en la app ve a Más → Red de cuidado → Tengo un código y escribe: $codigo

        El código sirve una sola vez y vence el ${invitacion.expiraEn.fechaLarga}.
        """.trimIndent()
}

@Serializable
data class InvitacionRecibida(
    val id: ID,
    val familiarNombre: String,
    val rol: RolAcceso,
    val relacion: String? = null,
    val accesoHasta: Fecha? = null,
    val permisoFicha: Boolean,
    val expiraEn: Fecha,
    val invitadaPor: String,
)

@Serializable
data class ResultadoAceptacion(val familiarID: ID, val nombre: String, val rol: RolAcceso)

object CodigoInvitacion {
    const val largo = 10

    /** Mayúsculas y sin guiones ni espacios, como lo compara el servidor. */
    fun normalizar(texto: String): String = texto.uppercase(esMX).filter { it in 'A'..'Z' || it in '0'..'9' }

    /** Lo muestra en dos bloques fáciles de dictar: ABCDE-FGHJK. */
    fun formatear(texto: String): String {
        val limpio = normalizar(texto)
        return if (limpio.length <= 5) limpio else "${limpio.take(5)}-${limpio.drop(5).take(largo - 5)}"
    }

    fun esCompleto(texto: String): Boolean = normalizar(texto).length == largo

    /** `cruzcontigo://invitacion/ABCDEFGHJK` → `ABCDEFGHJK` */
    fun desdeEnlace(enlace: String): String? {
        val uri = runCatching { java.net.URI(enlace) }.getOrNull() ?: return null
        if (!uri.scheme.equals("cruzcontigo", ignoreCase = true)) return null
        if (!uri.host.equals("invitacion", ignoreCase = true)) return null
        return normalizar(uri.path.orEmpty().substringAfterLast('/')).takeIf { it.length == largo }
    }
}

@Serializable
data class ContactoRegistrado(
    val id: ID,
    val nombre: String,
    val telefono: String,
    val parentesco: String? = null,
    val prioridad: Int,
)

@Serializable
data class SolicitudContacto(
    val nombre: String = "",
    val telefono: String = "",
    val parentesco: String? = null,
) {
    val errores: List<String>
        get() = buildList {
            if (nombre.trim().length < 2) add("Escribe el nombre.")
            if (telefono.digitos().length !in 10..15) add("Escribe un teléfono de 10 dígitos.")
        }

    val esValida: Boolean get() = errores.isEmpty()

    val limpia: SolicitudContacto
        get() = SolicitudContacto(
            nombre = nombre.trim(),
            telefono = (if (telefono.startsWith("+")) "+" else "") + telefono.digitos(),
            parentesco = parentesco?.oNulo(),
        )

    companion object {
        val parentescosSugeridos =
            listOf("Hija", "Hijo", "Pareja", "Hermana", "Hermano", "Vecina", "Vecino", "Amistad")
    }
}
