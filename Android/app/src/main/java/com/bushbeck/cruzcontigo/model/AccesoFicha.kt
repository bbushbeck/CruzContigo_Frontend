package com.bushbeck.cruzcontigo.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
enum class RolAcceso(val valor: String, val titulo: String, val descripcion: String) {
    titular("titular", "Titular", "Dueña de la información médica."),
    administrador("administrador", "Responsable", "Edita toda la información y administra el perfil, igual que tú."),
    cocuidador("cocuidador", "Cocuidador", "Consulta y edita la ficha, los medicamentos y los recordatorios."),
    @SerialName("solo_lectura")
    soloLectura("solo_lectura", "Solo lectura", "Consulta la información sin poder cambiarla."),
    temporal(
        "temporal", "Temporal",
        "Para un cuidador de apoyo: ve recordatorios, contactos de emergencia y el diario hasta la fecha que elijas. No ve la ficha médica salvo que lo permitas.",
    ),
    profesional(
        "profesional", "Profesional de salud",
        "Consulta solo la ficha médica por tiempo limitado. Su institución debe tener convenio con Cruz Roja y cada consulta queda registrada.",
    );

    companion object {
        val autorizables = listOf(cocuidador, soloLectura, profesional)

        /** Roles con los que se invita a la red de cuidado (HU-17). */
        val invitables = listOf(cocuidador, soloLectura, temporal, administrador)
    }
}

@Serializable
enum class EstadoAcceso { invitado, activo, revocado, vencido }

@Serializable
data class MiembroAcceso(
    val id: ID,
    val nombre: String? = null,
    val telefono: String? = null,
    val rol: RolAcceso,
    val relacion: String? = null,
    val estado: EstadoAcceso,
    val venceEn: Fecha? = null,
    val esTuCuenta: Boolean,
    val permisoFicha: Boolean? = null,
) {
    val nombreVisible: String get() = nombre?.ifEmpty { null } ?: telefono ?: "Cuenta sin nombre"

    /** La persona titular y la propia cuenta no se pueden retirar desde aquí. */
    val revocable: Boolean get() = !esTuCuenta && rol != RolAcceso.titular
}

@Serializable
data class RespuestaAccesos(val versionAviso: String, val miembros: List<MiembroAcceso>)

@Serializable
data class SolicitudAcceso(
    val telefono: String = "",
    val rol: RolAcceso = RolAcceso.cocuidador,
    val relacion: String? = null,
    val diasVigencia: Int? = null,
    val versionAviso: String = AvisoPrivacidad.version,
    val aceptaAviso: Boolean = false,
) {
    val errores: List<String>
        get() = buildList {
            if (telefono.digitos().length != 10) add("Escribe un teléfono de 10 dígitos.")
            if (rol !in RolAcceso.autorizables) add("Elige el tipo de acceso.")
            if (rol == RolAcceso.profesional && (diasVigencia ?: 0) !in diasProfesional) {
                add("El acceso profesional dura de 1 a 30 días.")
            }
            if ((relacion?.length ?: 0) > 40) add("La relación no puede superar 40 caracteres.")
            if (!aceptaAviso) add("Debes aceptar el aviso de privacidad.")
        }

    val esValida: Boolean get() = errores.isEmpty()

    companion object {
        val diasProfesional = 1..30
    }
}

@Serializable
data class RegistroConsentimiento(
    val id: ID,
    val accion: Accion,
    val rol: RolAcceso,
    val versionAviso: String,
    val fecha: Fecha,
    val otorgadoPor: Persona,
    val usuario: Persona,
) {
    @Serializable
    enum class Accion {
        autorizar, revocar,
        @SerialName("compartir_qr") compartirQR,
        @SerialName("retirar_qr") retirarQR,
    }

    @Serializable
    data class Persona(val nombre: String? = null, val telefono: String? = null) {
        val visible: String get() = nombre?.ifEmpty { null } ?: telefono ?: "Cuenta sin nombre"
    }

    val descripcion: String
        get() = when (accion) {
            Accion.autorizar -> "${otorgadoPor.visible} autorizó a ${usuario.visible} como ${rol.titulo.lowercase(esMX)}"
            Accion.revocar -> "${otorgadoPor.visible} retiró el acceso de ${usuario.visible}"
            Accion.compartirQR -> "${otorgadoPor.visible} permitió el código QR de emergencia"
            Accion.retirarQR -> "${otorgadoPor.visible} retiró el código QR de emergencia"
        }
}

@Serializable
data class EstadoQR(val consentido: Boolean, val fecha: Fecha? = null, val versionAviso: String)

@Serializable
data class SolicitudQR(
    val consentido: Boolean,
    val versionAviso: String? = null,
    val aceptaAviso: Boolean? = null,
)

object AvisoPrivacidad {
    const val version = "2026-11"

    const val texto =
        "Al autorizar este acceso, compartes datos médicos sensibles: tipo sanguíneo, alergias, " +
            "enfermedades, antecedentes, médico tratante e institución de salud. La otra persona solo " +
            "verá lo que su tipo de acceso permite. CruzContigo guarda quién autorizó, a quién, cuándo " +
            "y con qué versión de este aviso. Puedes retirar el acceso en cualquier momento y se aplica " +
            "en la siguiente consulta. Los datos se tratan conforme a la LFPDPPP."
}
