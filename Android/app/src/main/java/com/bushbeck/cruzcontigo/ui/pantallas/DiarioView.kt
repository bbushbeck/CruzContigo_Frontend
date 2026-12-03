package com.bushbeck.cruzcontigo.ui.pantallas

import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.bushbeck.cruzcontigo.model.*
import com.bushbeck.cruzcontigo.ui.componentes.*
import com.bushbeck.cruzcontigo.ui.tema.Tema
import com.bushbeck.cruzcontigo.ui.tema.Tipo
import com.bushbeck.cruzcontigo.viewmodel.DiarioViewModel
import com.bushbeck.cruzcontigo.viewmodel.Estado
import java.time.Instant
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.UUID
import kotlinx.coroutines.launch

@Composable
fun DiarioView(familiarID: UUID, regresar: () -> Unit) {
    val familiar = LocalFamiliares.current.buscar(familiarID)
    val alcance = rememberCoroutineScope()
    val modelo = viewModel { DiarioViewModel(familiarID) }
    var edicion by remember { mutableStateOf<Edicion<NotaDiario>?>(null) }
    var porEliminar by remember { mutableStateOf<NotaDiario?>(null) }
    LaunchedEffect(modelo.filtro) { modelo.cargar() }

    PantallaConRegreso(regresar) {
        Desplazable(Modifier.weight(1f), actualizar = modelo::cargar) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Titulo("Diario de cuidado")
                TextoSuave(
                    familiar?.let { "Cómo está ${it.nombre} día a día. Lo ve toda su red de cuidado." }
                        ?: "Cómo está día a día.",
                )
            }
            if (familiar?.puedeEscribirDiario == true) BotonPrincipal("Escribir nota") { edicion = Edicion(null) }
            // Tocar el tema elegido quita el filtro.
            ChipSelector(CategoriaNota.entries, modelo.filtro, { it.titulo }, { it.icono }) {
                modelo.filtro = if (modelo.filtro == it) null else it
            }
            val estado = modelo.estado
            when {
                estado is Estado.Error -> EstadoErrorView(estado.mensaje) { alcance.launch { modelo.cargar() } }
                estado != Estado.Listo -> Cargando("Cargando notas…")
                modelo.notas.isEmpty() -> TextoSuave(
                    if (modelo.filtro == null) "Aún no hay notas. Anota cómo comió, durmió o se sintió hoy."
                    else "No hay notas de este tema.",
                    Tipo.subtitulo,
                )
                else -> {
                    modelo.porDia.forEach { (dia, notas) ->
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Titulo(tituloDia(dia), Tipo.encabezado, peso = FontWeight.SemiBold)
                            notas.forEach { nota ->
                                TarjetaNota(nota, { edicion = Edicion(nota) }) { porEliminar = nota }
                            }
                        }
                    }
                    if (modelo.hayMas) {
                        BotonTexto("Ver notas anteriores", Modifier.fillMaxWidth()) {
                            alcance.launch { modelo.cargarMas() }
                        }
                    }
                }
            }
        }
    }

    edicion?.let { actual ->
        EditarNotaView(actual.valor, familiar?.nombre.orEmpty(), { edicion = null }) {
            modelo.guardar(it, actual.valor?.id)
        }
    }
    porEliminar?.let { nota ->
        DialogoConfirmar(
            "¿Borrar esta nota?", "Nadie de la red podrá verla.", "Borrar nota", "Volver", { porEliminar = null },
        ) { alcance.launch { modelo.eliminar(nota) } }
    }
    DialogoAviso("No se pudo completar", modelo.error) { modelo.error = null }
}

private fun tituloDia(dia: LocalDate): String = when (dia) {
    LocalDate.now() -> "Hoy"
    LocalDate.now().minusDays(1) -> "Ayer"
    else -> dia.format(DateTimeFormatter.ofPattern("EEEE, d 'de' MMMM", esMX)).replaceFirstChar { it.uppercase(esMX) }
}

