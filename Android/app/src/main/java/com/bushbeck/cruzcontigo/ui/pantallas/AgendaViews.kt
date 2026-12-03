package com.bushbeck.cruzcontigo.ui.pantallas

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.bushbeck.cruzcontigo.model.*
import com.bushbeck.cruzcontigo.service.CategoriaRecordatorio
import com.bushbeck.cruzcontigo.service.ClasificadorRecordatorios
import com.bushbeck.cruzcontigo.ui.componentes.*
import com.bushbeck.cruzcontigo.ui.tema.Tema
import com.bushbeck.cruzcontigo.ui.tema.Tipo
import com.bushbeck.cruzcontigo.viewmodel.CitasViewModel
import com.bushbeck.cruzcontigo.viewmodel.Estado
import com.bushbeck.cruzcontigo.viewmodel.RecordatoriosViewModel
import java.time.Instant
import java.util.UUID
import kotlinx.coroutines.launch

/** Para distinguir «formulario cerrado» de «formulario nuevo». */
internal class Edicion<T>(val valor: T?)

/** Sin `regresar` se muestra como pestaña. */
@Composable
fun RecordatoriosView(familiarID: UUID?, regresar: (() -> Unit)?) {
    val store = LocalFamiliares.current
    val alcance = rememberCoroutineScope()
    val modelo = viewModel(key = "recordatorios") { RecordatoriosViewModel() }
    val pedirPermiso = rememberPermisoAvisos()
    var edicion by remember { mutableStateOf<Edicion<Recordatorio>?>(null) }
    var porEliminar by remember { mutableStateOf<Recordatorio?>(null) }
    var error by remember { mutableStateOf<String?>(null) }

    fun nombre(id: UUID) = store.buscar(id)?.nombreCompleto ?: "Familiar"
    LaunchedEffect(Unit) {
        if (store.estado == Estado.Inicial) store.cargar()
        modelo.cargar()
    }

    val visibles = modelo.recordatorios.filter { familiarID == null || it.familiarID == familiarID }
        .sortedBy { it.fecha }
    val mensajeCarga = modelo.mensajeCarga

    val contenido = @Composable { modificador: Modifier ->
        Desplazable(modificador, horizontal = 16.dp, actualizar = modelo::cargar) {
            Titulo("Mis recordatorios", Tipo.titulo2)
            if (familiarID != null) TextoSuave(nombre(familiarID), Tipo.subtitulo)
            when {
                modelo.cargando && visibles.isEmpty() -> Cargando("Cargando recordatorios…")
                mensajeCarga != null -> EstadoErrorView(mensajeCarga) { alcance.launch { modelo.cargar() } }
                visibles.isEmpty() ->
                    Mensaje(Iconos.CampanaContorno, "Sin recordatorios", color = Tema.colores.iconoSuave)
            }
            visibles.forEach { recordatorio ->
                FilaRecordatorio(
                    recordatorio, nombre(recordatorio.familiarID), !modelo.ocupado,
                    alternar = {
                        alcance.launch {
                            val datos = recordatorio.datos.copy(completado = !recordatorio.completado)
                            error = modelo.guardar(datos, recordatorio.id, ::nombre)
                        }
                    },
                    editar = { edicion = Edicion(recordatorio) },
                    eliminar = { porEliminar = recordatorio },
                )
            }
            BotonPrincipal(
                "Agregar recordatorio", icono = Iconos.Mas,
                habilitado = store.familiares.isNotEmpty() && !modelo.ocupado,
            ) { edicion = Edicion(null) }
        }
    }
    if (regresar == null) contenido(Modifier) else PantallaConRegreso(regresar) { contenido(Modifier.weight(1f)) }

    edicion?.let { actual ->
        EditorRecordatorioView(
            store.familiares, familiarID ?: store.familiares.firstOrNull()?.id, actual.valor, { edicion = null },
        ) { datos ->
            modelo.guardar(datos, actual.valor?.id, ::nombre).also { if (it == null) pedirPermiso() }
        }
    }
    porEliminar?.let { recordatorio ->
        DialogoConfirmar(
            "Eliminar recordatorio", recordatorio.titulo, "Eliminar", cerrar = { porEliminar = null },
        ) { alcance.launch { error = modelo.eliminar(recordatorio) } }
    }
    DialogoAviso("No se pudo actualizar", error) { error = null }
}

