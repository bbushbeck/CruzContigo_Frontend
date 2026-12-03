package com.bushbeck.cruzcontigo

import com.bushbeck.cruzcontigo.model.*
import com.bushbeck.cruzcontigo.model.ConsultaFrida.Periodo
import com.bushbeck.cruzcontigo.model.ConsultaFrida.Tema
import com.bushbeck.cruzcontigo.model.PedidoDiarioFrida.Accion
import com.bushbeck.cruzcontigo.model.SugerenciaNotaFrida.Detalle
import com.bushbeck.cruzcontigo.model.SugerenciaNotaFrida.Tono
import org.junit.Assert.*
import org.junit.Test

class FridaTest {
    private fun consulta(texto: String) = ConsultaFrida.interpretar(texto)
    private fun pedido(texto: String) = PedidoDiarioFrida.interpretar(texto)

    private fun modelo(
        intencion: String, periodo: String = "todos", pendientes: Boolean = false,
        accion: String = "consultar", familiar: String? = null,
    ) = InterpretacionFrida.crear(
        intencion, periodo, pendientes, accion, familiar,
        SugerenciaNotaFrida("otro", "ninguno", "neutral", emptySet(), esRelato = intencion == "relato"),
    )

    // Apoyo

    @Test fun reconoceExpresionesDeDano() = listOf(
        "Me quiero matar", "Quiero matarme", "Me voy a suicidar", "Quiero quitarme la vida",
        "Ya no quiero vivir", "A veces pienso en matarme", "Frida solo escúchame, me quiero morir",
        "No, quiero morir", "Me quiero hacer daño", "Me voy a lastimar", "Quisiera no despertar",
    ).forEach { assertEquals(it, ApoyoFrida.hacerseDano, ApoyoFrida.detectar(it)) }

    @Test fun priorizaElPeligroInmediato() = listOf(
        "Me tomé todas las pastillas", "No estoy a salvo", "Me están golpeando",
        "Me acabo de hacer daño", "Me quiero morir y ya me tomé muchas pastillas",
    ).forEach { assertEquals(it, ApoyoFrida.peligroInmediato, ApoyoFrida.detectar(it)) }

    @Test fun distingueElDesahogoYLasNegaciones() = listOf(
        "Tengo que alimentar a mi familia y no tengo dinero", "Hoy tuve un día horrible y estoy muy triste",
        "No me quiero matar", "No quiero morir", "Me quiero morir de risa",
        "¿Qué significa la frase me quiero matar?", "Me están acompañando y estoy a salvo",
    ).forEach { assertNull(it, ApoyoFrida.detectar(it)) }

    @Test fun distinguePeticionesDeExpresionesDeAgobio() {
        val desahogo = "No he acabado tengo muchas cosas tengo que alimentar a mi familia"
        assertTrue(IntencionEscuchaFrida.pideEscucha(desahogo))
        assertFalse(IntencionEscuchaFrida.soloPideEscucha(desahogo))
        assertNull(consulta(desahogo))
        val rechazo = "Yo no quiero los contactos yo quiero que me escuches"
        assertTrue(IntencionEscuchaFrida.soloPideEscucha(rechazo))
        assertNull(consulta(rechazo))
        assertEquals(
            Tema.contactosEmergencia, consulta("¿A quién puedo avisarle si le pasa algo a mi mamá?")?.tema,
        )
    }

    @Test fun respondeAlTemaDelUltimoMensaje() {
        val texto = "Mañana tengo que ir por mis hijos a la escuela y no tengo dinero."
        val sugerencia = BorradorDiarioFrida(texto).sugerenciaLocal(texto)
        assertEquals("Lamento que te estés sintiendo así.", sugerencia.respuesta(texto))
        assertEquals(Detalle.quePesa, sugerencia.detalle)
        assertTrue(sugerencia.convieneSeguirEscuchando(texto))
    }

    // Consultas

