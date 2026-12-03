package com.bushbeck.cruzcontigo.service

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.widget.Toast
import androidx.core.net.toUri
import com.bushbeck.cruzcontigo.model.Palabras
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.WriterException
import com.google.zxing.qrcode.QRCodeWriter
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel
import kotlin.math.sqrt

object GeneradorQR {
    /** Genera el código en el teléfono, sin conexión. */
    fun imagen(texto: String, lado: Int = 1024): Bitmap? {
        val ajustes = mapOf(
            EncodeHintType.ERROR_CORRECTION to ErrorCorrectionLevel.M,
            EncodeHintType.CHARACTER_SET to "UTF-8",
            EncodeHintType.MARGIN to 1,
        )
        val matriz = try {
            QRCodeWriter().encode(texto, BarcodeFormat.QR_CODE, lado, lado, ajustes)
        } catch (_: WriterException) {
            return null
        }
        val puntos = IntArray(matriz.width * matriz.height) { i ->
            if (matriz[i % matriz.width, i / matriz.width]) 0xFF000000.toInt() else 0xFFFFFFFF.toInt()
        }
        return Bitmap.createBitmap(puntos, matriz.width, matriz.height, Bitmap.Config.ARGB_8888)
    }
}

/** Abre el marcador con el número escrito. La persona siempre confirma la llamada. */
fun Context.marcar(telefono: String) = abrirExterna(
    Intent(Intent.ACTION_DIAL, "tel:${telefono.filter { it.isDigit() || it == '+' }}".toUri()),
    "Este dispositivo no puede hacer llamadas.",
)

fun Context.compartirTexto(texto: String) = abrirExterna(
    Intent.createChooser(
        Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, texto), null,
    ),
    "No hay una app para compartir.",
)

fun Context.abrirExterna(intento: Intent, siFalla: String) {
    try {
        startActivity(intento)
    } catch (_: ActivityNotFoundException) {
        Toast.makeText(this, siFalla, Toast.LENGTH_LONG).show()
    }
}

enum class CategoriaRecordatorio(val nombre: String) {
    medicamento("Medicamento"),
    citaMedica("Cita médica"),
    actividadDeCuidado("Actividad de cuidado"),
    general("General"),
}

/**
 * Compara el título con ejemplos de cada categoría por parecido entre letras (trigramas).
 * iOS usa `NLEmbedding`; Android no incluye un modelo de oraciones en español, así que
 * esta versión no entiende significados y no se presenta como IA.
 */
object ClasificadorRecordatorios {
    private val ejemplos = mapOf(
        CategoriaRecordatorio.medicamento to listOf(
            "Dar la medicina recetada por el doctor", "Administrar las pastillas a mi familiar",
            "Tomar el tratamiento diario a la hora indicada", "Recordar la dosis del medicamento de la noche",
            "Tomar medicamento", "Tomar pastillas", "Paracetamol", "Ibuprofeno",
            "Tomar paracetamol para el dolor", "Administrar la dosis recetada",
        ),
        CategoriaRecordatorio.citaMedica to listOf(
            "Llevar a mi familiar a consulta con el doctor", "Ir a la cita médica en el hospital",
            "Acudir a revisión con el especialista", "Asistir a la consulta de cardiología",
            "Ir al cardiólogo", "Cita médica",
        ),
        CategoriaRecordatorio.actividadDeCuidado to listOf(
            "Ayudar a mi familiar a desayunar", "Acompañar a la persona a bañarse",
            "Preparar la comida de la persona que cuido", "Apoyar a mi familiar para caminar",
            "Ayudar a bañarse", "Cambiar la ropa de cama",
        ),
        CategoriaRecordatorio.general to listOf(
            "Comprar artículos de limpieza", "Llamar a un amigo por teléfono", "Revisar documentos personales",
            "Organizar una reunión familiar", "Pagar la factura del teléfono",
        ),
    ).flatMap { (categoria, frases) -> frases.map { categoria to trigramas(it) } }

    private const val parecidoMinimo = 0.3

    /** `null` si ningún ejemplo se parece lo suficiente. */
    fun clasificar(titulo: String): CategoriaRecordatorio? {
        val buscado = trigramas(titulo)
        return ejemplos.map { (categoria, ejemplo) -> categoria to parecido(buscado, ejemplo) }
            .maxByOrNull { it.second }
            ?.takeIf { it.second >= parecidoMinimo }
            ?.first
    }

    private fun trigramas(texto: String): Set<String> =
        Palabras.de(texto).filter { it.length > 2 }.flatMap { " $it ".windowed(3) }.toSet()

    private fun parecido(a: Set<String>, b: Set<String>): Double =
        if (a.isEmpty() || b.isEmpty()) 0.0 else a.intersect(b).size / sqrt(a.size.toDouble() * b.size)
}