@Composable
private fun TarjetaNota(nota: NotaDiario, editar: () -> Unit, borrar: () -> Unit) {
    Column(Modifier.fillMaxWidth().tarjeta(18.dp).padding(16.dp), Arrangement.spacedBy(8.dp)) {
        Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(8.dp), Alignment.CenterVertically) {
            Etiqueta(
                nota.categoria.titulo, nota.categoria.icono, Tipo.subtitulo, Modifier.weight(1f), FontWeight.Bold,
                if (nota.categoria == CategoriaNota.incidencia) Tema.colores.marca else Tema.colores.texto,
            )
            TextoSuave(nota.fecha.hora, Tipo.pie)
        }
        Texto(nota.texto)
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            val autor = if (nota.autor.esTuyo) "Tú" else nota.autor.nombre
            TextoSuave(
                "Escribió: $autor" + if (nota.editadoEn == null) "" else " · editada", Tipo.pie, Modifier.weight(1f),
            )
            if (nota.autor.esTuyo) {
                BotonMenu(
                    Iconos.MasOpciones, "Opciones de la nota",
                    listOf(
                        OpcionMenu("Editar", Iconos.Editar, accion = editar),
                        OpcionMenu("Borrar", Iconos.Eliminar, destacada = true, accion = borrar),
                    ),
                )
            }
        }
    }
}

@Composable
private fun EditarNotaView(
    nota: NotaDiario?, nombre: String, cerrar: () -> Unit, guardar: suspend (SolicitudNota) -> String?,
) {
    val alcance = rememberCoroutineScope()
    var solicitud by remember {
        mutableStateOf(
            SolicitudNota(
                nota?.categoria ?: CategoriaNota.alimentacion, nota?.texto.orEmpty(), nota?.fecha ?: Instant.now(),
            ),
        )
    }
    var intento by remember { mutableStateOf(false) }
    var guardando by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    val categoria = solicitud.categoria

    HojaCompleta({ if (!guardando) cerrar() }) {
        BarraHoja(
            if (nota == null) "Nueva nota" else "Editar nota", confirmar = "Guardar",
            puedeCancelar = !guardando, puedeConfirmar = !guardando, alCancelar = cerrar,
            alConfirmar = {
                intento = true
                if (solicitud.esValida) {
                    alcance.launch {
                        guardando = true
                        error = guardar(solicitud)
                        guardando = false
                        if (error == null) cerrar()
                    }
                }
            },
        )
        Desplazable(Modifier.weight(1f), espacio = 24.dp) {
            GrupoCampo("¿De qué trata?", obligatorio = true) {
                ChipSelector(CategoriaNota.entries, categoria, { it.titulo }, { it.icono }) {
                    solicitud = solicitud.copy(categoria = it)
                }
            }
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Texto(categoria.pregunta, Tipo.encabezado)
                if (categoria.sugerencias.isNotEmpty()) {
                    // Una respuesta rápida se suma a lo ya escrito, sin borrarlo.
                    ChipSelector(categoria.sugerencias, null, { it }) { sugerida ->
                        val actual = solicitud.texto.trim()
                        solicitud = solicitud.copy(texto = if (actual.isEmpty()) sugerida else "$actual. $sugerida")
                    }
                }
                CampoBorde(
                    solicitud.texto, { solicitud = solicitud.copy(texto = it) }, "Escribe aquí", etiqueta = "Nota",
                    error = "Escribe la nota".takeIf { intento && solicitud.texto.isBlank() }, lineas = 5..12,
                )
                val largo = solicitud.texto.length
                Texto(
                    "$largo de ${SolicitudNota.largoMaximo}", Tipo.pie,
                    color = if (largo > SolicitudNota.largoMaximo) Tema.colores.marca else Tema.colores.textoSuave,
                )
            }
            SelectorFechaHora("Cuándo", solicitud.fecha, maximo = Instant.now()) {
                solicitud = solicitud.copy(fecha = it)
            }
            if (nombre.isNotEmpty()) {
                Etiqueta(
                    "Nota sobre $nombre. La verá su red de cuidado.", Iconos.Persona, Tipo.nota,
                    color = Tema.colores.textoSuave,
                )
            }
            if (intento) MensajeError(solicitud.errores.firstOrNull(), Tipo.nota)
        }
        DialogoAviso("No se pudo guardar", error) { error = null }
    }
}
