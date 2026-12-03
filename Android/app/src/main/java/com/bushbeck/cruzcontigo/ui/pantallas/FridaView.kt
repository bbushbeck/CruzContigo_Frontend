package com.bushbeck.cruzcontigo.ui.pantallas

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.bushbeck.cruzcontigo.R
import com.bushbeck.cruzcontigo.model.*
import com.bushbeck.cruzcontigo.service.*
import com.bushbeck.cruzcontigo.ui.componentes.*
import com.bushbeck.cruzcontigo.ui.tema.Preferencias
import com.bushbeck.cruzcontigo.ui.tema.Tema
import com.bushbeck.cruzcontigo.ui.tema.Tipo
import com.bushbeck.cruzcontigo.viewmodel.FridaChat
import com.bushbeck.cruzcontigo.viewmodel.SolicitudesDeFrida
import java.time.Instant
import java.util.UUID
import kotlinx.coroutines.launch

@Composable
fun FridaView(
    familiarSeleccionado: UUID?,
    solicitud: SolicitudesDeFrida.Solicitud?,
    alTomarSolicitud: () -> Unit,
    cerrar: () -> Unit,
    abrir: (Ruta) -> Unit,
) {
    val familiares = LocalFamiliares.current
    val contexto = LocalContext.current
    val alcance = rememberCoroutineScope()
    val abrirActual by rememberUpdatedState(abrir)
    val chat = remember {
        FridaChat(familiares, familiarSeleccionado, Preferencias.recibeCuidados, alcance) { abrirActual(it) }
    }
    val dictado = remember { DictadoFrida(contexto.applicationContext) }
    var borrador by remember { mutableStateOf("") }

    DisposableEffect(Unit) { onDispose { dictado.cancelar() } }
    LaunchedEffect(Unit) { GeminiNanoFrida.preparar() }
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) { dictado.cancelar() }
    LaunchedEffect(dictado.transcripcion) {
        if (dictado.transcripcion.isNotEmpty()) borrador = dictado.transcripcion
    }
    val libre = !chat.ocupada && dictado.estado == DictadoFrida.Estado.listo &&
        chat.revision == null && chat.contactosDe == null
    LaunchedEffect(solicitud, libre) {
        val pregunta = solicitud?.pregunta
        if (pregunta != null && libre) {
            alTomarSolicitud()
            chat.enviar(pregunta)
        }
    }

    HojaCompleta(cerrar) {
        BarraHoja("Frida", "Cerrar", alCancelar = cerrar)
        AvisoModelo()
        Conversacion(chat, Modifier.weight(1f))
        Entrada(chat, dictado, borrador) { borrador = it }

        chat.contactosDe?.let { persona ->
            ContactosEmergenciaView(persona.id, persona.nombre, puedeEditar = false) { chat.contactosDe = null }
        }
        chat.revision?.let { revision ->
            RevisarNotaView(revision, chat.diariosDisponibles, { chat.revision = null }, chat::confirmarNotaGuardada)
        }
    }
}

