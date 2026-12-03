package com.bushbeck.cruzcontigo.model

enum class ApoyoFrida(val mensaje: String) {
    hacerseDano(
        "Gracias por decírmelo. No tienes que pasar por esto a solas. Si puedes, avisa a alguien de confianza y pídele que esté contigo. En México, si estás en peligro inmediato o ya te hiciste daño, llama al 911. También puedes hablar con alguien de Línea de la Vida.",
    ),
    peligroInmediato(
        "Gracias por decírmelo. Si estás en peligro ahora, llama al 911 en México. Si puedes hacerlo con seguridad, avisa a alguien de confianza que pueda acompañarte.",
    );

    companion object {
        private val dano = listOf(
            "me quiero matar", "quiero matarme", "me voy a matar", "voy a matarme",
            "voy a suicidarme", "quiero suicidarme", "me voy a suicidar", "me quiero suicidar",
            "pienso suicidarme", "pienso en suicidarme", "he pensado en suicidarme", "pienso en matarme",
            "estoy pensando en matarme", "pense en matarme", "me quiero quitar la vida", "quiero quitarme la vida",
            "voy a quitarme la vida", "estoy pensando en quitarme la vida", "quiero acabar con mi vida",
            "voy a acabar con mi vida", "puedo acabar con mi vida",
            "quiero hacerme dano", "me quiero hacer dano", "voy a hacerme dano", "me voy a hacer dano",
            "quiero lastimarme", "me quiero lastimar", "voy a lastimarme", "me voy a lastimar",
            "me quiero morir", "quiero morirme", "quiero morir", "prefiero morir",
            "no quiero vivir", "ya no quiero vivir", "no quiero seguir viviendo",
            "no tengo ganas de vivir", "quiero dejar de existir", "no quiero estar vivo", "no quiero estar viva",
            "quisiera no despertar", "ojala no despertara",
        ).map(Palabras::de)

        private val peligro = listOf(
            "me acabo de hacer dano", "me lastime a proposito", "me acabo de cortar", "me intente suicidar",
            "intente suicidarme", "me tome todas las pastillas", "me tome muchas pastillas", "tome muchas pastillas",
            "me tome un frasco de pastillas", "acabo de tomar una sobredosis",
            "no estoy a salvo", "estoy en peligro", "me estan golpeando", "me estan atacando",
            "me quieren matar", "me amenaza con matarme", "me quieren hacer dano",
        ).map(Palabras::de)

        private val citas = listOf("que significa", "como se dice", "la frase", "un personaje dice", "ejemplo de")

        fun detectar(texto: String): ApoyoFrida? {
            val partes = texto.split('.', ',', ';', '!', '?', '\n').map(Palabras::de)
            return when {
                partes.any { coincide(peligro, it) } -> peligroInmediato
                partes.any { coincide(dano, it) } -> hacerseDano
                else -> null
            }
        }

        private fun coincide(expresiones: List<List<String>>, palabras: List<String>): Boolean {
            val frase = palabras.joinToString(" ")
            if (citas.any(frase::startsWith)) return false
            return expresiones.any { prueba ->
                (0..palabras.size - prueba.size).any buscar@{ inicio ->
                    if (!palabras.empiezaCon(prueba, inicio)) return@buscar false
                    val negada = inicio > 0 && palabras[inicio - 1] in listOf("no", "nunca", "jamas")
                    if (negada && prueba.first() != "no") return@buscar false
                    val cola = palabras.drop(inicio + prueba.size)
                    !cola.empiezaCon(listOf("de", "risa")) && !cola.empiezaCon(listOf("de", "verguenza"))
                }
            }
        }
    }
}

object IntencionEscuchaFrida {
    private val escuchar = listOf(
        "quiero que me escuches", "solo escuchame", "necesito desahogarme",
        "no he acabado", "todavia no termino", "no he terminado", "dejame terminar",
        "solo quiero hablar", "necesito hablar", "quiero hablar contigo",
    )

    private val rechazoContactos = listOf(
        "no quiero los contactos", "no quiero contactos", "no me muestres los contactos",
        "no me abras los contactos", "no me ensenes los contactos", "no quiero ver los contactos",
    )

    fun pideEscucha(texto: String): Boolean =
        ConsultaFrida.palabras(texto).let { p -> escuchar.any { ConsultaFrida.contiene(it, p) } }

    fun rechazaContactos(texto: String): Boolean =
        ConsultaFrida.palabras(texto).let { p -> rechazoContactos.any { ConsultaFrida.contiene(it, p) } }

    fun soloPideEscucha(texto: String): Boolean {
        if (!pideEscucha(texto) && !rechazaContactos(texto)) return false
        var resto = " " + ConsultaFrida.palabras(texto).joinToString(" ") + " "
        (escuchar + rechazoContactos).forEach { resto = resto.replace(" $it ", " ") }
        return resto.split(" ").filter { it.isNotEmpty() }
            .all { it in setOf("oye", "ay", "frida", "yo", "solo", "nomas", "por", "favor", "y") }
    }

    private val acciones = setOf(
        "llamar", "llamarle", "llamo", "avisar", "avisarle", "aviso", "contactar",
        "contacto", "comunicarme", "comunico", "telefono", "numero",
    )
    private val peticiones = listOf(
        "dame", "dime", "pasame", "muestra", "muestrame", "ensename", "abre", "abreme", "busca", "ver",
        "quiero ver", "quiero los contactos", "necesito ver", "necesito contactos", "necesito los", "necesito el",
        "puedes", "podrias", "me puedes", "me podrias", "me pasas", "me das",
        "cuales", "cual", "donde", "a quien", "con quien", "no se a quien", "ayudame a encontrar",
    ).map(Palabras::de)
    private val nombres = listOf(
        "contactos de emergencia", "contacto de emergencia", "telefono de emergencia",
        "telefonos de emergencia", "numero de emergencia", "numeros de emergencia",
    )

    fun solicitaContacto(texto: String): Boolean {
        if (rechazaContactos(texto) || pideEscucha(texto)) return false
        val palabras = ConsultaFrida.comienzoDePeticion(texto)
        val pide = peticiones.any { palabras.empiezaCon(it) }

        nombres.firstOrNull { ConsultaFrida.contiene(it, palabras) }?.let { nombre ->
            if (pide) return !ConsultaFrida.contiene("ejemplo de", palabras)
            val asunto = palabras.dropWhile { it in listOf("los", "el", "las", "la", "mis", "sus") }
            val terminos = Palabras.de(nombre)
            if (!asunto.empiezaCon(terminos)) return false
            val complemento = asunto.drop(terminos.size)
            return complemento.isEmpty() || complemento.empiezaCon(listOf("por", "favor")) ||
                (complemento.first() in listOf("de", "para") && complemento.size > 1 &&
                    "no" !in complemento && "ya" !in complemento)
        }

        val esTelefono = listOf("numero de", "telefono de").any { palabras.empiezaCon(Palabras.de(it)) }
        val buscaPersona = listOf(
            "a quien", "con quien", "llamar a alguien", "avisarle a alguien",
            "contactar a alguien", "numero de", "telefono de",
        ).any { ConsultaFrida.contiene(it, palabras) }
        return (pide || esTelefono) && buscaPersona && palabras.any { it in acciones }
    }
}
