package com.bushbeck.cruzcontigo.model

import java.time.Instant
import java.util.UUID
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
enum class TipoSanguineo(val titulo: String) {
    @SerialName("A+") aPositivo("A+"),
    @SerialName("A-") aNegativo("A-"),
    @SerialName("B+") bPositivo("B+"),
    @SerialName("B-") bNegativo("B-"),
    @SerialName("AB+") abPositivo("AB+"),
    @SerialName("AB-") abNegativo("AB-"),
    @SerialName("O+") oPositivo("O+"),
    @SerialName("O-") oNegativo("O-"),
    desconocido("No lo sé"),
}

/** `titulo` es la etiqueta corta; `descripcion` lo explica para quien no es médico. */
@Serializable
enum class Severidad(val titulo: String, val descripcion: String) {
    leve("Leve", "Le molesta un poco (comezón, ronchas)"),
    moderada("Fuerte", "Le hace daño (vómito, mucha hinchazón)"),
    grave("Peligrosa", "Es peligroso (le falta el aire, se desmaya)"),
}

@Serializable
data class Alergia(val id: ID = UUID.randomUUID(), val nombre: String, val severidad: Severidad)

@Serializable
data class Enfermedad(val id: ID = UUID.randomUUID(), val nombre: String, val notas: String? = null)

@Serializable
data class FichaMedica(
    val familiarID: ID,
    val tipoSanguineo: TipoSanguineo? = null,
    val alergias: List<Alergia> = emptyList(),
    val enfermedades: List<Enfermedad> = emptyList(),
    val medicoTratante: String? = null,
    val institucionSalud: String? = null,
    val antecedentes: String? = null,
    val observaciones: String? = null,
    val ultimaActualizacion: Fecha = Instant.now(),
) {
    val errores: List<String>
        get() = buildList {
            if (tipoSanguineo == null) add("Selecciona el tipo sanguíneo (o “No lo sé”).")
            if (tieneDuplicados(alergias.map { it.nombre })) add("Hay alergias repetidas.")
            if (tieneDuplicados(enfermedades.map { it.nombre })) add("Hay enfermedades repetidas.")
            if ((medicoTratante?.length ?: 0) > 120) add("El médico tratante no puede superar 120 caracteres.")
            if ((institucionSalud?.length ?: 0) > 120) add("La institución no puede superar 120 caracteres.")
            if ((antecedentes?.length ?: 0) > 4000) add("Los antecedentes no pueden superar 4000 caracteres.")
            if ((observaciones?.length ?: 0) > 1000) add("Las observaciones no pueden superar 1000 caracteres.")
        }

    val esValida: Boolean get() = errores.isEmpty()

    /** Lo que un paramédico necesita y todavía no está registrado. */
    val datosPendientes: List<String>
        get() = buildList {
            if (tipoSanguineo == null || tipoSanguineo == TipoSanguineo.desconocido) add("tipo de sangre")
            if (medicoTratante == null) add("su doctor")
            if (institucionSalud == null) add("dónde se atiende")
        }

    val tieneDetalles: Boolean
        get() = medicoTratante != null || institucionSalud != null || antecedentes != null || observaciones != null

    private fun tieneDuplicados(nombres: List<String>): Boolean {
        val normalizados = nombres.map { it.trim().lowercase(esMX) }
        return normalizados.toSet().size != normalizados.size
    }
}