/** Ofrece descargar el modelo. Frida también funciona sin él. */
@Composable
private fun AvisoModelo() {
    val estado = GeminiNanoFrida.estado
    val texto = when (estado) {
        is GeminiNanoFrida.Estado.Descargable ->
            "Este teléfono puede usar IA para que Frida te entienda mejor, sin enviar tus mensajes a internet. Usa Wi-Fi: la descarga puede ser grande."
        is GeminiNanoFrida.Estado.Descargando -> listOfNotNull(
            "Descargando la IA de Frida…", estado.megas?.let { "$it MB" },
            "Puedes seguir platicando.",
        ).joinToString(" ")
        is GeminiNanoFrida.Estado.Fallo -> "No se pudo descargar la IA. Puedes seguir usando a Frida."
        else -> return
    }
    Column(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp).tenue().padding(12.dp),
        Arrangement.spacedBy(4.dp),
    ) {
        Etiqueta(texto, Iconos.Sugerir, Tipo.nota, colorIcono = Tema.colores.marca)
        if (estado !is GeminiNanoFrida.Estado.Descargando) {
            BotonTexto(
                if (estado is GeminiNanoFrida.Estado.Fallo) "Reintentar" else "Descargar IA",
                accion = GeminiNanoFrida::descargar,
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Conversacion(chat: FridaChat, modifier: Modifier) {
    val desplazamiento = rememberScrollState()
    // Baja al final cuando el contenido crece: mensajes nuevos, opciones o el teclado.
    LaunchedEffect(chat.mensajes.size, desplazamiento.maxValue) {
        if (Tema.sinMovimiento) desplazamiento.scrollTo(desplazamiento.maxValue)
        else desplazamiento.animateScrollTo(desplazamiento.maxValue)
    }
    Column(modifier.fillMaxWidth().verticalScroll(desplazamiento).padding(16.dp), Arrangement.spacedBy(16.dp)) {
        chat.mensajes.forEachIndexed { indice, mensaje ->
            Burbuja(chat, mensaje, ultimo = indice == chat.mensajes.lastIndex)
        }
        chat.opciones.forEach { familiar ->
            BotonChat(familiar.nombreCompleto, habilitado = !chat.ocupada) { chat.elegir(familiar) }
        }
        if (chat.ocupada) {
            Cargando("Preparando la consulta…")
        } else if (chat.muestraAccionesDelRelato) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                BotonChat("Revisar resumen", Iconos.Nota, destacado = true, accion = chat::revisarRelato)
                BotonChat("Descartar borrador", accion = chat::descartarRelato)
            }
        }
    }
}

@Composable
private fun BotonChat(
    titulo: String, icono: ImageVector? = null, destacado: Boolean = false,
    habilitado: Boolean = true, accion: () -> Unit,
) {
    val fondo = if (destacado) Tema.colores.rojoSolido else Tema.colores.tintaSuave
    val color = if (destacado) Color.White else Tema.colores.marca
    BotonTexto(
        titulo, Modifier.clip(RoundedCornerShape(12.dp)).background(fondo).padding(horizontal = 10.dp),
        Tipo.subtitulo, FontWeight.SemiBold, color, icono, habilitado, accion = accion,
    )
}

@Composable
private fun Burbuja(chat: FridaChat, mensaje: FridaChat.Mensaje, ultimo: Boolean) {
    val propio = mensaje.delUsuario
    Box(Modifier.fillMaxWidth(), if (propio) Alignment.CenterEnd else Alignment.CenterStart) {
        Column(
            Modifier
                .widthIn(max = 520.dp)
                .clip(RoundedCornerShape(18.dp))
                .background(if (propio) Tema.colores.rellenoSuave else Tema.colores.tintaSuave)
                .padding(14.dp),
            Arrangement.spacedBy(8.dp),
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                if (!propio) Image(painterResource(R.drawable.frida_avatar), null, Modifier.size(28.dp))
                Texto(
                    if (propio) "Tú" else "Frida", Tipo.pie, peso = FontWeight.SemiBold,
                    color = if (propio) Tema.colores.textoSuave else Tema.colores.marca,
                )
            }
            SelectionContainer {
                // TalkBack lee en voz alta la respuesta más reciente de Frida.
                val anuncio = if (ultimo && !propio) Modifier.semantics { liveRegion = LiveRegionMode.Polite } else Modifier
                Texto(mensaje.texto, modifier = anuncio)
            }
            mensaje.apoyo?.let { OpcionesDeApoyo(chat, it) }
            mensaje.destino?.let { BotonChat(it.titulo, Iconos.Flecha) { chat.abrirDestino(it) } }
        }
    }
}

/** Abre el marcador con el número escrito; nunca inicia una llamada por su cuenta. */
@Composable
private fun OpcionesDeApoyo(chat: FridaChat, apoyo: ApoyoFrida) {
    val contexto = LocalContext.current
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        BotonChat("Llamar al 911 · México", Iconos.Telefono, destacado = true) { contexto.marcar("911") }
        if (apoyo == ApoyoFrida.hacerseDano) {
            BotonChat("Línea de la Vida · 800 911 2000", Iconos.Telefono) { contexto.marcar("8009112000") }
        }
        if (chat.familiaresParaApoyo.isNotEmpty()) {
            BotonChat("Ver contactos de emergencia", Iconos.PersonaCirculo, accion = chat::mostrarContactosDeApoyo)
        }
    }
}

