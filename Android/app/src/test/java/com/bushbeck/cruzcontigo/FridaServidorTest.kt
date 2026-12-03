package com.bushbeck.cruzcontigo

import com.bushbeck.cruzcontigo.model.Medication
import com.bushbeck.cruzcontigo.model.SugerenciaNotaFrida
import com.bushbeck.cruzcontigo.service.APIError
import com.bushbeck.cruzcontigo.service.FridaServidor
import java.io.IOException
import java.net.SocketTimeoutException
import java.util.UUID
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.Interceptor
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import okio.Buffer
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test

class ServidorFridaSimulado : Interceptor {
    sealed interface Respuesta {
        data class Http(val codigo: Int, val cuerpo: String) : Respuesta
        data object Falla : Respuesta
        data object Silencio : Respuesta
    }

    var respuesta: Respuesta = Respuesta.Silencio
    val pedidos = mutableListOf<Request>()
    val cuerpos = mutableListOf<String>()

    override fun intercept(chain: Interceptor.Chain): Response {
        val pedido = chain.request()
        pedidos += pedido
        cuerpos += Buffer().also { pedido.body?.writeTo(it) }.readUtf8()
        return when (val r = respuesta) {
            is Respuesta.Http -> Response.Builder()
                .request(pedido).protocol(Protocol.HTTP_1_1).code(r.codigo).message("simulada")
                .body(r.cuerpo.toResponseBody("application/json".toMediaType()))
                .build()
            Respuesta.Falla -> throw SocketTimeoutException("timeout")
            Respuesta.Silencio -> {
                while (!chain.call().isCanceled()) Thread.sleep(20)
                throw IOException("Canceled")
            }
        }
    }
}

class FridaServidorTest {
    private val interpretacionReal = """
        {"intencion":"medicamentos","periodo":"hoy","pendientes":false,"accion":"consultar","familiar":"mi mamá","orientacion":{"categoria":"ninguno","detalle":"ninguno","tono":"neutral","tema":"ninguno","enfoque":"normal"}}
    """.trimIndent()

    private val servidor = ServidorFridaSimulado()
    private lateinit var credencialPrevia: () -> String?

    @Before fun preparar() {
        credencialPrevia = FridaServidor.credencial
        FridaServidor.credencial = { "token-de-prueba" }
        FridaServidor.interceptores = listOf(servidor)
        FridaServidor.fallaReciente = null
    }

    @After fun limpiar() {
        FridaServidor.credencial = credencialPrevia
        FridaServidor.interceptores = emptyList()
        FridaServidor.fallaReciente = null
    }

    private suspend fun interpretar() = FridaServidor.interpretar(
        "¿Qué medicamentos toma mi mamá hoy?", emptyList(), emptyList(), null,
    )

    private inline fun <reified E : Throwable> lanza(crossinline bloque: suspend () -> Unit): E {
        val error = runCatching { runBlocking { bloque() } }.exceptionOrNull()
        assertTrue("Se esperaba ${E::class.simpleName} y llegó $error", error is E)
        return error as E
    }

    @Test fun decodificaLaInterpretacionRealYEnviaElToken() = runBlocking {
        servidor.respuesta = ServidorFridaSimulado.Respuesta.Http(200, interpretacionReal)
        val respuesta = interpretar()
        assertEquals("medicamentos", respuesta.intencion)
        assertEquals("hoy", respuesta.periodo)
        assertFalse(respuesta.pendientes)
        assertEquals("consultar", respuesta.accion)
        assertEquals("mi mamá", respuesta.familiar)
        assertEquals("normal", respuesta.orientacion.enfoque)

        val pedido = servidor.pedidos.single()
        assertEquals("POST", pedido.method)
        assertTrue(pedido.url.encodedPath.endsWith("/frida/interpretar"))
        assertEquals("Bearer token-de-prueba", pedido.header("Authorization"))
        val cuerpo = Json.parseToJsonElement(servidor.cuerpos.single()).jsonObject
        assertEquals("¿Qué medicamentos toma mi mamá hoy?", cuerpo["ultimoMensaje"]?.jsonPrimitive?.content)
        assertFalse("relatoPrevio nulo se omite como en iOS", "relatoPrevio" in cuerpo)
    }

    @Test fun aceptaFamiliarNulo() = runBlocking {
        servidor.respuesta = ServidorFridaSimulado.Respuesta.Http(200, interpretacionReal.replace("\"mi mamá\"", "null"))
        assertNull(interpretar().familiar)
        assertNull(FridaServidor.fallaReciente)
    }