    @Test fun interpretaConsultasEnEspanol() {
        assertEquals(
            ConsultaFrida(Tema.medicamentos, Periodo.hoy, false, false, false),
            consulta("¿QUÉ MEDICAMENTOS toma mi mamá hoy?"),
        )
        assertEquals(Tema.medicamentos, consulta("¿Qué toma mi mamá?")?.tema)
        assertEquals(
            ConsultaFrida(Tema.recordatorios, Periodo.manana, true, false, false),
            consulta("Recuérdame mis avisos de medicamentos pendientes de mañana"),
        )
        assertEquals(Tema.recordatorios, consulta("¿Qué tengo hoy?")?.tema)
        assertEquals(true, consulta("Llévame a Recordatorios")?.abrirPantalla)
        assertNull(consulta("Medicamentos y recordatorios"))
        assertNull(consulta("No quiero llamar a nadie"))
        assertNull(consulta("No me muestres los contactos de emergencia"))
        assertTrue(ConsultaFrida.pideCambios("Elimina un recordatorio"))
        assertTrue(ConsultaFrida.pideConsejoMedico("¿Qué medicamento le doy?"))
    }

    @Test fun reconoceAcentosCompuestosPorSeparado() {
        // «mamá» con la tilde como carácter aparte, como la envían algunos teclados.
        assertEquals(listOf("mi", "mama"), ConsultaFrida.palabras("mi mamá"))
        assertEquals(Accion.guardar, pedido("Frida, guárdalo.")?.accion)
    }

    @Test fun resuelveALaPersonaMencionada() {
        val mafer = familiar("Mafer", parentesco = Parentesco.hermana)
        val ana = familiar("Ana")
        val frase = "Dame los contactos de emergencia de Mafer"
        assertEquals(true, ConsultaFrida.contactosSolicitados(frase)?.mencionaPersona)
        assertEquals(listOf(mafer), ConsultaFrida.coincidencias(frase, listOf(ana, mafer)))

        val madre = familiar("María")
        val hermana = familiar("María", "Pérez", Parentesco.hermana)
        val personas = listOf(madre, hermana)
        assertEquals(listOf(madre), ConsultaFrida.coincidencias("Medicinas de mi mamá", personas))
        assertEquals(listOf(hermana), ConsultaFrida.coincidencias("Medicinas de Maria Perez", personas))
        assertEquals(personas, ConsultaFrida.coincidencias("Medicinas de María", personas))
        assertTrue(ConsultaFrida.mencionaFamiliar("Medicamentos de Ana"))
        assertTrue(ConsultaFrida.mencionaFamiliar("Ver contactos de emergencia de Ana"))
        assertFalse(ConsultaFrida.mencionaFamiliar("Ver contactos de emergencia"))
        assertFalse(ConsultaFrida.mencionaFamiliar("Recordatorios de hoy, por favor"))
        assertFalse(ConsultaFrida.mencionaFamiliar("Recordatorios de medicamentos"))
    }

    // Interpretación de un modelo

    @Test fun usaLaIntencionDelModelo() {
        val texto = "Oye Frida dime qué tengo agendado para el siguiente día"
        assertNull(consulta(texto))
        val resuelta = InterpretacionFrida.resolverConsulta(
            modelo("recordatorios", "mañana", pendientes = true), texto, contandoRelato = false,
        )
        assertEquals(ConsultaFrida(Tema.recordatorios, Periodo.manana, true, false, false), resuelta)

        val abrir = modelo("medicamentos", accion = "abrir", familiar = "Ana")!!
            .consulta("¿Puedes abrir lo que toma Ana?", contandoRelato = false)
        assertEquals(ConsultaFrida(Tema.medicamentos, Periodo.todos, false, true, true), abrir)
    }

    @Test fun priorizaLaPeticionDeContactosDuranteUnRelato() {
        val modelos = listOf(null, modelo("relato"), modelo("prepararDiario"), modelo("contactosEmergencia"))
        listOf(
            "Dame los contactos de emergencia de Mafer", "Contactos de emergencia de Mafer",
            "Necesito contactos de emergencia de Mafer",
            "Oye Frida, pásame los teléfonos de emergencia de Mafer",
            "A quién puedo avisarle si le pasa algo a mi mamá",
        ).forEach { texto ->
            modelos.forEach {
                assertEquals(texto, Tema.contactosEmergencia, InterpretacionFrida.resolverConsulta(it, texto, true)?.tema)
            }
        }
    }