@Composable
private fun Entrada(chat: FridaChat, dictado: DictadoFrida, borrador: String, cambiar: (String) -> Unit) {
    val enfoque = LocalFocusManager.current
    val escuchando = dictado.estado == DictadoFrida.Estado.escuchando
    val listo = dictado.estado == DictadoFrida.Estado.listo
    val dictar = rememberPermisoMicrofono { concedido ->
        if (concedido) dictado.iniciar() else dictado.sinPermiso()
    }
    val aviso = dictado.mensaje ?: when (dictado.estado) {
        DictadoFrida.Estado.escuchando -> "Escuchando… Toca el micrófono para terminar."
        DictadoFrida.Estado.terminando -> "Terminando el dictado…"
        DictadoFrida.Estado.listo -> null
    }

    Separador()
    Column(Modifier.padding(horizontal = 8.dp, vertical = 8.dp), Arrangement.spacedBy(4.dp)) {
        if (aviso != null) {
            Texto(
                aviso, Tipo.nota,
                Modifier.padding(horizontal = 8.dp).semantics { liveRegion = LiveRegionMode.Polite },
                color = if (escuchando) Tema.colores.marca else Tema.colores.textoSuave,
            )
        }
        Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(4.dp), Alignment.Bottom) {
            BotonIcono(
                if (escuchando) Iconos.Detener else Iconos.Microfono,
                if (escuchando) "Terminar dictado" else "Dictar consulta",
                habilitado = !chat.ocupada && (listo || escuchando),
            ) {
                if (escuchando) {
                    dictado.terminar()
                } else {
                    enfoque.clearFocus()
                    dictar()
                }
            }
            CampoSimple(
                borrador, cambiar, "Escribe o dicta un mensaje",
                Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(12.dp))
                    .background(Tema.colores.rellenoSuave)
                    .heightIn(min = 48.dp)
                    .padding(horizontal = 12.dp, vertical = 13.dp),
                lineas = 1..4, habilitado = listo,
            )
            BotonIcono(
                Iconos.Enviar, "Enviar mensaje", tamano = 34.dp, habilitado = listo && chat.puedeEnviar(borrador),
            ) {
                val texto = borrador.trim()
                cambiar("")
                chat.enviar(texto)
            }
        }
    }
}

@Composable
private fun RevisarNotaView(
    revision: FridaChat.Revision, personas: List<Familiar>, cerrar: () -> Unit, alGuardar: (Familiar) -> Unit,
) {
    val alcance = rememberCoroutineScope()
    var nota by remember { mutableStateOf(revision.nota) }
    var personaID by remember { mutableStateOf(revision.persona) }
    var verOriginal by remember { mutableStateOf(false) }
    var guardando by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    val persona = personas.firstOrNull { it.id == personaID }

    HojaCompleta({ if (!guardando) cerrar() }, agrupada = true) {
        BarraHoja(
            "Revisar nota", "Volver", "Guardar", puedeCancelar = !guardando,
            puedeConfirmar = nota.esValida && persona != null && !guardando, alCancelar = cerrar,
            alConfirmar = {
                if (persona != null) {
                    alcance.launch {
                        guardando = true
                        intentar { RemoteDiarioRepository.guardar(nota, null, persona.id) }
                            .onSuccess {
                                alGuardar(persona)
                                cerrar()
                            }
                            .onFailure { error = it.mensaje }
                        guardando = false
                    }
                }
            },
        )
        Column(Modifier.verticalScroll(rememberScrollState()).padding(16.dp), Arrangement.spacedBy(24.dp)) {
            SeccionForm(
                "Diario", persona?.let { "La red de cuidado de ${it.nombreCompleto} podrá leer esta nota." },
            ) {
                if (personas.isEmpty()) {
                    FilaForm(ultima = true) { Texto("Esta cuenta no tiene un diario donde pueda escribir.") }
                } else {
                    SelectorForm(
                        "Persona", personas.map { it.id to it.nombreCompleto }, persona?.id, ultima = true,
                        habilitado = !guardando, sinElegir = "Elige a una persona",
                    ) { personaID = it }
                }
            }
            SeccionForm("Nota") {
                SelectorForm(
                    "Tema", CategoriaNota.entries.map { it to it.titulo }, nota.categoria, habilitado = !guardando,
                ) { nota = nota.copy(categoria = it) }
                FilaForm {
                    SelectorFechaHora("Cuándo", nota.fecha, maximo = Instant.now(), habilitado = !guardando) {
                        nota = nota.copy(fecha = it)
                    }
                }
                CampoForm(
                    "Texto de la nota", nota.texto, ultima = true, lineas = 5..14, habilitado = !guardando,
                ) { nota = nota.copy(texto = it) }
            }
            MensajeError(nota.errores.firstOrNull())
            if (nota.texto != revision.original) {
                SeccionForm {
                    FilaAccion(
                        if (verOriginal) "Ocultar relato original" else "Ver relato original",
                        if (verOriginal) Iconos.Plegar else Iconos.Bajar, ultima = !verOriginal,
                    ) { verOriginal = !verOriginal }
                    if (verOriginal) FilaForm(ultima = true) { Texto(revision.original) }
                }
            }
        }
        DialogoAviso("No se pudo guardar", error) { error = null }
    }
}
