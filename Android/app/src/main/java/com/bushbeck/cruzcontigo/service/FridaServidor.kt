package com.bushbeck.cruzcontigo.service

import com.bushbeck.cruzcontigo.model.SugerenciaNotaFrida
import com.bushbeck.cruzcontigo.model.json
import kotlinx.serialization.Serializable
import kotlinx.serialization.serializer
import okhttp3.Interceptor

object FridaServidor {
    @Serializable
    data class Orientacion(
        val categoria: String,
        val detalle: String,
        val tono: String,
        val tema: String,
        val enfoque: String,
    )

    @Serializable
    data class Interpretacion(
        val intencion: String,
        val periodo: String,
        val pendientes: Boolean,
        val accion: String,
        val familiar: String? = null,
        val orientacion: Orientacion,
    )

    @Serializable
    data class Turno(val deFrida: Boolean, val texto: String)

    @Serializable
    private data class PedidoInterpretacion(
        val ultimoMensaje: String,
        val detallesCubiertos: List<String>,
        val respuestasRecientes: List<String>,
        val relatoPrevio: String?,
    )

    @Serializable
    private data class PedidoResumen(val turnos: List<String>)

    @Serializable
    private data class PedidoRedaccion(
        val ultimoMensaje: String,
        val historial: List<Turno>,
        val tono: String,
        val enfoque: String,
        val pregunta: String?,
        val respuestaGuia: String,
        val recibeCuidados: Boolean,
    )

    @Serializable
    private data class Redaccion(val respuesta: String)

    @Serializable
    private data class Seleccion(val seleccion: List<Int>)

    sealed class Falla(mensaje: String) : Exception(mensaje) {
        class SinConfiguracion : Falla("Sin servidor configurado o sin sesión.")
        class EnPausa : Falla("El servidor falló hace poco.")
    }

    const val pausaTrasFallaMs = 60_000L

    @Volatile var fallaReciente: Long? = null
    internal var credencial: () -> String? = { AuthTokenStore.cargar() }
    internal var interceptores: List<Interceptor> = emptyList()

    suspend fun interpretar(
        ultimoMensaje: String, detallesCubiertos: List<String>, respuestasRecientes: List<String>, relatoPrevio: String?,
    ): Interpretacion = enviar(
        "frida/interpretar", 6_000L,
        json.encodeToString(
            serializer<PedidoInterpretacion>(),
            PedidoInterpretacion(ultimoMensaje, detallesCubiertos, respuestasRecientes, relatoPrevio),
        ),
    )

    suspend fun seleccionarResumen(turnos: List<String>): List<Int> =
        enviar<Seleccion>(
            "frida/resumen", 8_000L, json.encodeToString(serializer<PedidoResumen>(), PedidoResumen(turnos)),
        ).seleccion

    suspend fun redactar(
        ultimoMensaje: String, historial: List<Turno>, sugerencia: SugerenciaNotaFrida,
        pregunta: SugerenciaNotaFrida.Detalle?, respuestaGuia: String, recibeCuidados: Boolean,
    ): String {
        val pedido = PedidoRedaccion(
            ultimoMensaje, historial.takeLast(8), sugerencia.tono.name, sugerencia.enfoque.name,
            pregunta?.pregunta, respuestaGuia, recibeCuidados,
        )
        val respuesta = enviar<Redaccion>(
            "frida/redactar", 7_000L, json.encodeToString(serializer<PedidoRedaccion>(), pedido),
        )
        return respuesta.respuesta.trim().ifEmpty { throw APIError.Decodificacion() }
    }

    private suspend inline fun <reified T> enviar(ruta: String, esperaMs: Long, cuerpo: String): T {
        val token = credencial()
        if (AppConfig.apiBaseURL == null || token == null) throw Falla.SinConfiguracion()
        val ultima = fallaReciente
        if (ultima != null && System.currentTimeMillis() - ultima < pausaTrasFallaMs) throw Falla.EnPausa()
        val http = APIClient.clienteCon(esperaMs, interceptores)
        return try {
            val texto = APIClient.ejecutar(ruta, "POST", cuerpo, token = token, http = http)
            APIClient.decodificar<T>(texto).also { fallaReciente = null }
        } catch (e: APIError.Red) {
            fallaReciente = System.currentTimeMillis()
            throw e
        }
    }
}