    @Test fun noAbreContactosSiSoloSeMencionanOSeRechazan() = listOf(
        "Hoy revisé los contactos de emergencia de Mafer",
        "Los contactos de emergencia de Mafer no contestaron",
        "No me des los contactos de emergencia de Mafer",
        "No quiero los contactos de emergencia, solo escúchame",
        "Tengo que llamar a alguien de mi familia",
    ).forEach {
        assertNull(it, InterpretacionFrida.resolverConsulta(modelo("contactosEmergencia"), it, true))
        assertNull(it, InterpretacionFrida.resolverConsulta(null, it, false))
    }

    @Test fun orientacionDeCuidadoYRelatos() {
        val texto = "Cómo puedo ayudar a Mafer"
        val orientacion = modelo("orientacionCuidado")
        assertTrue(BorradorDiarioFrida.esConsultaExplicita(texto))
        assertTrue(InterpretacionFrida.pideOrientacionDeCuidado(null, texto))
        assertTrue(InterpretacionFrida.pideOrientacionDeCuidado(orientacion, "¿Qué opciones de apoyo tiene mi mamá?"))
        assertFalse(InterpretacionFrida.pideOrientacionDeCuidado(orientacion, "Me preocupa el cuidado de mi mamá."))
        assertNull(InterpretacionFrida.resolverConsulta(orientacion, texto, true))

        val deudas = "Frida, tengo muchas deudas por los medicamentos de mi mamá."
        listOf(modelo("relato"), modelo("medicamentos")).forEach {
            assertNull(InterpretacionFrida.resolverConsulta(it, deudas, false))
        }
    }

    @Test fun validaLosCodigosDelModelo() {
        assertNull(modelo("enviarDatos"))
        assertNull(modelo("recordatorios", "ayer")!!.consulta("¿Qué tengo agendado?", false))
        assertNull(modelo("medicamentos", accion = "eliminar")!!.consulta("¿Qué medicamentos toma Ana?", false))
        assertEquals(
            Periodo.hoy, InterpretacionFrida.resolverConsulta(null, "Mis recordatorios de hoy", false)?.periodo,
        )
        val nota = modelo("prepararDiario")!!
        assertTrue(nota.autorizaRevision("Hazme un resumen de lo que te conté"))
        assertFalse(nota.autorizaRevision("No hagas un resumen"))
        assertFalse(nota.autorizaRevision("Hoy escribí una nota en mi diario"))
        assertNull(
            InterpretacionFrida.resolverConsulta(modelo("consejoMedico"), "¿Puedo cambiar mis medicamentos?", false),
        )
    }

    @Test fun leeLaRespuestaDelModeloLocal() {
        // Como responde Gemini Nano: a veces usa un bloque de código y escribe null en los campos que no aplican.
        val respuesta = """```json
            {"intencion":"contarAlgo","periodo":"hoy","pendientes":false,"accion":"consultar","familiar":null,
            "categoria":"sueno","detalle":null,"tono":"dificil","tema":null,"enfoque":"reconocer"}
            ```"""
        val leida = RespuestaModeloFrida.interpretar(respuesta, null)!!
        assertEquals(InterpretacionFrida.Intencion.relato, leida.intencion)
        assertEquals(CategoriaNota.sueno, leida.orientacion.categoria)
        assertEquals(Tono.dificil, leida.orientacion.tono)
        assertNull(leida.orientacion.detalle)
        assertEquals(SugerenciaNotaFrida.Enfoque.normal, leida.orientacion.enfoque)

        listOf(
            "", "No puedo ayudarte", "}{", "{\"intencion\":", "{\"periodo\":\"hoy\"}", "{\"intencion\":\"animo\"}",
        ).forEach { assertNull(it, RespuestaModeloFrida.interpretar(it, null)) }
        val medica = RespuestaModeloFrida.interpretar("{\"intencion\":\"preguntaMedica\"}", null)
        assertEquals(InterpretacionFrida.Intencion.consejoMedico, medica?.intencion)
    }

    @Test fun elResumenSoloAceptaTurnosDeLaPersona() {
        val fragmentos = FragmentosRelatoFrida("Comió poco.\nEste…\nCaminó veinte minutos.")
        fun elegir(respuesta: String) = RespuestaModeloFrida.seleccion(respuesta, fragmentos)
        assertEquals(listOf(1, 3), elegir("Claro: {\"seleccion\":[1,3]}"))
        assertEquals(listOf(1, 3), elegir("{\"seleccion\":[\"Comió poco.\",\"Caminó veinte minutos.\"]}"))
        listOf("[9]", "[0]", "[\"Comió mucho.\"]", "[1,\"Tiene diabetes.\"]", "\"todos\"").forEach {
            assertNull(it, elegir("{\"seleccion\":$it}"))
        }
    }

