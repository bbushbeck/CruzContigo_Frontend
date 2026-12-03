package com.bushbeck.cruzcontigo.model

class FragmentosRelatoFrida(relato: String) {
    val turnos: List<String> = relato.lines().map(::sinVocativo).filter { it.isNotEmpty() }

    fun resumen(seleccion: List<Int>?): String {
        val completo = turnos.joinToString("\n")
        if (turnos.isEmpty() || seleccion.isNullOrEmpty() || !seleccion.all { it in 1..turnos.size }) return completo

        val incluidos = seleccion.toSet()
        val omitidos = turnos.filterIndexed { i, _ -> i + 1 !in incluidos }

        // Una negación, una corrección o un dato que completa otro turno puede
        // cambiar el sentido del resumen si se omite.
        val omitioContexto = omitidos.any { t -> ConsultaFrida.palabras(t).any { it in palabrasDeContexto } }
        val dependeDeOtroTurno = turnos.any { ConsultaFrida.palabras(it).firstOrNull() in iniciosDependientes }
        if (omitioContexto || (omitidos.isNotEmpty() && dependeDeOtroTurno)) return completo

        return turnos.filterIndexed { i, _ -> i + 1 in incluidos }.joinToString("\n")
    }

    companion object {
        private val palabrasDeContexto = setOf(
            "no", "nunca", "tampoco", "pero", "sino", "desde", "hace", "porque", "aunque",
            "medicamento", "medicamentos", "deuda", "deudas", "deaudas", "triste", "dificil", "preocupa",
            "apetito", "antojo",
        )
        private val iniciosDependientes =
            setOf("ella", "el", "ellos", "ellas", "le", "eso", "esa", "ese", "tambien", "entonces")

        private val vocativo = Regex(
            "^[¡¿]?(?:(?:hola|ay|oye)\\s*,?\\s+)?frida(?:\\s*[,!:;]+\\s*|" +
                "\\s+(?=(?:(?:hoy|ayer)\\s+)?(?:yo|me|mi|tengo|tuve|estoy|sal[ií]|camin[eé]|fu[ií]|debo|te)" +
                "(?![\\p{L}\\p{N}_])))",
            RegexOption.IGNORE_CASE,
        )

        fun sinVocativo(texto: String): String {
            val original = texto.trim()
            val encontrado = vocativo.find(original) ?: return original
            val relato = original.substring(encontrado.range.last + 1).trim()
            val palabras = ConsultaFrida.palabras(relato)
            val presentaMascota = palabras.size >= 2 && palabras[0] in setOf("mi", "la", "el") &&
                palabras[1] in setOf("perrita", "perro", "perra", "mascota", "cachorra")
            if (relato.isEmpty() || presentaMascota) return original
            return relato.replaceFirstChar { it.uppercase(esMX) }
        }
    }
}
