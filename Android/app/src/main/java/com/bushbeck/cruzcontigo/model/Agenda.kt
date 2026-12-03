package com.bushbeck.cruzcontigo.model

import androidx.compose.ui.graphics.vector.ImageVector
import com.bushbeck.cruzcontigo.ui.componentes.Iconos
import java.time.Instant
import kotlinx.serialization.Serializable

@Serializable
data class Cita(
    val id: ID,
    val familiarID: ID,
    val especialista: String,
    val especialidad: String? = null,
    val lugar: String? = null,
    val fechaHora: Fecha,
    val notas: String? = null,
) {
    val yaPaso: Boolean get() = fechaHora < Instant.now()
}

@Serializable
data class DatosCita(
    val especialista: String,
    val especialidad: String? = null,
    val lugar: String? = null,
    val fechaHora: Fecha,
    val notas: String? = null,
)

@Serializable
data class Recordatorio(
    val id: ID,
    val titulo: String,
    val familiarID: ID,
    val fecha: Fecha,
    val completado: Boolean,
) {
    val datos: DatosRecordatorio get() = DatosRecordatorio(titulo, familiarID, fecha, completado)
}

@Serializable
data class DatosRecordatorio(
    val titulo: String,
    val familiarID: ID,
    val fecha: Fecha,
    val completado: Boolean = false,
)

@Serializable
enum class CategoriaNota(val titulo: String, val pregunta: String, val sugerencias: List<String>) {
    alimentacion(
        "Comida", "¿Qué y cuánto comió?",
        listOf("Comió todo", "Comió la mitad", "Casi no comió", "Tomó suficiente agua"),
    ),
    sueno(
        "Sueño", "¿Cómo durmió?",
        listOf("Durmió bien", "Despertó varias veces", "Durmió poco", "Tomó siesta"),
    ),
    animo(
        "Ánimo", "¿Cómo se sintió?",
        listOf("Contenta / contento", "Tranquila / tranquilo", "Triste", "Irritable", "Confundida / confundido"),
    ),
    incidencia(
        "Incidencia", "¿Qué pasó?",
        listOf("Tuvo una caída", "Tuvo mareo", "Tuvo dolor", "Rechazó su medicina"),
    ),
    otro("Otro", "¿Qué quiere anotar?", emptyList());

    val icono: ImageVector
        get() = when (this) {
            alimentacion -> Iconos.Cubiertos
            sueno -> Iconos.Cama
            animo -> Iconos.Cara
            incidencia -> Iconos.Alerta
            otro -> Iconos.Nota
        }
}

@Serializable
data class NotaDiario(
    val id: ID,
    val familiarID: ID,
    val categoria: CategoriaNota,
    val texto: String,
    val fecha: Fecha,
    val creadoEn: Fecha,
    val editadoEn: Fecha? = null,
    val autor: Autor,
) {
    @Serializable
    data class Autor(val nombre: String, val esTuyo: Boolean)
}

@Serializable
data class SolicitudNota(
    val categoria: CategoriaNota = CategoriaNota.alimentacion,
    val texto: String = "",
    val fecha: Fecha = Instant.now(),
) {
    val errores: List<String>
        get() = buildList {
            if (texto.isBlank()) add("Escribe la nota o toca una respuesta rápida.")
            if (texto.trim().length > largoMaximo) add("La nota puede tener hasta 2000 letras.")
            if (fecha > Instant.now().plusSeconds(300)) add("La fecha no puede ser futura.")
        }

    val esValida: Boolean get() = errores.isEmpty()

    companion object {
        const val largoMaximo = 2000
    }
}

@Serializable
enum class TipoDocumento(val titulo: String) { receta("Receta"), estudio("Estudio") }

@Serializable
data class DocumentoMedico(
    val id: ID,
    val familiarID: ID,
    val titulo: String,
    val archivo: String,
    val tipo: TipoDocumento,
    val fecha: Fecha = Instant.now(),
) {
    val esPDF: Boolean get() = archivo.endsWith(".pdf")
}
