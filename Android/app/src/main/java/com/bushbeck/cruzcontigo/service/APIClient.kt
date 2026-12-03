package com.bushbeck.cruzcontigo.service

import com.bushbeck.cruzcontigo.BuildConfig
import com.bushbeck.cruzcontigo.model.json
import java.io.IOException
import java.util.concurrent.TimeUnit
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.serializer
import okhttp3.Call
import okhttp3.Callback
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.Interceptor
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

object AppConfig {
    val apiBaseURL: HttpUrl? = BuildConfig.CRUZ_API_URL.toHttpUrlOrNull()
}

sealed class APIError(mensaje: String) : Exception(mensaje) {
    class Http(val codigo: Int) : APIError("El servidor respondió con error $codigo.")
    class Servidor(mensaje: String) : APIError(mensaje)

    /** 403: la cuenta no tiene (o ya no tiene) permiso sobre el recurso. */
    class SinAcceso(mensaje: String) : APIError(mensaje)

    /** 401: el servidor rechazó el token (sesión expirada o revocada, RNF-01). */
    class SesionExpirada(mensaje: String) : APIError(mensaje)
    class Decodificacion : APIError("No se pudieron leer los datos recibidos.")
    class Red : APIError("No hay conexión con el servidor.")
}

/** Mensaje para mostrar a la persona. */
val Throwable.mensaje: String
    get() = (this as? APIError)?.message ?: (this as? ErrorVisible)?.message ?: "Ocurrió un error inesperado."

/** Errores propios de la app con un texto listo para mostrarse. */
open class ErrorVisible(mensaje: String) : Exception(mensaje)

/** Como `runCatching`, pero deja pasar la cancelación de la corrutina. */
inline fun <T> intentar(bloque: () -> T): Result<T> = try {
    Result.success(bloque())
} catch (e: CancellationException) {
    throw e
} catch (e: Exception) {
    Result.failure(e)
}

object Sesion {
    private val _expirada = MutableSharedFlow<Unit>(
        extraBufferCapacity = 1, onBufferOverflow = BufferOverflow.DROP_OLDEST,
    )

    /** Emite cuando la API responde 401; la app debe volver a la pantalla de acceso. */
    val expirada: SharedFlow<Unit> = _expirada

    fun expirar() {
        AuthTokenStore.eliminar()
        _expirada.tryEmit(Unit)
    }
}

object APIClient {
    private val cliente = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .build()
    private val tipoJSON = "application/json".toMediaType()

    suspend inline fun <reified T> get(ruta: String, consulta: Map<String, String> = emptyMap()): T =
        decodificar(ejecutar(ruta, "GET", consulta = consulta))

    suspend inline fun <reified B, reified T> post(ruta: String, cuerpo: B): T =
        decodificar(ejecutar(ruta, "POST", json.encodeToString(serializer<B>(), cuerpo)))

    suspend inline fun <reified B, reified T> put(ruta: String, cuerpo: B): T =
        decodificar(ejecutar(ruta, "PUT", json.encodeToString(serializer<B>(), cuerpo)))

    suspend fun getTexto(ruta: String): String = ejecutar(ruta, "GET")

    suspend fun delete(ruta: String, token: String? = null) {
        ejecutar(ruta, "DELETE", token = token)
    }

    fun clienteCon(esperaMs: Long, interceptores: List<Interceptor> = emptyList()): OkHttpClient =
        cliente.newBuilder()
            .callTimeout(esperaMs, TimeUnit.MILLISECONDS)
            .apply { interceptores.forEach { addInterceptor(it) } }
            .build()

    inline fun <reified T> decodificar(texto: String): T = try {
        json.decodeFromString(serializer<T>(), texto)
    } catch (_: SerializationException) {
        throw APIError.Decodificacion()
    } catch (_: IllegalArgumentException) {
        throw APIError.Decodificacion()
    } catch (_: java.time.format.DateTimeParseException) {
        throw APIError.Decodificacion()
    }

    @PublishedApi
    internal suspend fun ejecutar(
        ruta: String,
        metodo: String,
        cuerpo: String? = null,
        consulta: Map<String, String> = emptyMap(),
        token: String? = null,
        http: OkHttpClient = cliente,
    ): String = withContext(Dispatchers.IO) {
        val base = AppConfig.apiBaseURL
            ?: throw APIError.Servidor("Configura CRUZ_API_URL para conectar con la API.")
        val url = base.newBuilder().addPathSegments(ruta).apply {
            consulta.forEach { (nombre, valor) -> addQueryParameter(nombre, valor) }
        }.build()
        val tokenUsado = token ?: AuthTokenStore.cargar()
        val peticion = Request.Builder().url(url)
            .method(metodo, cuerpo?.toRequestBody(tipoJSON))
            .header("Accept", "application/json")
            .apply { tokenUsado?.let { header("Authorization", "Bearer $it") } }
            .build()

        val (codigo, texto) = try {
            http.newCall(peticion).esperar().use { it.code to it.body.string() }
        } catch (_: IOException) {
            throw APIError.Red()
        }
        if (codigo !in 200..299) throw errorDe(codigo, texto, tokenUsado)
        texto
    }

    private fun errorDe(codigo: Int, texto: String, tokenUsado: String?): APIError {
        val mensaje = runCatching { json.decodeFromString<RespuestaError>(texto).mensaje }.getOrNull()
        return when {
            codigo == 401 -> {
                // RNF-01: sesión expirada o revocada. Una respuesta tardía de una sesión
                // anterior no debe cerrar la sesión nueva.
                if (tokenUsado == AuthTokenStore.cargar()) Sesion.expirar()
                APIError.SesionExpirada(mensaje ?: "La sesión expiró. Vuelve a iniciar sesión.")
            }
            codigo == 403 -> APIError.SinAcceso(mensaje ?: "Ya no tienes acceso a esta información.")
            mensaje != null -> APIError.Servidor(mensaje)
            else -> APIError.Http(codigo)
        }
    }

    private suspend fun Call.esperar(): Response = suspendCancellableCoroutine { continuacion ->
        continuacion.invokeOnCancellation { cancel() }
        enqueue(object : Callback {
            override fun onFailure(call: Call, e: IOException) = continuacion.resumeWithException(e)
            override fun onResponse(call: Call, response: Response) =
                continuacion.resume(response) { _, _, _ -> response.close() }
        })
    }

    @Serializable
    private data class RespuestaError(val error: String, val detalles: Map<String, List<String>>? = null) {
        val mensaje: String get() = detalles?.values?.firstNotNullOfOrNull { it.firstOrNull() } ?: error
    }
}
