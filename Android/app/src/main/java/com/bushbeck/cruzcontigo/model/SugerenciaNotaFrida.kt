package com.bushbeck.cruzcontigo.model

import java.time.Instant

class SugerenciaNotaFrida(
    categoria: String,
    detalle: String,
    tono: String,
    yaPreguntados: Set<Detalle>,
    val esRelato: Boolean = true,
    temaEscucha: String = "",
    enfoque: String = "",
) {
    enum class Detalle(val pregunta: String) {
        hora("¿A qué hora pasó?"),
        duracion("¿Cuánto duró?"),
        lugar("¿Dónde fue?"),
        quePaso("¿Qué pasó?"),
        comoSeSintio("¿Cómo te sentiste en ese momento?"),
        queAyudo("¿Hubo algo que te ayudó ese día?"),
        quePesa("¿Qué es lo que más te preocupa ahora?"),
        desdeCuando("¿Desde cuándo lo has notado?"),
    }

    enum class Tono(val respuesta: String) {
        dificil("Suena a que fue un día pesado."),
        alegre("Qué gusto que hayas tenido ese momento."),
        neutral("Te leo."),
    }

    enum class TemaEscucha(val respuesta: String?) {
        dinero("Lamento que te estés sintiendo así."),
        alimentacion("Entiendo que te preocupe cómo ha estado comiendo."),
        familia("Te leo. Esto que cuentas sobre tu familia importa."),
        responsabilidades("Suena a que traes varias cosas encima."),
        soledad("Gracias por contarme cómo te has sentido."),
        ninguno(null);

        companion object {
            fun reconocer(texto: String): TemaEscucha {
                val palabras = ConsultaFrida.palabras(texto)
                fun alguna(vararg opciones: String) = palabras.any { it in opciones }
                return when {
                    alguna("dinero", "deuda", "deudas", "deaudas", "pagar", "renta", "gastarlo", "gastamos") -> dinero
                    faltaApetito(palabras) -> alimentacion
                    alguna("soledad", "acompanado", "acompanada") ||
                        ConsultaFrida.contiene("me siento sola", palabras) ||
                        ConsultaFrida.contiene("me siento solo", palabras) -> soledad
                    alguna("familia", "hijos", "hijas", "hijo", "hija") -> familia
                    alguna("pendientes", "responsabilidades", "trabajo", "tareas") -> responsabilidades
                    else -> ninguno
                }
            }

            fun faltaApetito(palabras: List<String>): Boolean = listOf(
                "no se le antoja", "no le da hambre", "no tiene apetito", "no tiene antojo",
                "no ha comido bien", "no ha estado comiendo bien", "no esta comiendo bien",
                "no come bien", "ha comido poco", "esta comiendo poco", "perdio el apetito",
            ).any { ConsultaFrida.contiene(it, palabras) }
        }
    }

    enum class Enfoque { normal, reconocerDetalle, reconocerPreocupacion, darEspacio }

    // Solo se aceptan los códigos conocidos; lo demás se descarta.
    val categoria: CategoriaNota? = CategoriaNota.entries.find { it.name == categoria }
    val detalle: Detalle? = Detalle.entries.find { it.name == detalle && it !in yaPreguntados }
    val tono: Tono = Tono.entries.find { it.name == tono } ?: Tono.neutral
    val temaEscucha: TemaEscucha = TemaEscucha.entries.find { it.name == temaEscucha } ?: TemaEscucha.ninguno
    val enfoque: Enfoque = Enfoque.entries.find { it.name == enfoque } ?: Enfoque.normal

    fun convieneSeguirEscuchando(ultimoMensaje: String): Boolean =
        tono == Tono.dificil || enfoque != Enfoque.normal ||
            TemaEscucha.reconocer(ultimoMensaje) in
            listOf(TemaEscucha.dinero, TemaEscucha.soledad, TemaEscucha.alimentacion)

    fun respuesta(ultimoMensaje: String): String {
        val temaLocal = TemaEscucha.reconocer(ultimoMensaje)
        val palabras = ConsultaFrida.palabras(ultimoMensaje)
        val deudasPropias = listOf("tengo deudas", "tengo muchas deudas", "tenia muchas deudas", "me endeude")
            .any { ConsultaFrida.contiene(it, palabras) }
        if (temaLocal == TemaEscucha.dinero && deudasPropias &&
            ConsultaFrida.contiene("por los medicamentos de mi mama", palabras)
        ) {
            return "Lidiar con las deudas por los medicamentos de tu mamá suena pesado."
        }
        return temaLocal.respuesta ?: temaEscucha.respuesta ?: tono.respuesta
    }

    fun respuestas(texto: String, categoria: CategoriaNota): List<String> = buildList {
        val palabras = ConsultaFrida.palabras(texto)
        if (categoria == CategoriaNota.alimentacion && ConsultaFrida.contiene("ultima semana", palabras) &&
            enfoque != Enfoque.darEspacio && enfoque != Enfoque.reconocerPreocupacion
        ) {
            add("Por lo que cuentas, lo has notado durante la última semana.")
        }
        if (TemaEscucha.faltaApetito(palabras) && ConsultaFrida.contiene("me preocupa", palabras) &&
            enfoque != Enfoque.darEspacio
        ) {
            add("Entiendo que te inquiete que no se le antoje comer.")
        }
        when (enfoque) {
            Enfoque.reconocerDetalle -> add("Gracias por aclararme ese detalle.")
            Enfoque.reconocerPreocupacion -> add(respuesta(texto))
            Enfoque.darEspacio -> add("Tómate tu tiempo. Te sigo leyendo.")
            Enfoque.normal -> Unit
        }
        add(respuesta(texto))
        add("Te sigo leyendo.")
        add("Gracias por contarme esa parte.")
        add("Puedes contarme más, a tu ritmo.")
    }
}

