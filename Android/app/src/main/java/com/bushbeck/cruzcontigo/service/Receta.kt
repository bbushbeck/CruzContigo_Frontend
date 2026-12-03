package com.bushbeck.cruzcontigo.service

import android.content.Context
import android.net.Uri
import com.bushbeck.cruzcontigo.model.MedicamentoTranscrito
import com.bushbeck.cruzcontigo.model.Palabras
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.math.abs

/** Lee el texto de la receta con ML Kit, dentro del teléfono, y lo organiza con reglas locales. */
object RecetaExtractor {
    private data class Linea(val texto: String, val x: Int, val centro: Int, val alto: Int)

    suspend fun transcribir(contexto: Context, imagen: Uri): List<MedicamentoTranscrito> {
        val entrada = try {
            enDisco { InputImage.fromFilePath(contexto, imagen) }
        } catch (_: java.io.IOException) {
            throw ErrorVisible("No se pudo abrir la fotografía seleccionada.")
        }
        val lineas = reconocerTexto(entrada)
        if (lineas.isEmpty()) {
            throw ErrorVisible("No se encontró texto en la imagen. Intenta con una foto más nítida y bien iluminada.")
        }
        return RecetaTextoParser.medicamentos(lineas)
    }

    private suspend fun reconocerTexto(entrada: InputImage): List<String> {
        val reconocedor = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
        try {
            val lineas = suspendCancellableCoroutine { continuacion ->
                reconocedor.process(entrada)
                    .addOnSuccessListener { texto -> continuacion.resume(texto.textBlocks.flatMap { it.lines }) }
                    .addOnFailureListener { continuacion.resumeWithException(it) }
            }
            return ordenar(lineas.mapNotNull { linea ->
                linea.boundingBox?.let { Linea(linea.text, it.left, it.centerY(), it.height()) }
            })
        } finally {
            reconocedor.close()
        }
    }

    /** ML Kit agrupa por bloques; se ordena de arriba abajo y, en la misma altura, de izquierda a derecha. */
    private fun ordenar(lineas: List<Linea>): List<String> {
        val renglones = mutableListOf<MutableList<Linea>>()
        lineas.sortedBy { it.centro }.forEach { linea ->
            val renglon = renglones.lastOrNull()?.takeIf { abs(it.last().centro - linea.centro) < linea.alto / 2 }
            if (renglon != null) renglon.add(linea) else renglones.add(mutableListOf(linea))
        }
        return renglones.map { renglon -> renglon.sortedBy { it.x }.joinToString(" ") { it.texto } }
    }
}

object RecetaTextoParser {
    fun medicamentos(lineas: List<String>): List<MedicamentoTranscrito> {
        val resultado = mutableListOf<MedicamentoTranscrito>()
        var actual: MedicamentoTranscrito? = null
        var nombrePendiente: String? = null

        fun iniciar(nombre: String) {
            actual?.let(resultado::add)
            actual = MedicamentoTranscrito(nombre)
            nombrePendiente = null
        }

        fun completarDosis(dosis: MatchResult) {
            actual = actual?.let {
                if (it.dosis != null) it else it.copy(dosis = dosis.groupValues[1], unidad = dosis.groupValues[2])
            }
        }

        for (linea in lineas.map { it.replace(espacios, " ").trim() }.filter { it.isNotEmpty() }) {
            if (esEncabezado(linea)) {
                nombrePendiente = null
                continue
            }
            val dosis = patronDosis.find(linea)
            val esIndicacion = empiezaConInstruccion(linea)
            val pendiente = nombrePendiente

            if (dosis != null && !esIndicacion) {
                val nombre = limpiarNombre(linea.substring(0, dosis.range.first))
                if (tieneLetras(nombre)) iniciar(nombre) else if (pendiente != null) iniciar(pendiente)
                completarDosis(dosis)
            } else if (esIndicacion) {
                if (pendiente != null) iniciar(pendiente)
                if (actual == null) continue
                dosis?.let(::completarDosis)
                actual = actual?.let { it.copy(indicacion = listOfNotNull(it.indicacion, linea).joinToString(" ")) }
            } else if (pareceNombre(linea)) {
                nombrePendiente = linea
                continue
            }

            actual = actual?.let {
                it.copy(
                    presentacion = it.presentacion ?: presentacion.find(linea)?.value,
                    frecuencia = it.frecuencia ?: frecuencia.find(linea)?.value,
                    duracionDias = it.duracionDias ?: duracionDias(linea),
                )
            }
        }
        actual?.let(resultado::add)
        return resultado
    }

    private val espacios = Regex("\\s+")
    private val opciones = setOf(RegexOption.IGNORE_CASE)

