package com.bushbeck.cruzcontigo.service

import com.bushbeck.cruzcontigo.model.BorradorDiarioFrida
import com.bushbeck.cruzcontigo.model.FragmentosRelatoFrida
import com.bushbeck.cruzcontigo.model.InterpretacionFrida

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
}
