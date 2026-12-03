package com.bushbeck.cruzcontigo.viewmodel

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.bushbeck.cruzcontigo.model.*
import com.bushbeck.cruzcontigo.service.*
import com.bushbeck.cruzcontigo.ui.pantallas.Ruta
import java.time.LocalDate
import java.util.UUID
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/** Conversación con Frida. Vive mientras el chat está abierto. */
class FridaChat(
    private val familiares: FamiliaresStore,
    private val familiarSeleccionado: UUID?,
    private val recibeCuidados: Boolean,
    private val alcance: CoroutineScope,
    private val abrir: (Ruta) -> Unit,
) {
    sealed interface Destino {
        val titulo: String

        class Pantalla(override val titulo: String, val ruta: Ruta) : Destino
        class Contactos(val persona: Familiar) : Destino {
            override val titulo = "Ver contactos de emergencia"
        }
    }

    class Mensaje(
        val texto: String,
        val delUsuario: Boolean = false,
        val destino: Destino? = null,
        val apoyo: ApoyoFrida? = null,
    )

    /** Nota lista para que la persona la revise antes de guardarla. */
    class Revision(val nota: SolicitudNota, val original: String, val persona: UUID?)

    var mensajes by mutableStateOf(
        listOf(
            Mensaje("¡Hola! Soy Frida. ¿Cómo estuvo tu día? Puedes contarme algo o preguntarme por medicamentos, recordatorios o contactos de emergencia."),
        ),
    )
        private set
    var opciones by mutableStateOf<List<Familiar>>(emptyList())
        private set
    var ocupada by mutableStateOf(false)
        private set
    var revision by mutableStateOf<Revision?>(null)
    var contactosDe by mutableStateOf<Familiar?>(null)

    private var relato by mutableStateOf<BorradorDiarioFrida?>(null)
    private var apoyoActivo by mutableStateOf<ApoyoFrida?>(null)
    private var esperaDecision = false
    private var escuchaSinApuro = false
    private var porResolver: ConsultaFrida? = null
    private var tarea: Job? = null

    val muestraAccionesDelRelato get() = !ocupada && apoyoActivo == null && relato?.muestraOferta == true

    val familiaresParaApoyo get() = familiares.familiares.filter { !it.esProfesional && it.accesoVigente }
    val diariosDisponibles get() = familiares.familiares.filter { it.puedeEscribirDiario && it.accesoVigente }

    private fun decir(texto: String, destino: Destino? = null, apoyo: ApoyoFrida? = null) {
        mensajes = mensajes + Mensaje(texto, destino = destino, apoyo = apoyo)
    }

    private fun olvidarConsulta() {
        porResolver = null
        opciones = emptyList()
    }

    /** Un mensaje de riesgo se atiende aunque haya otra consulta en curso. */
    fun puedeEnviar(texto: String) = texto.isNotBlank() && (!ocupada || ApoyoFrida.detectar(texto) != null)

    fun enviar(texto: String) {
        val apoyoDetectado = ApoyoFrida.detectar(texto)
        mensajes = mensajes + Mensaje(texto, delUsuario = true)
        val respondiaAOferta = esperaDecision
        esperaDecision = false
        val frase = ConsultaFrida.palabras(texto).joinToString(" ")

        if (apoyoDetectado != null) {
            cancelar()
            apoyoActivo = apoyoDetectado
            escuchaSinApuro = true
            relato = relato?.descartarOferta()
            olvidarConsulta()
            decir(apoyoDetectado.mensaje, apoyo = apoyoDetectado)
            return
        }
        apoyoActivo?.let {
            responderConApoyo(it, texto, frase)
            return
        }
        PedidoDiarioFrida.interpretar(texto)?.let {
            interpretar(texto, pedido = it)
            return
        }
        if (IntencionEscuchaFrida.pideEscucha(texto) || IntencionEscuchaFrida.rechazaContactos(texto)) {
            escuchaSinApuro = true
            relato = relato?.descartarOferta()
            olvidarConsulta()
            if (IntencionEscuchaFrida.soloPideEscucha(texto)) {
                decir("Claro. Tómate tu tiempo, te estoy escuchando.")
            } else {
                interpretar(texto, soloEscuchar = true)
            }
            return
        }
        if (ConsultaFrida.pideConsejoMedico(texto)) {
            responderConsejoMedico()
            return
        }
        if (frase in setOf("hola", "buenos dias", "buenas tardes", "buenas noches")) {
            decir("Hola. ¿Qué te gustaría contarme hoy?")
            return
        }
        val actual = relato
        if (actual != null) {
            if (respondiaAOferta && frase in setOf("si", "si por favor", "si gracias", "claro", "adelante")) {
                revisarRelato()
                return
            }
            if (BorradorDiarioFrida.quiereCerrar(texto)) {
                val conOferta = actual.ofrecerResumen(alCerrar = true)
                if (conOferta != null) ofrecerResumen(conOferta) else decir("Gracias por contármelo.")
                return
            }
            if (BorradorDiarioFrida.quiereOmitir(texto)) {
                if (respondiaAOferta || frase in setOf("no lo guardes", "no quiero guardarlo")) {
                    relato = actual.descartarOferta()
                }
                decir("Está bien. Si quieres seguir contándome, te leo.")
                return
            }
        }
        interpretar(texto)
    }

    private fun responderConApoyo(apoyo: ApoyoFrida, texto: String, frase: String) {
        val aSalvo = setOf("estoy a salvo", "ya estoy a salvo", "ya me estan atendiendo", "ya me estan ayudando")
        val consulta = ConsultaFrida.contactosSolicitados(texto)
        when {
            frase in aSalvo -> {
                apoyoActivo = null
                decir("Gracias por contármelo. Si quieres seguir hablando, te leo.")
            }
            consulta == null ->
                decir("Te leo. Si puedes, busca a alguien de confianza que pueda estar contigo.", apoyo = apoyo)
            consulta.mencionaPersona -> ejecutar {
                cargarFamiliaresSiHaceFalta()
                resolver(consulta, texto, esSeguimiento = false)
            }
            else -> mostrarContactosDeApoyo()
        }
    }

    fun mostrarContactosDeApoyo() {
        val disponibles = familiaresParaApoyo
        val preferida = if (recibeCuidados) disponibles.filter { it.esTitular }.singleOrNull()
        else disponibles.firstOrNull { it.id == familiarSeleccionado }
        val elegida = preferida ?: disponibles.singleOrNull()
        if (elegida != null) {
            contactosDe = elegida
        } else if (disponibles.isNotEmpty()) {
            val consulta = ConsultaFrida(
                ConsultaFrida.Tema.contactosEmergencia, ConsultaFrida.Periodo.todos,
                pendientes = false, abrirPantalla = false, mencionaPersona = false,
            )
            pedirFamiliar(consulta, disponibles, "¿De quién quieres ver los contactos?")
        }
    }

    private fun interpretar(texto: String, soloEscuchar: Boolean = false, pedido: PedidoDiarioFrida? = null) {
        val previo = relato
        ejecutar {
            val modelo = FridaDiario.interpretar(texto, previo)
            if (pedido != null) {
                atenderPedidoDiario(pedido, modelo?.orientacion)
                return@ejecutar
            }
            if (soloEscuchar) {
                registrarRelato(texto, modelo?.orientacion)
                return@ejecutar
            }
            val nueva = InterpretacionFrida.resolverConsulta(modelo, texto, contandoRelato = previo != null)
            if (nueva?.tema == ConsultaFrida.Tema.contactosEmergencia) {
                relato = relato?.descartarOferta()
                olvidarConsulta()
                cargarFamiliaresSiHaceFalta()
                resolver(nueva, texto, esSeguimiento = false)
                return@ejecutar
            }
            if (InterpretacionFrida.pideOrientacionDeCuidado(modelo, texto)) {
                responderOrientacionDeCuidado(texto)
                return@ejecutar
            }
            val cotidiano = BorradorDiarioFrida.esRelatoCotidiano(texto)
            if (modelo?.intencion == InterpretacionFrida.Intencion.consejoMedico && !cotidiano) {
                responderConsejoMedico()
                return@ejecutar
            }
            if (modelo?.autorizaRevision(texto) == true) {
                if (previo != null) prepararNota(previo) else decir("Cuéntame qué quieres anotar en el diario.")
                return@ejecutar
            }

            val esRelato = cotidiano || modelo?.intencion == InterpretacionFrida.Intencion.relato
            if (!esRelato && ConsultaFrida.pideCambios(texto) && nueva?.abrirPantalla != true) {
                decir("Puedes hacer cambios desde las pantallas de medicamentos y recordatorios.")
                return@ejecutar
            }
            val nombraOpcion = !cotidiano && ConsultaFrida.coincidencias(texto, opciones).isNotEmpty()
            val consulta = nueva ?: porResolver.takeIf { !esRelato || nombraOpcion }
            if (nueva != null) olvidarConsulta()
            if (consulta != null) {
                cargarFamiliaresSiHaceFalta()
                resolver(consulta, texto, esSeguimiento = nueva == null)
                return@ejecutar
            }

            olvidarConsulta()
            if (esRelato || (previo != null && !BorradorDiarioFrida.esConsultaExplicita(texto))) {
                registrarRelato(texto, modelo?.orientacion)
            } else {
                decir("Puedes contarme algo de tu día o pedirme medicamentos, recordatorios o contactos de emergencia.")
            }
        }
    }

    private suspend fun cargarFamiliaresSiHaceFalta() {
        val estado = familiares.estado
        if (estado == Estado.Inicial || (familiares.familiares.isEmpty() && estado != Estado.Listo)) {
            familiares.cargar()
        }
    }

    private suspend fun responderOrientacionDeCuidado(texto: String) {
        relato = relato?.descartarOferta()
        olvidarConsulta()
        cargarFamiliaresSiHaceFalta()
        val persona = ConsultaFrida.coincidencias(texto, familiares.familiares).singleOrNull()
        val aQuien = persona?.let { " a ${it.nombre}" }.orEmpty()
        decir(
            "¿Qué necesitas para ayudar$aQuien? Puedo orientarte hacia los contactos de emergencia, los recordatorios o los medicamentos registrados.",
            persona?.takeIf { p -> familiaresParaApoyo.any { it.id == p.id } }?.let(Destino::Contactos),
        )
    }

    private fun responderConsejoMedico() = decir(
        "Puedo mostrar los medicamentos registrados. Para indicaciones o cambios de dosis, consulta al equipo de salud.",
    )

    // Diario

    fun revisarRelato() {
        val actual = relato ?: return
        if (apoyoActivo == null) ejecutar { prepararNota(actual) }
    }

    fun descartarRelato() {
        relato = null
        escuchaSinApuro = false
        esperaDecision = false
        decir("Está bien. Podemos hablar de otra cosa.")
    }

    private suspend fun atenderPedidoDiario(pedido: PedidoDiarioFrida, orientacion: SugerenciaNotaFrida?) {
        var actualizado = relato
        pedido.contenido?.let { contenido ->
            if (contenido.length > SolicitudNota.largoMaximo) {
                decir("La nota admite hasta ${SolicitudNota.largoMaximo} caracteres.")
                return
            }
            val anterior = actualizado
            val siguiente = if (anterior == null) BorradorDiarioFrida(contenido) else anterior.agregar(contenido)
            if (siguiente == null) {
                decir("Ese detalle rebasa el límite de la nota. Puedes revisar el borrador desde aquí.")
                relato = anterior?.ofrecerResumen(alCerrar = true) ?: anterior
                return
            }
            val sugerencia = orientacion ?: siguiente.sugerenciaLocal(contenido)
            actualizado = siguiente.actualizarCategoria(sugerencia, contenido)
        }
        val listo = actualizado
        if (listo == null) {
            decir("Cuéntame qué quieres anotar en el diario.")
            return
        }
        olvidarConsulta()
        relato = listo
        prepararNota(listo, pedido)
    }

    private suspend fun prepararNota(borrador: BorradorDiarioFrida, pedido: PedidoDiarioFrida? = null) {
        if (familiares.familiares.isEmpty()) familiares.cargar()
        val seleccion = FridaDiario.seleccionarResumen(borrador.fragmentos)
        val nota = borrador.notaParaRevision(seleccion)
        val destino =
            pedido?.destinoUnico(borrador.nota.texto, familiares.familiares, diariosDisponibles, recibeCuidados)
        val pideGuardar = pedido?.accion == PedidoDiarioFrida.Accion.guardar
        if (pideGuardar && destino != null && nota.esValida) {
            intentar { RemoteDiarioRepository.guardar(nota, null, destino.id) }
                .onSuccess { confirmarNotaGuardada(destino) }
                .onFailure { decir("No pude guardar la nota. El borrador sigue aquí. ${it.mensaje}") }
            return
        }
        revision = Revision(
            nota, borrador.fragmentos.resumen(null), destino?.id ?: if (pideGuardar) null else diarioInicial(),
        )
    }

    fun confirmarNotaGuardada(persona: Familiar) {
        relato = null
        escuchaSinApuro = apoyoActivo != null
        esperaDecision = false
        decir(
            "Guardé la nota en el diario de ${persona.nombreCompleto}.",
            Destino.Pantalla("Abrir diario", Ruta.modulo(Modulo.diario, persona.id)),
        )
    }

    private fun diarioInicial(): UUID? {
        val diarios = diariosDisponibles
        if (recibeCuidados) return diarios.filter { it.esTitular }.singleOrNull()?.id
        return (diarios.firstOrNull { it.id == familiarSeleccionado } ?: diarios.singleOrNull())?.id
    }

    private suspend fun registrarRelato(texto: String, orientacion: SugerenciaNotaFrida?) {
        if (texto.length > SolicitudNota.largoMaximo) {
            decir("Cuéntame una parte a la vez. Una nota del diario admite hasta ${SolicitudNota.largoMaximo} caracteres.")
            return
        }
        val previo = relato
        val conTexto = if (previo == null) BorradorDiarioFrida(texto) else previo.agregar(texto)
        if (conTexto == null) {
            decir("Este mensaje es largo para una sola nota. Te leo si quieres seguir platicando.")
            if (!escuchaSinApuro) relato = previo?.ofrecerResumen(alCerrar = true) ?: previo
            return
        }
        val delModelo = orientacion?.takeIf { it.esRelato }
        val sugerencia = delModelo ?: conTexto.sugerenciaLocal(texto)
        val actualizado = conTexto.actualizarCategoria(sugerencia, texto)
        if (!escuchaSinApuro && !sugerencia.convieneSeguirEscuchando(texto)) {
            actualizado.ofrecerResumen()?.let {
                ofrecerResumen(it)
                return
            }
        }
        val (conPregunta, pregunta) = if (escuchaSinApuro) actualizado to null
        else actualizado.elegirPregunta(sugerencia, texto, sugeridaPorModelo = delModelo != null)
        val (final, guia) = conPregunta.responder(sugerencia, texto, pregunta)
        relato = final
        val historial = mensajes.dropLast(1).takeLast(8).map {
            FridaServidor.Turno(deFrida = !it.delUsuario, texto = it.texto.take(600))
        }
        val redactada = intentar {
            FridaServidor.redactar(texto, historial, sugerencia, pregunta, guia, recibeCuidados)
        }.getOrNull()
        val respuesta = redactada ?: guia
        if (respuesta.isNotEmpty()) decir(respuesta)
    }

    private fun ofrecerResumen(conOferta: BorradorDiarioFrida) {
        relato = conOferta
        esperaDecision = true
        decir("¿Quieres que prepare un resumen de lo que me contaste para tu diario?")
    }

    // Consultas

    private suspend fun resolver(consulta: ConsultaFrida, texto: String, esSeguimiento: Boolean) {
        val personas = familiares.familiares
        val coincidencias = ConsultaFrida.coincidencias(texto, personas)
        val menciona = esSeguimiento || consulta.mencionaPersona || ConsultaFrida.mencionaFamiliar(texto)
        val sugerida = personas.firstOrNull { it.id == familiarSeleccionado } ?: personas.singleOrNull()
        val estado = familiares.estado
        when {
            coincidencias.size == 1 -> consultar(consulta, coincidencias[0])
            coincidencias.size > 1 ->
                pedirFamiliar(consulta, coincidencias, "¿A cuál de estas personas te refieres?")
            !menciona && !consulta.requiereFamiliar -> consultar(consulta, null)
            !menciona && sugerida != null -> consultar(consulta, sugerida)
            personas.isEmpty() && estado is Estado.Error ->
                decir("No pude cargar a tus familiares. ${estado.mensaje}")
            personas.isEmpty() -> decir(
                "Agrega a la persona que cuidas para consultar sus datos.",
                Destino.Pantalla("Agregar persona", Ruta.AgregarFamiliar),
            )
            menciona ->
                pedirFamiliar(consulta, personas, "No encontré ese nombre. ¿De quién quieres ver la información?")
            else -> pedirFamiliar(consulta, personas, "¿De quién quieres ver la información?")
        }
    }

    private fun pedirFamiliar(consulta: ConsultaFrida, personas: List<Familiar>, pregunta: String) {
        porResolver = consulta
        opciones = personas
        decir(pregunta)
    }

    fun elegir(familiar: Familiar) {
        val consulta = porResolver ?: return
        if (ocupada) return
        mensajes = mensajes + Mensaje(familiar.nombreCompleto, delUsuario = true)
        ejecutar { consultar(consulta, familiar) }
    }

    private suspend fun consultar(consulta: ConsultaFrida, persona: Familiar?) {
        olvidarConsulta()
        val destino = when (consulta.tema) {
            ConsultaFrida.Tema.contactosEmergencia -> {
                if (persona == null) return
                if (persona.esProfesional) {
                    decir("Tu tipo de acceso permite consultar la ficha médica de esta persona.")
                } else {
                    decir(
                        "Aquí puedes ver los contactos de emergencia de ${persona.nombreCompleto}.",
                        Destino.Contactos(persona),
                    )
                }
                return
            }
            ConsultaFrida.Tema.medicamentos -> Destino.Pantalla(
                "Abrir Medicamentos", Ruta.modulo(Modulo.medicamentos, (persona ?: return).id),
            )
            ConsultaFrida.Tema.recordatorios ->
                Destino.Pantalla("Abrir Recordatorios", Ruta.modulo(Modulo.recordatorios, persona?.id))
        }
        if (consulta.abrirPantalla) {
            abrir(destino.ruta)
            return
        }
        intentar {
            if (consulta.tema == ConsultaFrida.Tema.medicamentos && persona != null) {
                resumenMedicamentos(consulta, persona)
            } else {
                resumenRecordatorios(consulta, persona)
            }
        }
            .onSuccess { decir(it, destino) }
            .onFailure { decir("No pude cargar la consulta. ${it.mensaje}", destino) }
    }

    private suspend fun resumenMedicamentos(consulta: ConsultaFrida, persona: Familiar): String {
        val dia = when (consulta.periodo) {
            ConsultaFrida.Periodo.hoy -> LocalDate.now()
            ConsultaFrida.Periodo.manana -> LocalDate.now().plusDays(1)
            else -> null
        }?.let(MedicationDay::string)
        val visibles = MedicationService.listar(persona.id).filter { medicamento ->
            dia == null || (medicamento.startDate <= dia && (medicamento.endDate?.let { it >= dia } ?: true))
        }
        if (visibles.isEmpty()) {
            return "No encontré medicamentos registrados para ${persona.nombreCompleto} en esa consulta."
        }
        return resumen("Medicamentos registrados de ${persona.nombreCompleto}:", visibles.map {
            "${it.name} — ${listOfNotNull(it.doseLabel, it.frequency).joinToString(" · ")}"
        })
    }

    private suspend fun resumenRecordatorios(consulta: ConsultaFrida, persona: Familiar?): String {
        val visibles = ResumenRecordatoriosFrida.filtrar(
            RecordatoriosService.listar(), consulta.periodo, consulta.pendientes, persona?.id,
        )
        val nombre = persona?.let { " de ${it.nombreCompleto}" }.orEmpty()
        if (visibles.isEmpty()) return "No encontré recordatorios$nombre para esa consulta."
        return resumen("Recordatorios$nombre:", visibles.map { recordatorio ->
            val de = if (persona != null) null else familiares.buscar(recordatorio.familiarID)?.nombreCompleto
            listOfNotNull(
                "${recordatorio.titulo} — ${recordatorio.fecha.fechaCorta}", de,
                "Completado".takeIf { recordatorio.completado },
            ).joinToString(" · ")
        })
    }

    private fun resumen(encabezado: String, filas: List<String>): String {
        val limite = 5
        val resto = if (filas.size > limite) "\nHay ${filas.size - limite} más en esta consulta." else ""
        return "$encabezado\n" + filas.take(limite).joinToString("\n") { "• $it" } + resto
    }

    fun abrirDestino(destino: Destino) = when (destino) {
        is Destino.Pantalla -> abrir(destino.ruta)
        is Destino.Contactos -> contactosDe = destino.persona
    }

    private fun ejecutar(operacion: suspend () -> Unit) {
        tarea?.cancel()
        ocupada = true
        lateinit var propia: Job
        propia = alcance.launch(start = CoroutineStart.LAZY) {
            try {
                operacion()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                decir("No pude cargar la consulta. ${e.mensaje}")
            } finally {
                // Una tarea cancelada no debe marcar como libre a la que la reemplazó.
                if (tarea === propia) {
                    tarea = null
                    ocupada = false
                }
            }
        }
        tarea = propia
        propia.start()
    }

    private fun cancelar() {
        tarea?.cancel()
        tarea = null
        ocupada = false
    }
}
