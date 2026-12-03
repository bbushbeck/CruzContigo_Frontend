package com.bushbeck.cruzcontigo.service

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.bushbeck.cruzcontigo.model.BorradorDiarioFrida
import com.bushbeck.cruzcontigo.model.FragmentosRelatoFrida
import com.bushbeck.cruzcontigo.model.InterpretacionFrida
import com.bushbeck.cruzcontigo.model.RespuestaModeloFrida
import com.bushbeck.cruzcontigo.model.SolicitudNota
import com.google.mlkit.genai.common.DownloadStatus
import com.google.mlkit.genai.common.FeatureStatus
import com.google.mlkit.genai.prompt.Generation
import com.google.mlkit.genai.prompt.GenerativeModel
import com.google.mlkit.genai.prompt.TextPart
import com.google.mlkit.genai.prompt.generateContentRequest
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Gemini Nano (ML Kit GenAI, beta). Se ejecuta dentro del teléfono: los mensajes no se envían
 * a un servidor para interpretarlos. Si falla o tarda, devuelve `null` y Frida usa sus reglas.
 */
object GeminiNanoFrida : ModeloFrida {
    sealed interface Estado {
        data object SinRevisar : Estado
        data object NoDisponible : Estado
        data object Descargable : Estado
        data class Descargando(val megas: Long?) : Estado
        data object Fallo : Estado
        data object Listo : Estado
    }

    var estado by mutableStateOf<Estado>(Estado.SinRevisar)
        private set

    private const val esperaMaxima = 12_000L

    // La descarga sigue aunque se cierre el chat.
    private val alcance = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var descarga: Job? = null

    private val cliente: GenerativeModel? by lazy { runCatching { Generation.getClient() }.getOrNull() }

    /** Se llama al abrir el chat. No descarga nada por su cuenta. */
    suspend fun preparar() {
        if (descarga?.isActive == true || estado == Estado.Listo) return
        val modelo = cliente
        val disponibilidad = intentar { modelo?.checkStatus() }.getOrNull()
        when (disponibilidad) {
            FeatureStatus.AVAILABLE -> {
                estado = Estado.Listo
                // Cargarlo en memoria hace más rápida la primera respuesta; es opcional.
                intentar { modelo?.warmup() }
            }
            FeatureStatus.DOWNLOADABLE -> estado = Estado.Descargable
            // Otra app o el sistema ya lo está descargando: seguir esa descarga no inicia otra.
            FeatureStatus.DOWNLOADING -> descargar()
            else -> estado = Estado.NoDisponible
        }
    }

    /** Solo se llama si la persona lo acepta o si el modelo ya se estaba descargando. */
    fun descargar() {
        val modelo = cliente ?: return
        if (descarga?.isActive == true) return
        estado = Estado.Descargando(null)
        descarga = alcance.launch {
            val resultado = intentar {
                modelo.download().collect { avance ->
                    when (avance) {
                        is DownloadStatus.DownloadProgress ->
                            estado = Estado.Descargando(avance.totalBytesDownloaded / 1_000_000)
                        is DownloadStatus.DownloadFailed -> throw avance.e
                        else -> Unit
                    }
                }
                modelo.checkStatus()
            }
            estado = if (resultado.getOrNull() == FeatureStatus.AVAILABLE) Estado.Listo else Estado.Fallo
        }
    }

    override suspend fun interpretar(ultimoMensaje: String, relato: BorradorDiarioFrida?): InterpretacionFrida? {
        if (ultimoMensaje.length > SolicitudNota.largoMaximo) return null
        val respuesta = generar(RespuestaModeloFrida.instrucciones(ultimoMensaje, relato), 256) ?: return null
        return RespuestaModeloFrida.interpretar(respuesta, relato)
    }

    override suspend fun seleccionarResumen(fragmentos: FragmentosRelatoFrida): List<Int>? {
        if (fragmentos.turnos.size < 2) return null
        val respuesta = generar(RespuestaModeloFrida.instruccionesResumen(fragmentos), 256) ?: return null
        return RespuestaModeloFrida.seleccion(respuesta, fragmentos)
    }

    private suspend fun generar(instrucciones: String, maximo: Int): String? {
        val modelo = cliente
        if (modelo == null || estado != Estado.Listo) return null
        val solicitud = generateContentRequest(TextPart(instrucciones)) {
            temperature = 0f
            topK = 1
            candidateCount = 1
            maxOutputTokens = maximo
        }
        // Ocupado, sin cuota o en segundo plano: no se reintenta para no hacer esperar a la persona.
        return withTimeoutOrNull(esperaMaxima) {
            intentar { modelo.generateContent(solicitud).candidates.firstOrNull()?.text }.getOrNull()
        }
    }
}
