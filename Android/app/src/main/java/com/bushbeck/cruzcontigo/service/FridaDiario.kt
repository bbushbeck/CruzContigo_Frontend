package com.bushbeck.cruzcontigo.service

import com.bushbeck.cruzcontigo.model.BorradorDiarioFrida
import com.bushbeck.cruzcontigo.model.FragmentosRelatoFrida
import com.bushbeck.cruzcontigo.model.InterpretacionFrida
import com.bushbeck.cruzcontigo.model.SolicitudNota
import com.bushbeck.cruzcontigo.model.SugerenciaNotaFrida

/** Un modelo de lenguaje que se ejecuta en el teléfono. Debe devolver `null` si no está disponible. */
interface ModeloFrida {
    suspend fun interpretar(ultimoMensaje: String, relato: BorradorDiarioFrida?): InterpretacionFrida?
    suspend fun seleccionarResumen(fragmentos: FragmentosRelatoFrida): List<Int>?
}

/**
 * En iOS este punto usa Foundation Models. En Android usa Gemini Nano en los teléfonos
 * compatibles; si no está disponible, Frida usa sus reglas de respaldo.
 */
object FridaDiario {
    var modelo: ModeloFrida? = null

    suspend fun interpretar(ultimoMensaje: String, relato: BorradorDiarioFrida?): InterpretacionFrida? {
        if (ultimoMensaje.length > SolicitudNota.largoMaximo) return null
        val cubiertos = relato?.detallesCubiertos.orEmpty()
        val remota = intentar {
            FridaServidor.interpretar(
                ultimoMensaje, cubiertos.map { it.name }.sorted(),
                relato?.respuestasDadas.orEmpty().takeLast(4), relato?.nota?.texto,
            )
        }.getOrNull()
        if (remota != null) {
            val orientacion = SugerenciaNotaFrida(
                remota.orientacion.categoria, remota.orientacion.detalle, remota.orientacion.tono, cubiertos,
                esRelato = remota.intencion == "relato", temaEscucha = remota.orientacion.tema,
                enfoque = remota.orientacion.enfoque,
            )
            return InterpretacionFrida.crear(
                remota.intencion, remota.periodo, remota.pendientes, remota.accion, remota.familiar, orientacion,
            )
        }
        return intentar { modelo?.interpretar(ultimoMensaje, relato) }.getOrNull()
    }

    suspend fun seleccionarResumen(fragmentos: FragmentosRelatoFrida): List<Int>? {
        if (fragmentos.turnos.size < 2) return null
        intentar { FridaServidor.seleccionarResumen(fragmentos.turnos) }.getOrNull()?.let { return it }
        return intentar { modelo?.seleccionarResumen(fragmentos) }.getOrNull()
    }
}
