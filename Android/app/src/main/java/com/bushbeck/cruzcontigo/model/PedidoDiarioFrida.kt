package com.bushbeck.cruzcontigo.model

class PedidoDiarioFrida private constructor(
    val accion: Accion,
    val contenido: String?,
    val referencia: String,
) {
    enum class Accion { guardar, revisar }

    fun destinoUnico(
        relato: String, personas: List<Familiar>, diariosDisponibles: List<Familiar>, recibeCuidados: Boolean,
    ): Familiar? {
        val palabras = ConsultaFrida.palabras(referencia)
        val diarioPropio = if (recibeCuidados) diariosDisponibles.filter { it.esTitular }.singleOrNull() else null
        if (ConsultaFrida.contiene("mi diario", palabras)) return diarioPropio

        val explicito = (0 until palabras.size - 1).firstOrNull {
            palabras[it] in destinos && palabras[it + 1] == "de"
        }
        val texto = explicito?.let { palabras.drop(it + 2).joinToString(" ") } ?: "$referencia\n$relato"
        val mencionadas = personas.filter { ConsultaFrida.coincidencias(texto, listOf(it)).isNotEmpty() }
        if (mencionadas.isEmpty() && explicito == null) return diarioPropio
        val persona = mencionadas.singleOrNull() ?: return null
        return diariosDisponibles.firstOrNull { it.id == persona.id }
    }

    companion object {
        private val formas: List<Pair<List<String>, Accion>> = listOf(
            "puedes guardarlo", "puedes guardar", "puedes anotarlo", "puedes anotar", "puedes apuntar",
            "podrias guardarlo", "podrias guardar", "podrias anotarlo", "podrias anotar", "podrias apuntar",
            "me lo puedes guardar", "me lo podrias guardar", "me lo guardas",
            "me puedes guardar", "me podrias guardar", "me puedes anotar",
            "que lo guardes", "que lo anotes", "quiero que lo guardes", "quiero que lo anotes",
            "quiero guardar", "quiero anotarlo", "quiero anotar",
            "guarda", "guardar", "guardalo", "guardarlo", "guardame", "guardemos",
            "anota", "anotalo", "anotame", "apunta", "apuntalo", "registra", "registralo",
            "archiva", "archivalo", "pasalo", "dejalo por escrito", "dejalo",
        ).map { Palabras.de(it) to Accion.guardar } + listOf(
            "revisa", "revisar", "quiero revisar", "resume", "resumelo", "resumir", "hazme un resumen",
            "haz un resumen", "prepara un resumen", "puedes resumir", "puedes hacer un resumen",
        ).map { Palabras.de(it) to Accion.revisar }

        private val destinos = setOf("nota", "notas", "diario")
        private val introductores = setOf("frida", "oye", "ay", "si", "bueno", "ok", "por", "favor")
        private val referencias = setOf("esto", "eso", "relato", "resumen")

        private val negaciones = listOf(
            "no", "no quiero", "no lo", "no me", "no puedes", "no podrias",
            "sin", "no se si", "no se si quiero",
        ).map(Palabras::de)
        private val citasAOtraPersona =
            listOf("me dijo", "me pregunto", "me pidio", "me dijeron", "dijo que", "dile que")
        private val negacionesSobreGuardar = listOf(
            "no quiero", "no necesito", "no te pido", "no te estoy pidiendo",
            "no se como", "como puedo", "como se", "me ensenas a", "me explicas como",
        )
        private val formasBreves = setOf(
            "guardalo", "guardarlo", "anotalo", "apuntalo", "registralo", "dejalo por escrito", "puedes guardarlo",
            "puedes anotarlo", "que lo guardes", "que lo anotes", "quiero que lo guardes",
            "quiero que lo anotes", "resumelo", "hazme un resumen", "haz un resumen",
        )
        private val formasDirectas =
            setOf("guardalo", "anotalo", "apuntalo", "registralo", "archivalo", "pasalo", "dejalo")
        private val muletilla = Regex(
            "^(?:y\\s+)?creo que deber[ií]a(?:\\s+de)?\\s+(?:anotarlo|guardarlo)\\s+que\\s+",
            RegexOption.IGNORE_CASE,
        )
        private val bordes = Regex("^[\\s\\p{P}]+|[\\s\\p{P}]+$")
        private val puntuacion = Regex("\\p{P}")

        fun interpretar(texto: String): PedidoDiarioFrida? {
            val partes = Palabras.separar(texto)
            val palabras = ConsultaFrida.palabras(texto)
            if (partes.size != palabras.size) return null
            val inicio = palabras.indexOfFirst { it !in introductores }
            if (inicio < 0) return null

            for (indice in inicio until palabras.size) {
                val coincidencias = formas.filter { palabras.empiezaCon(it.first, indice) }
                if (coincidencias.isEmpty()) continue
                val previo = texto.substring(0, partes[indice].range.first)
                val ultimoPrevio = previo.trim().lastOrNull()
                if (indice > inicio && !admitePedidoTras(palabras.take(indice), ultimoPrevio)) continue

                for ((comando, accion) in coincidencias) {
                    val forma = comando.joinToString(" ")
                    val inicioResto = indice + comando.size
                    val resto = palabras.drop(inicioResto)
                    val destino = resto.indexOfFirst { it in destinos }.takeIf { it >= 0 }?.plus(inicioResto)
                    val pideRelato = resto.any { it in referencias } ||
                        listOf("lo que te", "lo de hoy").any { ConsultaFrida.contiene(it, resto) }
                    val breve = resto.all { it in introductores } && forma in formasBreves
                    val introduceDictado = forma in setOf("anota", "anotame", "apunta", "registra") &&
                        resto.firstOrNull() == "que"
                    val formaDirecta = comando.size > 1 || forma in formasDirectas

                    val finPedido = if (introduceDictado) inicioResto else destino?.plus(1)
                    val dictado = finPedido?.let { dictado(it, texto, partes, palabras, accion) }

                    if (indice == inicio) {
                        if (destino == null && !pideRelato && !breve && !introduceDictado) continue
                        if (dictado != null) {
                            return PedidoDiarioFrida(
                                accion = accion,
                                contenido = texto.substring(partes[dictado.inicio].range.first),
                                referencia = texto.substring(0, partes[dictado.separador].range.first),
                            )
                        }
                        return PedidoDiarioFrida(accion, null, texto)
                    }

                    val trasPuntuacion = ultimoPrevio != null && puntuacion.matches(ultimoPrevio.toString())
                    if (destino == null || !(formaDirecta || pideRelato || trasPuntuacion)) continue
                    // En «guárdalo en la nota que hicimos», «lo» ya es el dato y lo que sigue no es nuevo.
                    val yaTieneDato = comando.any { it.endsWith("lo") }
                    val nuevo = dictado?.takeIf { accion == Accion.guardar && !yaTieneDato }
                    val datos = listOf(
                        bordes.replace(muletilla.replace(previo, ""), ""),
                        nuevo?.let { texto.substring(partes[it.inicio].range.first) }.orEmpty(),
                    ).filter { it.isNotEmpty() }
                    val finReferencia = nuevo?.let { partes[it.separador].range.first } ?: texto.length
                    return PedidoDiarioFrida(
                        accion = accion,
                        contenido = datos.joinToString("\n").ifEmpty { null },
                        referencia = texto.substring(partes[indice].range.first, finReferencia),
                    )
                }
            }
            return null
        }

        /** Palabras que indican una referencia al relato («lo que te conté»), no el nombre de una persona. */
        private val noSonNombre =
            setOf("lo", "todo", "esto", "eso", "relato", "resumen", "nota", "notas", "porque", "creo")

        private class Dictado(val separador: Int, val inicio: Int)

        /**
         * Busca dónde empieza el dato nuevo después del destino: tras «que» o dos puntos.
         * Entre el destino y el dato puede ir de quién es el diario («de mi mamá»).
         */
        private fun dictado(
            fin: Int, texto: String, partes: List<MatchResult>, palabras: List<String>, accion: Accion,
        ): Dictado? {
            if (fin >= partes.size) return null
            if (palabras[fin] == "que") return Dictado(fin, fin + 1).takeIf { fin + 1 < partes.size }
            if (accion != Accion.guardar) return null

            // «de» y hasta cinco palabras del nombre.
            for (indice in fin..minOf(fin + 6, partes.lastIndex)) {
                if (indice > 0) {
                    // El espacio distingue «de Rosa: comió» de una hora como «8:00».
                    val separacion = texto.substring(partes[indice - 1].range.last + 1, partes[indice].range.first)
                    if (':' in separacion && separacion.any { it.isWhitespace() }) return Dictado(indice, indice)
                }
                val palabra = palabras[indice]
                if (palabra == "que") return Dictado(indice, indice + 1).takeIf { indice + 1 < partes.size }
                if (if (indice == fin) palabra != "de" else palabra in noSonNombre) return null
            }
            return null
        }

        /** Un pedido a media frase no cuenta si se niega, se cita o se pregunta cómo hacerlo. */
        private fun admitePedidoTras(antes: List<String>, ultimoPrevio: Char?): Boolean =
            negaciones.none { antes.terminaCon(it) } &&
                antes.last() != "puedo" &&
                negacionesSobreGuardar.none { ConsultaFrida.contiene(it, antes) } &&
                citasAOtraPersona.none { ConsultaFrida.contiene(it, antes) } &&
                ultimoPrevio?.let { it !in "«“\"" } != false
    }
}