    @Test fun decodificaLaSeleccionDelResumen() = runBlocking {
        servidor.respuesta = ServidorFridaSimulado.Respuesta.Http(200, """{"seleccion":[2,3,5]}""")
        assertEquals(listOf(2, 3, 5), FridaServidor.seleccionarResumen(listOf("uno", "dos", "tres", "cuatro", "cinco")))
        assertTrue(servidor.pedidos.single().url.encodedPath.endsWith("/frida/resumen"))
    }

    @Test fun decodificaLaRedaccion() = runBlocking {
        servidor.respuesta = ServidorFridaSimulado.Respuesta.Http(200, """{"respuesta":"  Gracias por contármelo.  "}""")
        val sugerencia = SugerenciaNotaFrida("ninguno", "ninguno", "dificil", emptySet())
        val texto = FridaServidor.redactar("Hoy fue un día pesado", emptyList(), sugerencia, null, "Te leo.", false)
        assertEquals("Gracias por contármelo.", texto)
        assertTrue(servidor.pedidos.single().url.encodedPath.endsWith("/frida/redactar"))
        val cuerpo = Json.parseToJsonElement(servidor.cuerpos.single()).jsonObject
        assertEquals("dificil", cuerpo["tono"]?.jsonPrimitive?.content)
        assertEquals("Te leo.", cuerpo["respuestaGuia"]?.jsonPrimitive?.content)
    }

    @Test fun unErrorJSONDelServidorSeLeeComoMensaje() {
        servidor.respuesta = ServidorFridaSimulado.Respuesta.Http(503, """{"error":"El modelo no está disponible"}""")
        val error = lanza<APIError.Servidor> { interpretar() }
        assertEquals("El modelo no está disponible", error.message)
    }

    @Test fun un502DeCloudflareEnTextoPlanoLanzaErrorSinPausa() {
        servidor.respuesta = ServidorFridaSimulado.Respuesta.Http(502, "error code: 502")
        assertEquals(502, lanza<APIError.Http> { interpretar() }.codigo)
        assertNull(FridaServidor.fallaReciente)
    }

    @Test fun unTiempoAgotadoLanzaErrorDeRedYPausaLosIntentos() {
        servidor.respuesta = ServidorFridaSimulado.Respuesta.Falla
        lanza<APIError.Red> { interpretar() }
        val falla = FridaServidor.fallaReciente
        assertNotNull(falla)
        assertTrue(System.currentTimeMillis() - falla!! < 1_000)
        assertEquals(60_000L, FridaServidor.pausaTrasFallaMs)

        lanza<FridaServidor.Falla.EnPausa> { interpretar() }
        assertEquals(1, servidor.pedidos.size)
    }

    @Test fun unServidorQueNoContestaSeCortaALosSeisSegundos() {
        servidor.respuesta = ServidorFridaSimulado.Respuesta.Silencio
        val inicio = System.currentTimeMillis()
        lanza<APIError.Red> { interpretar() }
        val duracion = System.currentTimeMillis() - inicio
        assertNotNull(FridaServidor.fallaReciente)
        assertTrue("Duró $duracion ms", duracion in 5_500..9_000)
    }

    @Test fun unExitoLimpiaLaFallaPasadaLaPausa() = runBlocking {
        servidor.respuesta = ServidorFridaSimulado.Respuesta.Http(200, interpretacionReal)
        FridaServidor.fallaReciente = System.currentTimeMillis() - FridaServidor.pausaTrasFallaMs - 1_000
        interpretar()
        assertNull(FridaServidor.fallaReciente)
    }

    @Test fun dentroDeLaPausaNoSeHaceNingunPedido() {
        servidor.respuesta = ServidorFridaSimulado.Respuesta.Http(200, interpretacionReal)
        FridaServidor.fallaReciente = System.currentTimeMillis() - FridaServidor.pausaTrasFallaMs + 5_000
        lanza<FridaServidor.Falla.EnPausa> { interpretar() }
        assertTrue(servidor.pedidos.isEmpty())
    }

    @Test fun laDosisSeMuestraSinCerosFinales() {
        fun etiqueta(dosis: String, unidad: String? = "mg") =
            Medication(recipientID = UUID.randomUUID(), name = "X", dose = dosis, unit = unidad, startDate = "2026-12-03").doseLabel
        assertEquals("500 mg", etiqueta("500.00"))
        assertEquals("0.5 mg", etiqueta("0.50"))
        assertEquals("2.25 mg", etiqueta("2.25"))
        assertEquals("100 mg", etiqueta("100"))
        assertEquals("10 ml", etiqueta("10.0", "ml"))
    }
}
