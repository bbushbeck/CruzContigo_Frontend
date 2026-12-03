package com.bushbeck.cruzcontigo.service

import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/** Dictado en español que solo usa reconocimiento dentro del teléfono. */
class DictadoFrida(private val contexto: Context) {
    enum class Estado { listo, escuchando, terminando }

    var estado by mutableStateOf(Estado.listo)
        private set
    var transcripcion by mutableStateOf("")
        private set
    var mensaje by mutableStateOf<String?>(null)
        private set

    private var reconocedor: SpeechRecognizer? = null

    /** Requiere el permiso de micrófono ya concedido. */
    fun iniciar() {
        if (estado != Estado.listo) return
        mensaje = null
        transcripcion = ""

        // Las consultas pueden contener nombres y datos de salud: nunca se envían a un servidor de voz.
        if (Build.VERSION.SDK_INT < 31 || !SpeechRecognizer.isOnDeviceRecognitionAvailable(contexto)) {
            fallar("El dictado en español sin conexión no está disponible. Puedes escribir tu consulta.")
            return
        }
        val nuevo = SpeechRecognizer.createOnDeviceSpeechRecognizer(contexto)
        reconocedor = nuevo
        nuevo.setRecognitionListener(Oyente(nuevo))
        nuevo.startListening(
            Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
                .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                .putExtra(RecognizerIntent.EXTRA_LANGUAGE, "es-MX")
                .putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true),
        )
        estado = Estado.escuchando
    }

    fun sinPermiso() = fallar("Habilita el micrófono en Ajustes o escribe tu consulta.")

    fun terminar() {
        if (estado != Estado.escuchando) return
        estado = Estado.terminando
        reconocedor?.stopListening()
    }

    fun cancelar() {
        reconocedor?.destroy()
        reconocedor = null
        estado = Estado.listo
    }

    private fun fallar(texto: String) {
        mensaje = texto
        cancelar()
    }

    /** Ignora los avisos de un dictado anterior que ya se canceló. */
    private inner class Oyente(private val propio: SpeechRecognizer) : RecognitionListener {
        private val vigente get() = reconocedor === propio

        private fun recibir(resultados: Bundle?) {
            val texto = resultados?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()
            if (!texto.isNullOrEmpty()) transcripcion = texto
        }

        override fun onPartialResults(partialResults: Bundle?) {
            if (vigente) recibir(partialResults)
        }

        override fun onResults(results: Bundle?) {
            if (!vigente) return
            recibir(results)
            if (transcripcion.isEmpty()) mensaje = "No entendí el audio. Puedes dictar de nuevo o escribir."
            cancelar()
        }

        override fun onError(error: Int) {
            if (!vigente) return
            when {
                error == SpeechRecognizer.ERROR_LANGUAGE_NOT_SUPPORTED ||
                    error == SpeechRecognizer.ERROR_LANGUAGE_UNAVAILABLE ->
                    fallar("El dictado en español sin conexión no está disponible. Puedes escribir tu consulta.")
                error == SpeechRecognizer.ERROR_AUDIO ->
                    fallar("No pudimos iniciar el micrófono. Intenta de nuevo o escribe tu consulta.")
                transcripcion.isEmpty() -> fallar("No entendí el audio. Puedes dictar de nuevo o escribir.")
                else -> cancelar()
            }
        }

        override fun onReadyForSpeech(params: Bundle?) = Unit
        override fun onBeginningOfSpeech() = Unit
        override fun onRmsChanged(rmsdB: Float) = Unit
        override fun onBufferReceived(buffer: ByteArray?) = Unit
        override fun onEndOfSpeech() = Unit
        override fun onEvent(eventType: Int, params: Bundle?) = Unit
    }
}