@Composable
private fun FilaRecordatorio(
    recordatorio: Recordatorio, nombre: String, habilitado: Boolean,
    alternar: () -> Unit, editar: () -> Unit, eliminar: () -> Unit,
) {
    Row(
        Modifier.fillMaxWidth().tenue(15.dp).padding(start = 12.dp, top = 10.dp, bottom = 10.dp, end = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f), Arrangement.spacedBy(5.dp)) {
            Texto(
                recordatorio.titulo, Tipo.subtitulo, peso = FontWeight.Bold, tachado = recordatorio.completado,
            )
            TextoSuave(nombre, Tipo.pie)
            Texto(recordatorio.fecha.fechaCorta, Tipo.pie, color = Tema.colores.marca)
        }
        BotonIcono(
            if (recordatorio.completado) Iconos.Listo else Iconos.Circulo,
            if (recordatorio.completado) "Marcar como pendiente" else "Marcar como completado",
            habilitado = habilitado, accion = alternar,
        )
        BotonMenu(
            Iconos.MasOpciones, "Opciones de ${recordatorio.titulo}",
            listOf(
                OpcionMenu("Editar", Iconos.Editar, accion = editar),
                OpcionMenu("Eliminar", Iconos.Eliminar, destacada = true, accion = eliminar),
            ),
            habilitado,
        )
    }
}

@Composable
private fun EditorRecordatorioView(
    familiares: List<Familiar>, inicial: UUID?, recordatorio: Recordatorio?, cerrar: () -> Unit,
    guardar: suspend (DatosRecordatorio) -> String?,
) {
    val alcance = rememberCoroutineScope()
    var titulo by remember { mutableStateOf(recordatorio?.titulo.orEmpty()) }
    var familiarID by remember { mutableStateOf(recordatorio?.familiarID ?: inicial) }
    var fecha by remember { mutableStateOf(recordatorio?.fecha ?: Instant.now().plusSeconds(300)) }
    var categoria by remember { mutableStateOf(CategoriaRecordatorio.general) }
    var sugerencia by remember { mutableStateOf<String?>(null) }
    var guardando by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    val limpio = titulo.trim()
    val minimo = remember { minOf(recordatorio?.fecha ?: Instant.now(), Instant.now()) }

    HojaCompleta({ if (!guardando) cerrar() }, agrupada = true) {
        BarraHoja(
            if (recordatorio == null) "Nuevo recordatorio" else "Editar recordatorio", confirmar = "Guardar",
            puedeCancelar = !guardando,
            puedeConfirmar = !guardando && familiarID != null && limpio.length in 1..120,
            alCancelar = cerrar,
            alConfirmar = {
                familiarID?.let { id ->
                    alcance.launch {
                        guardando = true
                        error = guardar(DatosRecordatorio(limpio, id, fecha, recordatorio?.completado ?: false))
                        guardando = false
                        if (error == null) cerrar()
                    }
                }
            },
        )
        Column(Modifier.verticalScroll(rememberScrollState()).padding(16.dp), Arrangement.spacedBy(24.dp)) {
            SeccionForm(pie = sugerencia) {
                CampoForm("Nombre del recordatorio", titulo, habilitado = !guardando) { titulo = it }
                FilaAccion("Sugerir categoría", Iconos.Sugerir, habilitado = limpio.isNotEmpty() && !guardando) {
                    val encontrada = ClasificadorRecordatorios.clasificar(limpio)
                    categoria = encontrada ?: CategoriaRecordatorio.general
                    sugerencia = encontrada?.let { "Categoría sugerida: ${it.nombre}. Puedes cambiarla." }
                        ?: "No se encontró una categoría clara. Selecciona una manualmente."
                }
                SelectorForm(
                    "Categoría sugerida", CategoriaRecordatorio.entries.map { it to it.nombre }, categoria,
                    ultima = true, habilitado = !guardando,
                ) { categoria = it }
            }
            SeccionForm {
                SelectorForm(
                    "Familiar", familiares.map { it.id to it.nombreCompleto }, familiarID, habilitado = !guardando,
                ) { familiarID = it }
                FilaForm(ultima = true) {
                    SelectorFechaHora("Fecha y hora", fecha, minimo, habilitado = !guardando) { fecha = it }
                }
            }
            MensajeError(error)
        }
    }
}