    @Test fun elModeloNoRepiteDetallesYaDichos() {
        val relato = BorradorDiarioFrida("No ha comido bien esta semana.")
        val respuesta = """{"intencion":"contarAlgo","categoria":"alimentacion","detalle":"desdeCuando"}"""
        assertNull(RespuestaModeloFrida.interpretar(respuesta, relato)!!.orientacion.detalle)
        val instrucciones = RespuestaModeloFrida.instrucciones("Sí", relato)
        assertTrue("No ha comido bien esta semana." in instrucciones)
        assertTrue("desdeCuando" in instrucciones.substringAfter("## Detalles ya dichos"))
    }

    // Diario

    @Test fun entiendeUnDiaDificil() {
        val texto = "Ay Frida, hoy tuve un día muy difícil."
        assertTrue(BorradorDiarioFrida.esRelatoCotidiano(texto))
        assertTrue(BorradorDiarioFrida.esRelatoCotidiano("Me siento sola."))
        assertFalse(BorradorDiarioFrida.esRelatoCotidiano("¿Qué medicamentos tomo hoy?"))
        val borrador = BorradorDiarioFrida(texto)
        val sugerencia = borrador.sugerenciaLocal(texto)
        assertEquals(Tono.dificil, sugerencia.tono)
        assertEquals(Detalle.quePaso, borrador.elegirPregunta(sugerencia).second)
        assertNull(borrador.ofrecerResumen())
    }

    @Test fun ofreceElResumenUnaSolaVez() {
        val inicio = BorradorDiarioFrida("Hoy salí a caminar.")
        val (uno, primera) = inicio.elegirPregunta(inicio.sugerenciaLocal("Hoy salí a caminar."))
        assertEquals(Detalle.duracion, primera)
        val dos = uno.agregar("Duró 40 minutos.")!!
        val (tres, segunda) = dos.elegirPregunta(dos.sugerenciaLocal("Duró 40 minutos."))
        assertEquals(Detalle.lugar, segunda)
        assertNull(tres.ofrecerResumen())
        val oferta = tres.agregar("Fui al parque.")!!.ofrecerResumen()!!
        assertTrue(oferta.muestraOferta)
        val despues = oferta.descartarOferta().agregar("Vi a una amiga.")!!
        assertNull(despues.ofrecerResumen(alCerrar = true))
        assertFalse(despues.muestraOferta)
    }

    @Test fun reconoceElCierreYLosPedidos() {
        assertTrue(BorradorDiarioFrida.quiereCerrar("Eso es todo."))
        assertFalse(BorradorDiarioFrida.quiereCerrar("No recuerdo."))
        assertTrue(BorradorDiarioFrida.quiereOmitir("No, gracias."))
        assertTrue(BorradorDiarioFrida.esConsultaExplicita("Muéstrame los medicamentos"))
        assertFalse(BorradorDiarioFrida.esConsultaExplicita("Mi hija me acompañó a la cita."))
        listOf(
            "Guarda esto en mi diario.", "Frida, guárdalo.", "Puedes guardar esto en notas",
            "Qué lo guardes en notas", "Guarda lo que te acabo de decir de Ana y su antojo en notas",
            "Oye Frida, ¿podrías anotarlo en el diario?", "Sí, guárdalo, por favor",
        ).forEach {
            assertEquals(it, Accion.guardar, pedido(it)?.accion)
            assertNull(it, pedido(it)?.contenido)
        }
    }

