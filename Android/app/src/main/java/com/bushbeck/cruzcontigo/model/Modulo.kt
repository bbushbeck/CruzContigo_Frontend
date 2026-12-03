package com.bushbeck.cruzcontigo.model

import com.bushbeck.cruzcontigo.ui.componentes.Iconos
import androidx.compose.ui.graphics.vector.ImageVector

enum class Modulo(
    val titulo: String,
    val subtitulo: String,
    val sprint: Int,
) {
    fichaMedica("Información médica", "Alergias, padecimientos y tipo de sangre", 2),
    medicamentos("Medicamentos", "Tratamientos y registro de tomas", 2),
    recordatorios("Recordatorios", "Avisos de tomas y pendientes", 2),
    citas("Citas médicas", "Agenda y notas de cada consulta", 2),
    diario("Diario de cuidado", "Comida, sueño, ánimo e incidencias", 3),
    emergencia("Ficha de emergencia", "Resumen disponible sin conexión", 3),
    redCuidado("Red de cuidado", "Invita a otras personas a cuidar contigo", 1),
    comunidad("Avisos de Cruz Roja", "Campañas, cursos y comunicados", 3),
    bienestar("Tu bienestar", "Cuida también de ti", 3),
    ayuda("Directorio y donaciones", "Sedes, servicios y enlace oficial de donación", 3),
    accesibilidad("Accesibilidad", "Letra para dislexia, modo oscuro, tamaño y más", 1);

    val icono: ImageVector
        get() = when (this) {
            fichaMedica -> Iconos.FichaMedica
            medicamentos -> Iconos.Pastillas
            recordatorios -> Iconos.Campana
            citas -> Iconos.Calendario
            diario -> Iconos.Libro
            emergencia -> Iconos.EstrellaDeVida
            redCuidado -> Iconos.Grupo
            comunidad -> Iconos.Megafono
            bienestar -> Iconos.CorazonCirculo
            ayuda -> Iconos.Mapa
            accesibilidad -> Iconos.Accesibilidad
        }

    val disponible: Boolean get() = this !in setOf(comunidad, bienestar, ayuda)

    companion object {
        val accesosRapidos = listOf(fichaMedica, medicamentos, recordatorios)
        val delPerfil = listOf(fichaMedica, medicamentos, recordatorios, citas, diario, emergencia, redCuidado)
        val generales = listOf(accesibilidad, redCuidado, comunidad, bienestar, ayuda)
    }
}

enum class RolUsuario(val valorAPI: String, val titulo: String) {
    cuidador("cuidador", "Soy cuidador"),
    recibeCuidados("recibe_cuidados", "Recibo cuidados"),
}
