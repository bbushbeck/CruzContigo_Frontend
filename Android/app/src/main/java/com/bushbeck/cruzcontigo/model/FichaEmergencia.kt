package com.bushbeck.cruzcontigo.model

import java.time.Instant
import kotlinx.serialization.Serializable

@Serializable
data class MedicamentoEmergencia(val nombre: String, val dosis: String, val frecuencia: String? = null) {
    val detalle: String get() = listOfNotNull(dosis, frecuencia).filter { it.isNotEmpty() }.joinToString(" · ")
}

@Serializable
data class ContactoEmergencia(val nombre: String, val detalle: String, val telefono: String) {
    val esPropio: Boolean get() = detalle == detallePropio

    companion object {
        const val detallePropio = "Su teléfono"
    }
}

@Serializable
data class FichaEmergencia(
    val familiarID: ID,
    val nombre: String,
    val edad: Int? = null,
    val tipoSanguineo: TipoSanguineo? = null,
    val alergias: List<Alergia> = emptyList(),
    val enfermedades: List<Enfermedad> = emptyList(),
    val observaciones: String? = null,
    val medicamentos: List<MedicamentoEmergencia> = emptyList(),
    /** Primero los contactos de emergencia en su orden (RF-15) y al final su propio teléfono. */
    val contactos: List<ContactoEmergencia> = emptyList(),
    /** Copia del consentimiento de la persona titular al momento de sincronizar. */
    val qrConsentido: Boolean = false,
    val actualizada: Fecha,
) {
    /**
     * Texto plano para el QR: se lee con la cámara de cualquier teléfono, sin la app
     * ni internet. Se limita para que el código siga siendo legible.
     */
    val textoQR: String
        get() = buildList {
            add("CRUZCONTIGO · FICHA DE EMERGENCIA")
            add("Nombre: $nombre" + (edad?.let { " ($it años)" } ?: ""))
            add("Sangre: ${tipoSanguineo?.titulo ?: "No lo sé"}")
            val lista = alergias.map { if (it.severidad == Severidad.grave) "${it.nombre} (PELIGROSA)" else it.nombre }
            add("Alergias: ${lista.joinToString(", ").ifEmpty { "Ninguna conocida" }}")
            if (enfermedades.isNotEmpty()) add("Enfermedades: ${enfermedades.joinToString(", ") { it.nombre }}")
            if (medicamentos.isNotEmpty()) {
                add("Medicamentos: " + medicamentos.joinToString("; ") { "${it.nombre} ${it.detalle}" })
            }
            observaciones?.let { add("Notas: $it") }
            contactos.forEach { add("Contacto: ${it.nombre} ${it.telefono}") }
            add("Actualizada: ${actualizada.fechaNumerica}")
        }.joinToString("\n").take(1200)

    companion object {
        fun generar(
            familiar: Familiar,
            ficha: FichaMedica?,
            medicamentos: List<Medication>,
            qrConsentido: Boolean,
            contactos: List<ContactoRegistrado> = emptyList(),
            fecha: Instant = Instant.now(),
        ): FichaEmergencia {
            val propio = familiar.telefono?.ifEmpty { null }
                ?.let { ContactoEmergencia(familiar.nombre, ContactoEmergencia.detallePropio, it) }
            return FichaEmergencia(
                familiarID = familiar.id,
                nombre = familiar.nombreCompleto,
                edad = familiar.edad,
                tipoSanguineo = ficha?.tipoSanguineo,
                alergias = ficha?.alergias.orEmpty(),
                enfermedades = ficha?.enfermedades.orEmpty(),
                observaciones = ficha?.observaciones,
                medicamentos = medicamentos
                    .filter { it.status == MedicationStatus.active }
                    .map { MedicamentoEmergencia(it.name, it.doseLabel, it.frequency) },
                contactos = contactos(contactos, propio),
                qrConsentido = qrConsentido,
                actualizada = fecha,
            )
        }

        fun contactos(registrados: List<ContactoRegistrado>, propio: ContactoEmergencia?): List<ContactoEmergencia> =
            registrados.sortedBy { it.prioridad }
                .map { ContactoEmergencia(it.nombre, it.parentesco ?: "Contacto ${it.prioridad}", it.telefono) } +
                listOfNotNull(propio)
    }
}