@Composable
fun CitasView(familiarID: UUID, regresar: () -> Unit) {
    val nombre = LocalFamiliares.current.buscar(familiarID)?.nombreCompleto ?: "Familiar"
    val alcance = rememberCoroutineScope()
    val modelo = viewModel { CitasViewModel(familiarID) }
    val pedirPermiso = rememberPermisoAvisos()
    var edicion by remember { mutableStateOf<Edicion<Cita>?>(null) }
    LaunchedEffect(Unit) { modelo.load() }
    val error = modelo.errorMessage

    PantallaConRegreso(regresar) {
        Desplazable(Modifier.weight(1f), horizontal = 16.dp, actualizar = modelo::load) {
            Titulo("Citas médicas", Tipo.titulo2)
            TextoSuave(nombre, Tipo.subtitulo)
            when {
                modelo.isLoading && modelo.citas.isEmpty() -> Cargando("Cargando citas…")
                error != null -> EstadoErrorView(error) { alcance.launch { modelo.load() } }
                modelo.citas.isEmpty() ->
                    Mensaje(Iconos.Calendario, "Sin citas", color = Tema.colores.iconoSuave)
            }
            modelo.citas.forEach { cita ->
                Row(
                    Modifier
                        .fillMaxWidth()
                        .tenue(15.dp)
                        .boton(!modelo.ocupado, "editar la cita") { edicion = Edicion(cita) }
                        .padding(12.dp),
                    Arrangement.spacedBy(12.dp), Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f), Arrangement.spacedBy(5.dp)) {
                        Texto(cita.especialista, Tipo.subtitulo, peso = FontWeight.Bold)
                        cita.especialidad?.oNulo()?.let { TextoSuave(it, Tipo.pie) }
                        cita.lugar?.oNulo()?.let { TextoSuave(it, Tipo.pie) }
                        cita.notas?.oNulo()?.let {
                            Texto("Notas: $it", Tipo.pie, color = Tema.colores.textoSuave, lineas = 2)
                        }
                        Texto(cita.fechaHora.fechaCorta, Tipo.pie, color = Tema.colores.marca)
                    }
                    if (cita.yaPaso) TextoSuave("Pasada", Tipo.pie)
                }
            }
            BotonPrincipal("Agregar cita", icono = Iconos.Mas, habilitado = !modelo.ocupado) {
                edicion = Edicion(null)
            }
        }
    }
    edicion?.let { actual ->
        EditorCitaView(actual.valor, { edicion = null }) { datos ->
            modelo.save(datos, actual.valor?.id, nombre).also { if (it == null) pedirPermiso() }
        }
    }
}

@Composable
private fun EditorCitaView(cita: Cita?, cerrar: () -> Unit, guardar: suspend (DatosCita) -> String?) {
    val alcance = rememberCoroutineScope()
    var especialista by remember { mutableStateOf(cita?.especialista.orEmpty()) }
    var especialidad by remember { mutableStateOf(cita?.especialidad.orEmpty()) }
    var lugar by remember { mutableStateOf(cita?.lugar.orEmpty()) }
    var fecha by remember { mutableStateOf(cita?.fechaHora ?: Instant.now().plusSeconds(3600)) }
    var notas by remember { mutableStateOf(cita?.notas.orEmpty()) }
    var guardando by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    val limpio = especialista.trim()
    val minimo = remember { minOf(cita?.fechaHora ?: Instant.now(), Instant.now()) }

    HojaCompleta({ if (!guardando) cerrar() }, agrupada = true) {
        BarraHoja(
            if (cita == null) "Nueva cita" else "Editar cita", confirmar = "Guardar",
            puedeCancelar = !guardando, puedeConfirmar = !guardando && limpio.length in 1..120,
            alCancelar = cerrar,
            alConfirmar = {
                alcance.launch {
                    guardando = true
                    error = guardar(DatosCita(limpio, especialidad.oNulo(), lugar.oNulo(), fecha, notas.oNulo()))
                    guardando = false
                    if (error == null) cerrar()
                }
            },
        )
        Column(Modifier.verticalScroll(rememberScrollState()).padding(16.dp), Arrangement.spacedBy(24.dp)) {
            SeccionForm {
                CampoForm("Especialista", especialista, habilitado = !guardando) { especialista = it }
                CampoForm("Especialidad (opcional)", especialidad, habilitado = !guardando) { especialidad = it }
                CampoForm("Lugar (opcional)", lugar, habilitado = !guardando) { lugar = it }
                FilaForm(ultima = true) {
                    SelectorFechaHora("Fecha y hora", fecha, minimo, habilitado = !guardando) { fecha = it }
                }
            }
            if (cita != null) {
                SeccionForm("Notas posteriores a la cita") {
                    CampoForm(
                        "Escribe tus notas", notas, ultima = true, lineas = 4..10, habilitado = !guardando,
                        etiqueta = "Notas posteriores a la cita",
                    ) { notas = it }
                }
            }
            MensajeError(error)
        }
    }
}
