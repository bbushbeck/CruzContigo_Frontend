package com.bushbeck.cruzcontigo.viewmodel

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/** Estado de carga de una pantalla. */
sealed interface Estado {
    data object Inicial : Estado
    data object Cargando : Estado
    data object Listo : Estado
    data class Error(val mensaje: String) : Estado

    /** El servidor respondió 403: el acceso fue retirado o venció. */
    data class SinAcceso(val mensaje: String) : Estado
}

/** Solicitud pendiente de abrir Frida desde un atajo; se entrega una sola vez. */
object SolicitudesDeFrida {
    /** Cada solicitud es un objeto distinto, aunque la pregunta se repita. */
    class Solicitud(val pregunta: String?)

    var pendiente by mutableStateOf<Solicitud?>(null)
        private set

    fun abrir(pregunta: String? = null) {
        pendiente = Solicitud(pregunta?.trim()?.ifEmpty { null })
    }

    fun tomar(): Solicitud? = pendiente.also { pendiente = null }
}