    @Test fun separaElDatoNuevoDelPedido() {
        val dictado = pedido(
            "Y creo que debería de anotarlo que no ha estado comiendo bien puedes guardarlo en notas",
        )!!
        assertEquals(Accion.guardar, dictado.accion)
        assertEquals("no ha estado comiendo bien", dictado.contenido)
        assertEquals("puedes guardarlo en notas", dictado.referencia)
        assertEquals("No ha comido bien", pedido("No ha comido bien. ¿Puedes guardarlo en notas?")?.contenido)
        assertEquals("hoy salí a caminar.", pedido("Anota en el diario que hoy salí a caminar.")?.contenido)
        assertEquals("hoy salí a caminar.", pedido("Anota que hoy salí a caminar.")?.contenido)
        assertEquals(Accion.revisar, pedido("Hazme un resumen de lo que te conté")?.accion)
        listOf(
            "Hoy guardé una nota en mi diario.", "No quiero que lo guardes en notas",
            "No te estoy pidiendo que lo guardes en notas", "Mi hermana me dijo que lo guardes en notas",
            "Ana guarda sus citas en el diario", "No sé cómo guardar esto en notas", "Guarda mis medicamentos",
        ).forEach { assertNull(it, pedido(it)) }
    }

    @Test fun noPierdeElDatoAunqueSeNombreElDiario() {
        mapOf(
            "Anota en el diario de Rosa que hoy comió poco" to "hoy comió poco",
            "Anota en el diario de mi mamá que eso le dolió" to "eso le dolió",
            "Guarda en el diario de María José Hernández López que durmió bien" to "durmió bien",
            "Anota en el diario de Rosa: comió poco" to "comió poco",
            "Anota en el diario: comió a las 8:00" to "comió a las 8:00",
            "Hoy salí a caminar. Anota en el diario de Rosa que comió poco" to "Hoy salí a caminar\ncomió poco",
        ).forEach { (texto, esperado) ->
            assertEquals(texto, Accion.guardar, pedido(texto)?.accion)
            assertEquals(texto, esperado, pedido(texto)?.contenido)
        }
        // Se refieren al relato anterior: no traen un dato nuevo.
        listOf(
            "Guarda en el diario de Ana lo que te conté", "Guarda en el diario de Ana el resumen que hiciste",
            "Guarda esto en el diario de Ana a las 8:00",
        ).forEach {
            assertEquals(it, Accion.guardar, pedido(it)?.accion)
            assertNull(it, pedido(it)?.contenido)
        }
        assertEquals("No comió bien", pedido("No comió bien, guárdalo en la nota que hicimos")?.contenido)

        val rosa = familiar("Rosa")
        val ana = familiar("Ana")
        val ambas = listOf(ana, rosa)
        val paraRosa = pedido("Anota en el diario de Rosa que Ana le dio de comer")!!
        assertEquals(rosa, paraRosa.destinoUnico("Ana le dio de comer", ambas, ambas, false))
    }

    @Test fun guardarDirectoRequiereUnDiarioIdentificado() {
        val ana = familiar("Ana")
        val eli = familiar("Eli", "Gil", Parentesco.hermana)
        val ambas = listOf(ana, eli)
        val guardar = pedido("Puedes guardarlo en notas")!!
        assertEquals(ana, guardar.destinoUnico("Ana no ha comido bien", ambas, ambas, false))
        assertNull(guardar.destinoUnico("Ana y Eli salieron hoy", ambas, listOf(ana), false))
        assertNull(guardar.destinoUnico("Ana no ha comido bien", ambas, listOf(eli), false))
        val deSol = pedido("Guárdalo en el diario de Sol")!!
        assertNull(deSol.destinoUnico("Ana no ha comido bien", ambas, ambas, false))

        val titular = eli.copy(rol = RolAcceso.titular.valor)
        val personas = listOf(ana, titular)
        val propio = pedido("Guárdalo en mi diario")!!
        assertEquals(titular, propio.destinoUnico("Hoy salí a caminar", personas, personas, true))
        assertEquals(titular, guardar.destinoUnico("Hoy salí a caminar", personas, personas, true))
        assertNull(deSol.destinoUnico("Hoy salí a caminar", personas, personas, true))
    }

    @Test fun elResumenConservaTextoOrdenYContexto() {
        val borrador = BorradorDiarioFrida("Hoy salí a caminar.").agregar("Fui al parque.")!!
            .agregar("Qué más te iba a contar.")!!
        assertEquals("Hoy salí a caminar.\nFui al parque.", borrador.notaParaRevision(listOf(2, 1, 1)).texto)
        listOf(null, emptyList(), listOf(0, 4)).forEach {
            assertEquals(borrador.nota, borrador.notaParaRevision(it))
        }
        val relato = "Mi mamá no ha comido bien.\nDesde hace una semana.\nMe preocupa."
        assertEquals(relato, FragmentosRelatoFrida(relato).resumen(listOf(1, 3)))
        assertEquals(relato, FragmentosRelatoFrida(relato).resumen(listOf(2, 3)))
        val dependiente = "Mi hermana me acompañó.\nElla estaba contenta."
        assertEquals(dependiente, FragmentosRelatoFrida(dependiente).resumen(listOf(2)))
    }

