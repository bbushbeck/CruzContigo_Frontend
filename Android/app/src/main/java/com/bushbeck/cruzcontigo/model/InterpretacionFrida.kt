package com.bushbeck.cruzcontigo.model

/** Respuesta de un modelo de lenguaje local, ya validada. */
class InterpretacionFrida private constructor(
    val intencion: Intencion,
    val periodo: ConsultaFrida.Periodo?,
    val pendientes: Boolean,
    val accion: Accion?,
    val familiar: String?,
    val orientacion: SugerenciaNotaFrida,
) {
    enum class Intencion {
        medicamentos, recordatorios, contactosEmergencia,
        relato, guardarDiario, prepararDiario, consejoMedico, orientacionCuidado, otro,
    }

    enum class Accion { consultar, abrir }

    fun consulta(texto: String, contandoRelato: Boolean): ConsultaFrida? {
        val tema = ConsultaFrida.Tema.entries.find { it.name == intencion.name } ?: return null
        val periodo = periodo ?: return null
        val accion = accion ?: return null
        val explicita = BorradorDiarioFrida.esConsultaExplicita(texto)
        if (BorradorDiarioFrida.esRelatoCotidiano(texto) || (contandoRelato && !explicita)) return null
        if (!explicita && ConsultaFrida.interpretar(texto)?.tema != tema) return null
        if (tema == ConsultaFrida.Tema.contactosEmergencia && !ConsultaFrida.autorizaContactos(texto)) return null

        // La referencia del modelo jamás elige un identificador. Si mencionó a alguien,
        // el chat busca coincidencias en el mensaje o pide elegir a la persona.
        return ConsultaFrida(
            tema = tema,
            periodo = periodo,
            pendientes = tema == ConsultaFrida.Tema.recordatorios && pendientes,
            abrirPantalla = accion == Accion.abrir,
            mencionaPersona = !familiar.isNullOrEmpty(),
        )
    }

    fun autorizaRevision(texto: String): Boolean {
        if (intencion != Intencion.prepararDiario && intencion != Intencion.guardarDiario) return false
        if (BorradorDiarioFrida.esRelatoCotidiano(texto)) return false
        val palabras = ConsultaFrida.palabras(texto)
        if ("no" in palabras) return false
        val pedidos = setOf(
            "resume", "resumir", "hazme", "prepara", "puedes", "podrias", "quiero", "apunta", "apuntalo", "deja",
        )
        val resumenes = setOf("resume", "resumir", "resumen", "nota", "notas", "diario")
        return palabras.any { it in pedidos } && palabras.any { it in resumenes }
    }

    companion object {
        fun crear(
            intencion: String, periodo: String, pendientes: Boolean, accion: String, familiar: String?,
            orientacion: SugerenciaNotaFrida,
        ): InterpretacionFrida? {
            val periodoLimpio = ConsultaFrida.palabras(periodo).joinToString(" ")
            return InterpretacionFrida(
                intencion = Intencion.entries.find { it.name == intencion } ?: return null,
                periodo = ConsultaFrida.Periodo.entries.find { it.name == periodoLimpio },
                pendientes = pendientes,
                accion = Accion.entries.find { it.name == accion },
                familiar = familiar?.trim(),
                orientacion = orientacion,
            )
        }

        fun resolverConsulta(
            modelo: InterpretacionFrida?, texto: String, contandoRelato: Boolean,
        ): ConsultaFrida? {
            ConsultaFrida.contactosSolicitados(texto)?.let { contactos ->
                val propuesta = modelo?.takeIf { it.intencion == Intencion.contactosEmergencia }
                    ?.consulta(texto, contandoRelato)
                return propuesta ?: contactos
            }
            if (BorradorDiarioFrida.esRelatoCotidiano(texto)) return null
            if (contandoRelato && !BorradorDiarioFrida.esConsultaExplicita(texto)) return null
            when (modelo?.intencion) {
                Intencion.consejoMedico, Intencion.prepararDiario, Intencion.guardarDiario -> return null
                else -> Unit
            }
            modelo?.consulta(texto, contandoRelato)?.let { return it }
            if (modelo?.intencion == Intencion.relato) return null
            return ConsultaFrida.interpretar(texto)
        }

        fun pideOrientacionDeCuidado(modelo: InterpretacionFrida?, texto: String): Boolean {
            if (ConsultaFrida.pideOrientacionDeCuidado(texto)) return true
            if (modelo?.intencion != Intencion.orientacionCuidado) return false
            if (!BorradorDiarioFrida.esConsultaExplicita(texto)) return false
            if (BorradorDiarioFrida.esRelatoCotidiano(texto)) return false
            val temas = setOf("ayuda", "ayudar", "ayudarle", "apoyo", "apoyar", "apoyarle", "cuidar", "cuidado")
            return ConsultaFrida.palabras(texto).any { it in temas }
        }
    }
}
