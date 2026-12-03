package com.bushbeck.cruzcontigo.model

import java.text.Normalizer

/** Compara frases por palabras completas, sin acentos ni mayúsculas. */
object Palabras {
    private val marcas = Regex("\\p{Mn}+")

    fun plegar(texto: String): String =
        marcas.replace(Normalizer.normalize(texto, Normalizer.Form.NFD), "").lowercase(esMX)

    fun de(texto: String): List<String> = separar(plegar(texto)).map { it.value }

    /** Palabras con su posición en el texto original. */
    fun separar(texto: String): List<MatchResult> = palabra.findAll(texto).toList()

    // Las marcas sueltas cuentan como letra: un dictado puede traer «é» como «e» + acento.
    private val palabra = Regex("[\\p{L}\\p{N}\\p{Mn}]+")
}

fun List<String>.empiezaCon(otra: List<String>, desde: Int = 0): Boolean =
    desde + otra.size <= size && otra.indices.all { this[desde + it] == otra[it] }

fun List<String>.terminaCon(otra: List<String>): Boolean =
    otra.size <= size && empiezaCon(otra, size - otra.size)

data class ConsultaFrida(
    val tema: Tema,
    val periodo: Periodo,
    val pendientes: Boolean,
    val abrirPantalla: Boolean,
    val mencionaPersona: Boolean,
) {
    enum class Tema { medicamentos, recordatorios, contactosEmergencia }
    enum class Periodo { todos, hoy, manana, proximos }

    val requiereFamiliar: Boolean get() = tema != Tema.recordatorios

    companion object {
        private val palabrasMedicamento = setOf(
            "medicamentos", "medicamento", "medicinas", "medicina",
            "tratamientos", "tratamiento", "pastillas", "pastilla",
        )
        private val palabrasRecordatorio = setOf(
            "recordatorios", "recordatorio", "avisos", "aviso", "alertas", "alerta", "citas", "cita",
        )

        fun interpretar(texto: String): ConsultaFrida? {
            val palabras = palabras(texto)
            val esContacto = autorizaContactos(texto)
            val med = palabras.indexOfFirst { it in palabrasMedicamento }
            val preguntaAQuien = contiene("a quien", palabras)
            val rec = palabras.indexOfFirst { it in palabrasRecordatorio && !(preguntaAQuien && it == "aviso") }

            val tema = when {
                contiene("contactos de emergencia", palabras) || contiene("contacto de emergencia", palabras) ->
                    if (esContacto && !rechazaContactos(palabras)) Tema.contactosEmergencia else return null
                med >= 0 && rec >= 0 ->
                    if (rec < med && palabras.subList(rec + 1, med).any { it == "de" || it == "para" }) {
                        Tema.recordatorios
                    } else {
                        return null
                    }
                rec >= 0 -> Tema.recordatorios
                med >= 0 -> Tema.medicamentos
                listOf("que toma", "que esta tomando").any { contiene(it, palabras) } -> Tema.medicamentos
                contiene("que tengo", palabras) && palabras.any { it == "hoy" || it == "manana" } -> Tema.recordatorios
                esContacto && !rechazaContactos(palabras) -> Tema.contactosEmergencia
                else -> return null
            }

            val proximos = setOf("proximo", "proxima", "proximos", "proximas", "siguiente", "siguientes")
            val periodo = when {
                "hoy" in palabras -> Periodo.hoy
                "manana" in palabras -> Periodo.manana
                palabras.any { it in proximos } -> Periodo.proximos
                else -> Periodo.todos
            }
            return ConsultaFrida(
                tema = tema,
                periodo = periodo,
                pendientes = palabras.any { it == "pendiente" || it == "pendientes" },
                abrirPantalla = palabras.any { it in setOf("abre", "abreme", "abrir", "llevame", "ir") },
                mencionaPersona = false,
            )
        }

        // El modelo propone una ruta. La app verifica que el mensaje realmente la solicite.
        fun autorizaContactos(texto: String): Boolean =
            IntencionEscuchaFrida.solicitaContacto(texto) && !rechazaContactos(palabras(texto)) && !pideCambios(texto)

        fun contactosSolicitados(texto: String): ConsultaFrida? {
            if (!autorizaContactos(texto)) return null
            return ConsultaFrida(Tema.contactosEmergencia, Periodo.todos, false, false, mencionaFamiliar(texto))
        }

        private fun rechazaContactos(palabras: List<String>) = listOf(
            "no muestres", "no me muestres", "no quiero ver", "no abras", "no me abras",
            "no quiero llamar", "no quiero avisar",
        ).any { contiene(it, palabras) }

        fun palabras(texto: String): List<String> = Palabras.de(texto)

        fun comienzoDePeticion(texto: String): List<String> = palabras(texto)
            .dropWhile { it in setOf("frida", "oye", "hola", "ay", "bueno", "ok", "por", "favor") }

        fun contiene(frase: String, palabras: List<String>): Boolean {
            val buscada = palabras(frase)
            if (buscada.isEmpty()) return false
            return (0..palabras.size - buscada.size).any { palabras.empiezaCon(buscada, it) }
        }

        fun coincidencias(texto: String, familiares: List<Familiar>): List<Familiar> {
            val palabras = palabras(texto)
            return familiares.filter { contiene(it.nombreCompleto, palabras) }.ifEmpty {
                familiares.filter { persona ->
                    contiene(persona.nombre, palabras) || alias(persona.parentesco).any { contiene(it, palabras) }
                }
            }
        }

        private val complementosGenerales = setOf(
            "hoy", "manana", "mis", "todos", "todas", "los", "las", "medicamentos",
            "medicamento", "medicina", "medicinas", "tratamiento", "pastillas",
            "pastilla", "esta", "este", "la", "el", "cuidado", "citas",
            "emergencia", "emergencias", "urgencia", "urgencias",
        )

        fun mencionaFamiliar(texto: String): Boolean {
            var palabras = palabras(texto)
            if (palabras.terminaCon(listOf("por", "favor"))) palabras = palabras.dropLast(2)
            if (Parentesco.entries.any { p -> alias(p).any { contiene(it, palabras) } }) return true
            val indice = palabras.indexOfLast { it == "de" || it == "para" }
            if (indice < 0) return false
            val complemento = palabras.drop(indice + 1)
            return complemento.isNotEmpty() && !complemento.all { it in complementosGenerales }
        }

        private val verbosDeCambio = setOf(
            "agrega", "agregar", "crea", "crear", "registra", "registrar",
            "borra", "borrar", "elimina", "eliminar", "edita", "editar",
            "cambia", "cambiar", "marca", "marcar", "programa", "programar",
        )

        fun pideCambios(texto: String): Boolean = palabras(texto).any { it in verbosDeCambio }

        fun pideConsejoMedico(texto: String): Boolean {
            val palabras = palabras(texto)
            return listOf(
                "le doy", "debo darle", "deberia tomar", "me recomiendas", "le puedo dar",
                "cuanta dosis", "que dosis debo", "puede tomar",
            ).any { contiene(it, palabras) }
        }

        private val preguntasDeCuidado = listOf(
            "como puedo ayudar", "como le puedo ayudar", "como puedo ayudarle", "como puedo apoyarla",
            "como puedo apoyarlo", "como puedo apoyar", "como le puedo apoyar", "como la puedo ayudar",
            "como lo puedo ayudar", "como ayudo", "como le ayudo", "como la ayudo", "como lo ayudo",
            "que puedo hacer para ayudar", "que puedo hacer para apoyar",
        )

        fun pideOrientacionDeCuidado(texto: String): Boolean {
            val comienzo = comienzoDePeticion(texto)
            return preguntasDeCuidado.any { comienzo.empiezaCon(palabras(it)) }
        }

        private fun alias(parentesco: Parentesco): List<String> = when (parentesco) {
            Parentesco.madre -> listOf("madre", "mama", "mami")
            Parentesco.padre -> listOf("padre", "papa", "papi")
            Parentesco.abuela -> listOf("abuela", "abuelita")
            Parentesco.abuelo -> listOf("abuelo", "abuelito")
            Parentesco.otro -> emptyList()
            else -> listOf(parentesco.name)
        }
    }
}