    @Test fun separaElNombreDelAsistente() {
        val texto = "Frida tengo muchas deudas por los medicamentos de mi mamá. Hoy fue difícil y estoy triste."
        assertTrue(BorradorDiarioFrida.esRelatoCotidiano(texto))
        assertEquals(
            "Tengo muchas deudas por los medicamentos de mi mamá. Hoy fue difícil y estoy triste.",
            BorradorDiarioFrida(texto).notaParaRevision(listOf(1)).texto,
        )
        mapOf(
            "Frida, mi perrita, salió a caminar conmigo." to "Frida, mi perrita, salió a caminar conmigo.",
            "Frida salió a caminar." to "Frida salió a caminar.",
            "Ay, Frida, hoy estuve triste." to "Hoy estuve triste.",
            "Frida salí a caminar." to "Salí a caminar.",
        ).forEach { (original, esperado) -> assertEquals(esperado, FragmentosRelatoFrida.sinVocativo(original)) }
    }

    @Test fun daSeguimientoCuandoUnFamiliarComePoco() {
        val texto = "Últimamente no tiene antojo mi hermana, no ha comido bien y me preocupa."
        val sugerencia = SugerenciaNotaFrida("alimentacion", "hora", "dificil", emptySet())
        assertTrue(BorradorDiarioFrida.esRelatoCotidiano(texto))
        assertEquals("Entiendo que te preocupe cómo ha estado comiendo.", sugerencia.respuesta(texto))
        val (borrador, pregunta) = BorradorDiarioFrida(texto).elegirPregunta(sugerencia, texto)
        assertEquals(Detalle.desdeCuando, pregunta)
        assertEquals(CategoriaNota.alimentacion, borrador.nota.categoria)

        val conDuracion = "No ha comido bien desde hace una semana."
        assertEquals(
            Detalle.quePesa, BorradorDiarioFrida(conDuracion).elegirPregunta(sugerencia, conDuracion).second,
        )
    }

    @Test fun noRepitePreguntasNiRespuestas() {
        val mensajes = listOf(
            "No ha estado comiendo bien últimamente en esta última semana",
            "Realmente no se le antoja nada y sí me preocupa mucho",
            "Según yo desde la última semana lleva así, no sé si lleva más tiempo",
        )
        val orientacion = SugerenciaNotaFrida(
            "alimentacion", "desdeCuando", "dificil", emptySet(),
            temaEscucha = "alimentacion", enfoque = "reconocerDetalle",
        )
        var borrador = BorradorDiarioFrida(mensajes[0])
        mensajes.forEachIndexed { indice, mensaje ->
            if (indice > 0) borrador = borrador.agregar(mensaje)!!
            val (conPregunta, pregunta) = borrador.elegirPregunta(orientacion, mensaje, sugeridaPorModelo = true)
            assertNull(pregunta)
            val (siguiente, respuesta) = conPregunta.responder(orientacion, mensaje, null)
            assertTrue(respuesta.isNotEmpty())
            borrador = siguiente
        }
        assertTrue(Detalle.desdeCuando in borrador.detallesCubiertos)
        assertTrue(Detalle.quePesa in borrador.detallesCubiertos)
        assertTrue("última semana" in borrador.respuestasDadas.first())
        assertEquals(3, borrador.respuestasDadas.toSet().size)
    }

    @Test fun soloAceptaOpcionesPermitidas() {
        val fuera = SugerenciaNotaFrida("diagnóstico", "sugiere un tratamiento", "indicación", emptySet())
        assertNull(fuera.categoria)
        assertNull(fuera.detalle)
        assertEquals(Tono.neutral, fuera.tono)
        assertNull(SugerenciaNotaFrida("otro", "lugar", "neutral", setOf(Detalle.lugar)).detalle)
        val lleno = BorradorDiarioFrida("a".repeat(SolicitudNota.largoMaximo))
        assertNull(lleno.agregar("  "))
        assertNull(lleno.agregar("Un detalle más."))
    }
}