/** Relato en curso. Es inmutable: cada paso devuelve una copia para que Compose note el cambio. */
data class BorradorDiarioFrida(
    val nota: SolicitudNota,
    val intervenciones: Int = 1,
    val detallesPreguntados: Set<SugerenciaNotaFrida.Detalle> = emptySet(),
    val respuestasDadas: List<String> = emptyList(),
    val muestraOferta: Boolean = false,
    private val ofrecioResumen: Boolean = false,
) {
    constructor(texto: String, fecha: Instant = Instant.now()) :
        this(SolicitudNota(CategoriaNota.otro, texto, fecha))

    /** `null` si el texto está vacío o rebasa el límite de la nota. */
    fun agregar(texto: String): BorradorDiarioFrida? {
        val limpio = texto.trim()
        val actualizado = nota.texto + "\n" + limpio
        if (limpio.isEmpty() || actualizado.length > SolicitudNota.largoMaximo) return null
        return copy(nota = nota.copy(texto = actualizado), intervenciones = intervenciones + 1)
    }

    fun actualizarCategoria(sugerencia: SugerenciaNotaFrida, ultimoMensaje: String): BorradorDiarioFrida {
        val propuesta = sugerencia.categoria
        val categoria = when {
            SugerenciaNotaFrida.TemaEscucha.reconocer(ultimoMensaje) ==
                SugerenciaNotaFrida.TemaEscucha.alimentacion -> CategoriaNota.alimentacion
            propuesta != null && (propuesta != CategoriaNota.otro || nota.categoria == CategoriaNota.otro) -> propuesta
            else -> nota.categoria
        }
        return copy(nota = nota.copy(categoria = categoria))
    }

    val detallesCubiertos: Set<SugerenciaNotaFrida.Detalle>
        get() = buildSet {
            addAll(detallesPreguntados)
            val palabras = ConsultaFrida.palabras(nota.texto)
            if (tiempos.any { ConsultaFrida.contiene(it, palabras) }) add(SugerenciaNotaFrida.Detalle.desdeCuando)
            if (duraciones.any { ConsultaFrida.contiene(it, palabras) }) add(SugerenciaNotaFrida.Detalle.duracion)
            if (ConsultaFrida.contiene("me preocupa que", palabras) ||
                (nota.categoria == CategoriaNota.alimentacion && ConsultaFrida.contiene("me preocupa", palabras))
            ) {
                add(SugerenciaNotaFrida.Detalle.quePesa)
            }
        }

    /** Devuelve el borrador actualizado y la pregunta elegida, si conviene hacer una. */
    fun elegirPregunta(
        sugerencia: SugerenciaNotaFrida, ultimoMensaje: String = "", sugeridaPorModelo: Boolean = false,
    ): Pair<BorradorDiarioFrida, SugerenciaNotaFrida.Detalle?> {
        val actual = actualizarCategoria(sugerencia, ultimoMensaje)
        if (sugerencia.enfoque == SugerenciaNotaFrida.Enfoque.darEspacio) return actual to null

        val pertinentes = listOf(SugerenciaNotaFrida.Detalle.desdeCuando, SugerenciaNotaFrida.Detalle.quePesa)
        val delModelo = listOfNotNull(sugerencia.detalle)
        val hablaDeComida = SugerenciaNotaFrida.TemaEscucha.reconocer(ultimoMensaje) ==
            SugerenciaNotaFrida.TemaEscucha.alimentacion
        val candidatos = when {
            actual.nota.categoria != CategoriaNota.alimentacion -> delModelo
            sugeridaPorModelo || !hablaDeComida -> delModelo.filter { it in pertinentes }
            else -> pertinentes
        }
        val cubiertos = actual.detallesCubiertos
        val detalle = candidatos.firstOrNull { it !in cubiertos } ?: return actual to null
        return actual.copy(detallesPreguntados = actual.detallesPreguntados + detalle) to detalle
    }

    fun responder(
        sugerencia: SugerenciaNotaFrida, texto: String, pregunta: SugerenciaNotaFrida.Detalle?,
    ): Pair<BorradorDiarioFrida, String> {
        val opciones = sugerencia.respuestas(texto, nota.categoria)
        val reflexion = opciones.firstOrNull { it !in respuestasDadas }
            ?: if (pregunta == null) opciones.firstOrNull { it !in respuestasDadas.takeLast(3) } else null
        val siguiente = if (reflexion == null) this else copy(respuestasDadas = respuestasDadas + reflexion)
        return siguiente to listOfNotNull(reflexion, pregunta?.pregunta).joinToString(" ")
    }

    /** `null` si todavía no toca ofrecer el resumen o ya se ofreció antes. */
    fun ofrecerResumen(alCerrar: Boolean = false): BorradorDiarioFrida? =
        if (ofrecioResumen || !(alCerrar || intervenciones >= 3)) null
        else copy(ofrecioResumen = true, muestraOferta = true)

    fun descartarOferta(): BorradorDiarioFrida = copy(muestraOferta = false)

    val fragmentos: FragmentosRelatoFrida get() = FragmentosRelatoFrida(nota.texto)

    fun notaParaRevision(seleccion: List<Int>?): SolicitudNota {
        val resumen = fragmentos.resumen(seleccion)
        return if (resumen.isEmpty() || resumen.length > SolicitudNota.largoMaximo) nota else nota.copy(texto = resumen)
    }

    fun sugerenciaLocal(ultimoMensaje: String): SugerenciaNotaFrida {
        val palabras = ConsultaFrida.palabras(nota.texto)
        val ultimas = ConsultaFrida.palabras(ultimoMensaje)
        val paseo = palabras.any {
            it in setOf("caminar", "camine", "camino", "caminamos", "paseo", "pasear", "paseamos")
        }
        val dificil = ultimas.any {
            it in setOf("dificil", "pesado", "complicado", "triste", "sola", "solo", "dificiles")
        }
        val tema = SugerenciaNotaFrida.TemaEscucha.reconocer(ultimoMensaje)
        val temas = with(SugerenciaNotaFrida.Detalle.entries.associateBy { it.name }) {
            when {
                paseo -> listOf("duracion", "lugar", "comoSeSintio")
                tema == SugerenciaNotaFrida.TemaEscucha.dinero ||
                    tema == SugerenciaNotaFrida.TemaEscucha.responsabilidades ->
                    listOf("quePesa", "queAyudo", "comoSeSintio")
                dificil -> listOf("quePaso", "queAyudo", "comoSeSintio")
                else -> listOf("quePaso", "comoSeSintio", "queAyudo")
            }.map(::getValue)
        }
        val cubiertos = detallesCubiertos
        return SugerenciaNotaFrida(
            categoria = "",
            detalle = temas.firstOrNull { it !in cubiertos }?.name.orEmpty(),
            tono = if (dificil) "dificil" else "neutral",
            yaPreguntados = detallesPreguntados,
            temaEscucha = tema.name,
        )
    }

    companion object {
        private val tiempos = listOf(
            "esta semana", "ultima semana", "semana pasada", "desde ayer", "desde hoy",
            "desde el", "desde la", "desde hace", "lleva una", "lleva un", "hace dias",
            "hace semanas", "hace una semana", "hace unos dias", "desde anoche",
        )
        private val duraciones = listOf("minuto", "minutos", "media hora", "una hora", "dos horas")
        private val verbosDeRelato = setOf(
            "tuve", "tuvimos", "tuvo", "sali", "salimos", "salio", "camine", "caminamos", "camino",
            "fui", "fuimos", "fue", "dormi", "durmio", "comi", "comio",
            "desayune", "desayuno", "visite", "platique", "descanse", "descanso",
            "estuve", "estaba", "estuvo", "jugue", "jugamos", "tome", "pasamos",
        )

        fun esRelatoCotidiano(texto: String): Boolean {
            if ('?' in texto || '¿' in texto) return false
            var comienzo = ConsultaFrida.palabras(FragmentosRelatoFrida.sinVocativo(texto))
            if (comienzo.firstOrNull() == "hoy" || comienzo.firstOrNull() == "ayer") comienzo = comienzo.drop(1)
            if (comienzo.firstOrNull() == "mi" && comienzo.size > 2) comienzo = comienzo.drop(2)
            if (comienzo.empiezaCon(listOf("me", "senti")) || comienzo.empiezaCon(listOf("me", "siento"))) {
                return comienzo.size > 2
            }
            if (comienzo.firstOrNull() == "tengo" &&
                SugerenciaNotaFrida.TemaEscucha.reconocer(texto) == SugerenciaNotaFrida.TemaEscucha.dinero
            ) {
                return true
            }
            if (SugerenciaNotaFrida.TemaEscucha.faltaApetito(comienzo)) return true
            return comienzo.size > 1 && comienzo.first() in verbosDeRelato
        }

        fun esConsultaExplicita(texto: String): Boolean {
            if ('?' in texto || '¿' in texto || ConsultaFrida.autorizaContactos(texto) ||
                ConsultaFrida.pideOrientacionDeCuidado(texto)
            ) {
                return true
            }
            val palabras = ConsultaFrida.comienzoDePeticion(texto)
            val primera = palabras.firstOrNull() ?: return false
            return primera in setOf(
                "abre", "abreme", "muestrame", "dime", "llevame", "ver", "consulta", "consultar",
                "puedes", "podrias", "que", "cuando", "cual", "cuales", "donde", "quien",
            ) || palabras.empiezaCon(listOf("quiero", "ver")) || palabras.empiezaCon(listOf("a", "quien"))
        }

        fun quiereCerrar(texto: String): Boolean = ConsultaFrida.palabras(texto).joinToString(" ") in setOf(
            "eso es todo", "eso fue todo", "solo queria contarte", "gracias por escuchar",
            "eso era lo que queria contar", "ya te conte todo",
        )

        fun quiereOmitir(texto: String): Boolean = ConsultaFrida.palabras(texto).joinToString(" ") in setOf(
            "no", "no gracias", "gracias", "prefiero no decirlo", "no quiero decirlo",
            "no quiero guardarlo", "no lo guardes", "no se", "no recuerdo", "no me acuerdo",
        )
    }
}