    private val patronDosis =
        Regex("(\\d+(?:[.,]\\d+)?)\\s*(mcg|µg|mg|ml|g|ui|u\\.i\\.|%)(?![a-záéíóúñ])", opciones)

    private val frecuencia = Regex(
        "cada\\s+\\d+(?:[.,]\\d+)?\\s*(?:horas?|hrs?|h|minutos?|min|d[ií]as?|semanas?)(?![a-záéíóúñ])" +
            "|\\d+\\s+(?:veces|vez)\\s+(?:al|por)\\s+(?:d[ií]a|semana)" +
            "|(?:una|dos|tres|cuatro)\\s+(?:veces|vez)\\s+al\\s+d[ií]a" +
            "|cada\\s+(?:ma[ñn]ana|noche|d[ií]a|tercer\\s+d[ií]a)" +
            "|en\\s+ayunas|antes\\s+de\\s+dormir|al\\s+acostarse|diariamente|diario",
        opciones,
    )

    private val duracion = Regex("(?:por|durante)\\s+(\\d+)\\s*(d[ií]as?|semanas?|mes(?:es)?)", opciones)

    private val presentacion = Regex(
        "(?<![a-záéíóúñ])(?:tabletas?|c[aá]psulas?|comprimidos?|grageas?|soluci[oó]n|suspensi[oó]n|jarabe|gotas|" +
            "crema|ung[üu]ento|pomada|gel|inyectable|ampolletas?|ampollas?|parches?|sobres?|[oó]vulos?|" +
            "supositorios?|aerosol|inhalador)(?![a-záéíóúñ])",
        opciones,
    )

    /** Datos del paciente, del médico o de la clínica: nunca son medicamentos. */
    private val encabezados = listOf(
        "paciente", "nombre", "edad", "fecha", "dr ", "dr.", "dra", "doctor", "medico", "cedula",
        "firma", "tel", "direccion", "domicilio", "hospital", "clinica", "diagnostico", "peso",
        "talla", "folio", "especialidad", "consultorio", "alergia", "temperatura", "rfc", "receta",
    )

    /** Palabras con las que empieza una instrucción de toma, no el nombre de un medicamento. */
    private val instrucciones = listOf(
        "tomar", "tome", "toma", "aplicar", "aplique", "administrar", "administre", "dar", "de ",
        "ingerir", "colocar", "coloque", "usar", "use", "inhalar", "inhale", "masticar", "disolver",
        "via ", "indicacion", "indicaciones", "instrucciones", "dosis:",
    )

    private val vinetas = Regex("^\\s*(?:rx[:.]?\\s*)?(?:\\d+\\s*[.)-]\\s*|[-•*·]\\s*)?", opciones)
    private val dosisCombinada = Regex("\\s*\\d+(?:[.,]\\d+)?\\s*/\\s*$")

    private fun esEncabezado(linea: String) =
        Palabras.plegar(linea).let { texto -> encabezados.any { empieza(texto, it) } }

    private fun empiezaConInstruccion(linea: String) =
        Palabras.plegar(limpiarNombre(linea)).let { texto -> instrucciones.any { empieza(texto, it) } }

    /**
     * Compara palabras completas: "tel" no debe coincidir con "Telmisartán". Los prefijos que
     * ya terminan en espacio o signo están delimitados ("de una tableta", "vía oral", "Dr. Ruiz").
     */
    private fun empieza(texto: String, palabra: String): Boolean {
        if (!texto.startsWith(palabra)) return false
        return !palabra.last().isLetter() || texto.getOrNull(palabra.length)?.isLetter() != true
    }

    private fun duracionDias(linea: String): Int? {
        val encontrada = duracion.find(linea) ?: return null
        val cantidad = encontrada.groupValues[1].toIntOrNull()?.takeIf { it <= 3650 } ?: return null
        val periodo = Palabras.plegar(encontrada.groupValues[2])
        return when {
            periodo.startsWith("semana") -> cantidad * 7
            periodo.startsWith("mes") -> cantidad * 30
            else -> cantidad
        }
    }

    /**
     * Quita viñetas y numeración ("1.", "2)", "-", "•", "Rx:") y la primera cifra de una
     * dosis combinada ("Amoxicilina/Ácido clavulánico 875/" → sin "875/").
     */
    private fun limpiarNombre(texto: String): String =
        texto.replaceFirst(vinetas, "").replace(dosisCombinada, "").trim { it.isWhitespace() || it in ",;:-/" }

    private fun tieneLetras(texto: String) = texto.count { it.isLetter() } >= 3

    /** Una línea corta, sin números, que podría ser el nombre de un medicamento cuya dosis viene después. */
    private fun pareceNombre(linea: String): Boolean {
        val nombre = limpiarNombre(linea)
        return tieneLetras(nombre) && nombre.none { it.isDigit() } && nombre.split(" ").size <= 4
    }
}
