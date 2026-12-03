package com.bushbeck.cruzcontigo.ui.pantallas

import android.app.Activity
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.LocalActivity
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.result.contract.ActivityResultContracts.PickVisualMedia.ImageOnly
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.bushbeck.cruzcontigo.model.*
import com.bushbeck.cruzcontigo.service.*
import com.bushbeck.cruzcontigo.ui.componentes.*
import com.bushbeck.cruzcontigo.ui.tema.Tema
import com.bushbeck.cruzcontigo.ui.tema.Tipo
import com.bushbeck.cruzcontigo.viewmodel.MedicationViewModel
import com.google.mlkit.vision.documentscanner.GmsDocumentScannerOptions
import com.google.mlkit.vision.documentscanner.GmsDocumentScanning
import com.google.mlkit.vision.documentscanner.GmsDocumentScanningResult
import java.util.UUID
import kotlinx.coroutines.launch

@Composable
fun MedicationsView(familiarID: UUID?, regresar: () -> Unit) {
    val personas = LocalFamiliares.current.familiares
    val alcance = rememberCoroutineScope()
    val modelo = viewModel { MedicationViewModel() }
    var personaID by rememberSaveable { mutableStateOf(familiarID?.toString()) }
    var estado by rememberSaveable { mutableStateOf(MedicationStatus.active) }
    var detalleID by rememberSaveable { mutableStateOf<String?>(null) }
    var agregando by remember { mutableStateOf(false) }
    val persona = personas.firstOrNull { it.id.toString() == personaID } ?: personas.firstOrNull()

    if (persona == null) {
        PantallaConRegreso(regresar) {
            Mensaje(
                Iconos.ContactoNuevo, "Sin familiares", "Registra un familiar para agregar sus medicamentos.",
                Modifier.weight(1f), Tema.colores.iconoSuave,
            )
        }
        return
    }
    LaunchedEffect(persona.id) { modelo.load(persona.id) }

    detalleID?.let { id ->
        BackHandler { detalleID = null }
        MedicationDetailView(
            modelo.medications.firstOrNull { it.id.toString() == id }, modelo, persona.puedeEditar,
        ) { detalleID = null }
        return
    }

    val visibles = modelo.medications(persona.id, estado)
    Column(Modifier.fillMaxSize().background(Tema.colores.fondo).safeDrawingPadding()) {
        Row(
            Modifier.fillMaxWidth().padding(start = 12.dp, end = 12.dp, top = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            BotonAtras(accion = regresar)
            Titulo("Medicamentos", Tipo.encabezado, Modifier.weight(1f), TextAlign.Center, FontWeight.SemiBold)
            BotonIcono(
                Iconos.Mas, "Agregar medicamento", tamano = 28.dp, habilitado = !modelo.isLoading,
            ) { agregando = true }
        }
        Desplazable(Modifier.weight(1f), horizontal = 16.dp, actualizar = { modelo.load(persona.id) }) {
            SelectorPersona(persona, personas) { personaID = it.id.toString() }
            ControlSegmentado(
                listOf(MedicationStatus.active to "Actuales", MedicationStatus.discontinued to "Anteriores"), estado,
            ) { estado = it }
            when {
                modelo.isLoading -> Cargando("Cargando medicamentos...")
                visibles.isEmpty() -> Mensaje(
                    Iconos.Pastillas, "Sin medicamentos", "No hay tratamientos en esta categoría.",
                    color = Tema.colores.iconoSuave,
                )
                else -> Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    visibles.forEach { FilaMedicamento(it) { detalleID = it.id.toString() } }
                }
            }
            BotonTexto(
                "Actualizar medicamentos", tipo = Tipo.cuerpo, peso = FontWeight.Normal, habilitado = !modelo.isLoading,
            ) { alcance.launch { modelo.load(persona.id) } }
        }
    }
    if (agregando) MedicationFormView(persona.id, modelo, null) { agregando = false }
    DialogoAviso("Error", modelo.errorMessage) { modelo.errorMessage = null }
}

@Composable
private fun SelectorPersona(persona: Familiar, personas: List<Familiar>, elegir: (Familiar) -> Unit) {
    var abierto by remember { mutableStateOf(false) }
    Box {
        Row(
            Modifier
                .fillMaxWidth()
                .tarjeta(16.dp)
                .boton(rol = Role.DropdownList) { abierto = true }
                .padding(14.dp),
            Arrangement.spacedBy(12.dp), Alignment.CenterVertically,
        ) {
            Icono(Iconos.PersonaCirculo, 48.dp, Tema.colores.marca.copy(alpha = 0.35f))
            Column(Modifier.weight(1f), Arrangement.spacedBy(4.dp)) {
                Texto(persona.nombreCompleto, Tipo.encabezado)
                TextoSuave("${persona.edad} años · Seleccionar familiar", Tipo.subtitulo)
            }
            Icono(Iconos.Bajar, 22.dp)
        }
        MenuOpciones(abierto, { abierto = false }, personas.map { OpcionMenu(it.nombreCompleto) { elegir(it) } })
    }
}

@Composable
private fun FilaMedicamento(medicamento: Medication, accion: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().tarjeta(16.dp).boton(accion = accion).padding(14.dp),
        Arrangement.spacedBy(12.dp), Alignment.CenterVertically,
    ) {
        Box(Modifier.tenue(12.dp).defaultMinSize(48.dp, 48.dp), Alignment.Center) { Icono(Iconos.Pastillas, 28.dp) }
        Column(Modifier.weight(1f), Arrangement.spacedBy(4.dp)) {
            Texto(medicamento.name, Tipo.encabezado)
            TextoSuave(medicamento.doseLabel)
            TextoSuave(
                if (medicamento.status == MedicationStatus.active) medicamento.frequency ?: "Frecuencia no indicada"
                else "Tratamiento anterior",
                Tipo.pie,
            )
        }
        Icono(Iconos.Adelante, 22.dp, Tema.colores.textoSuave)
    }
}

@Composable
private fun MedicationDetailView(
    medication: Medication?, modelo: MedicationViewModel, puedeEditar: Boolean, regresar: () -> Unit,
) {
    val alcance = rememberCoroutineScope()
    var editando by remember { mutableStateOf(false) }
    var confirmar by remember { mutableStateOf(false) }
    var eliminando by remember { mutableStateOf(false) }
    var errorEliminar by remember { mutableStateOf<String?>(null) }
    /** HU-18: historial de tomas del medicamento. */
    var tomas by remember { mutableStateOf<List<Toma>>(emptyList()) }
    var registrando by remember { mutableStateOf(false) }
    var errorToma by remember { mutableStateOf<String?>(null) }

    if (medication == null) {
        PantallaConRegreso(regresar) {
            if (modelo.isLoading) Cargando("Cargando medicamentos...", Modifier.weight(1f))
            else Mensaje(
                Iconos.Pastillas, "Medicamento no disponible", modifier = Modifier.weight(1f),
                color = Tema.colores.iconoSuave,
            )
        }
        return
    }

    suspend fun cargarHistorial() {
        intentar { TomaService.historial(medication.recipientID, medication.id) }
            .onSuccess { tomas = it }
            .onFailure { errorToma = it.mensaje }
    }
    LaunchedEffect(medication.id) { cargarHistorial() }

    Column(Modifier.fillMaxSize().background(Tema.colores.fondoAgrupado).safeDrawingPadding()) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            BotonAtras(accion = regresar)
            Titulo("Detalle", Tipo.encabezado, Modifier.weight(1f), TextAlign.Center, FontWeight.SemiBold)
            BotonTexto("Editar", tipo = Tipo.cuerpo, habilitado = !eliminando) { editando = true }
        }
        Desplazable(Modifier.weight(1f), horizontal = 16.dp, espacio = 24.dp, actualizar = ::cargarHistorial) {
            SeccionForm {
                FilaForm {
                    Etiqueta(
                        medication.name, Iconos.Pastillas, Tipo.titulo2, peso = FontWeight.Bold,
                        color = Tema.colores.marca,
                    )
                }
                FilaDetalle("Estado", medication.status.titulo, ultima = true)
            }
            SeccionForm("Tratamiento") {
                FilaDetalle("Presentación", medication.presentation ?: "No especificada")
                FilaDetalle("Dosis", medication.doseLabel)
                FilaDetalle("Frecuencia", medication.frequency ?: "No indicada")
                FilaDetalle(
                    "Inicio", MedicationDay.label(medication.startDate), ultima = medication.endDate == null,
                )
                medication.endDate?.let { FilaDetalle("Fin", MedicationDay.label(it), ultima = true) }
            }
            SeccionForm("Información adicional") {
                FilaDetalle("Indicación", medication.indication ?: "No especificada")
                FilaDetalle("Existencias", medication.stock ?: "No registradas")
                FilaDetalle("Umbral de resurtido", "${medication.refillThresholdDays} días", ultima = true)
            }
            // HU-18: marcar la toma como tomada, omitida o pospuesta.
            SeccionForm("Registrar toma") {
                Box(Modifier.padding(12.dp)) {
                    Cuadricula(EstadoToma.entries, if (Tema.letraMuyGrande) 220.dp else 90.dp) { opcion, modificador ->
                        val color = opcion.color()
                        BotonRelleno(
                            opcion.titulo, color.copy(alpha = 0.15f), color, modificador.heightIn(min = 48.dp),
                            habilitado = !registrando, radio = 10.dp, tipo = Tipo.subtitulo,
                        ) {
                            alcance.launch {
                                registrando = true
                                intentar { TomaService.registrar(medication.recipientID, medication.id, opcion) }
                                    .onSuccess { tomas = listOf(it) + tomas }
                                    .onFailure { errorToma = it.mensaje }
                                registrando = false
                            }
                        }
                    }
                }
            }
            SeccionForm("Historial de tomas") {
                if (tomas.isEmpty()) FilaForm(ultima = true) { TextoSuave("Sin tomas registradas") }
                tomas.forEachIndexed { indice, toma ->
                    FilaForm(ultima = indice == tomas.lastIndex) {
                        Row(
                            Modifier.fillMaxWidth().semantics(mergeDescendants = true) {},
                            Arrangement.spacedBy(8.dp), Alignment.CenterVertically,
                        ) {
                            Etiqueta(
                                toma.estado.titulo, toma.estado.icono, Tipo.cuerpo, Modifier.weight(1f),
                                color = toma.estado.color(),
                            )
                            Column(Modifier.weight(1f), horizontalAlignment = Alignment.End) {
                                Texto(toma.registradaEn.fechaCorta, alinear = TextAlign.End)
                                TextoSuave(toma.autor?.oNulo() ?: "Alguien de la red", Tipo.pie, alinear = TextAlign.End)
                            }
                        }
                    }
                }
            }
            SeccionForm {
                FilaAccion("Eliminar medicamento", ultima = true, habilitado = !eliminando) { confirmar = true }
            }
        }
    }

    if (editando) MedicationFormView(medication.recipientID, modelo, medication) { editando = false }
    if (confirmar) {
        DialogoConfirmar(
            "¿Eliminar este medicamento?", "Esta acción elimina el registro de la lista.", "Eliminar",
            cerrar = { confirmar = false },
        ) {
            alcance.launch {
                eliminando = true
                errorEliminar = modelo.delete(medication)
                eliminando = false
                if (errorEliminar == null) regresar()
            }
        }
    }
    DialogoAviso("No se pudo eliminar", errorEliminar) { errorEliminar = null }
    DialogoAviso("No se pudo completar", errorToma) { errorToma = null }
}

@Composable
private fun EstadoToma.color() = when (this) {
    EstadoToma.tomada -> Tema.colores.verde
    EstadoToma.omitida -> Tema.colores.marca
    EstadoToma.pospuesta -> Tema.colores.naranja
}

private val EstadoToma.icono: ImageVector
    get() = when (this) {
        EstadoToma.tomada -> Iconos.Listo
        EstadoToma.omitida -> Iconos.No
        EstadoToma.pospuesta -> Iconos.Reloj
    }

/** Lo que se sabe de la receta que se está leyendo. */
private data class LecturaReceta(
    val leyendo: Boolean = false,
    val candidatos: List<MedicamentoTranscrito> = emptyList(),
    val sinMedicamentos: Boolean = false,
    val aplicada: Boolean = false,
    val guardada: Boolean = false,
    val error: String? = null,
)

@Composable
private fun MedicationFormView(
    recipientID: UUID, modelo: MedicationViewModel, editing: Medication?, cerrar: () -> Unit,
) {
    val contexto = LocalContext.current
    val alcance = rememberCoroutineScope()
    val id = remember { editing?.id ?: UUID.randomUUID() }
    var draft by remember { mutableStateOf(editing?.let(MedicationDraft::de) ?: MedicationDraft()) }
    var guardando by remember { mutableStateOf(false) }
    var errorGuardar by remember { mutableStateOf<String?>(null) }
    var receta by remember { mutableStateOf(LecturaReceta()) }
    val ocupado = guardando || receta.leyendo

    fun leer(imagen: Uri?) {
        if (imagen == null) return
        alcance.launch {
            receta = LecturaReceta(leyendo = true)
            // Una copia de la receta queda en Información médica › Documentos.
            // Si no se puede guardar, la transcripción sigue adelante.
            val guardada = intentar {
                enDisco {
                    val datos = leerArchivo(contexto, imagen)
                    val tipo = contexto.contentResolver.getType(imagen).orEmpty()
                    val extension = if ("png" in tipo) "png" else if ("hei" in tipo) "heic" else "jpg"
                    DocumentosMedicosRepository.guardar(
                        datos, "Receta médica", extension, TipoDocumento.receta, recipientID,
                    )
                }
            }.isSuccess
            receta = intentar { RecetaExtractor.transcribir(contexto, imagen) }.fold(
                onSuccess = { encontrados ->
                    if (encontrados.size == 1) draft = draft.aplicar(encontrados[0])
                    LecturaReceta(
                        candidatos = if (encontrados.size > 1) encontrados else emptyList(),
                        sinMedicamentos = encontrados.isEmpty(),
                        aplicada = encontrados.size == 1,
                        guardada = guardada,
                    )
                },
                onFailure = { LecturaReceta(guardada = guardada, error = "No se pudo leer la receta: ${it.mensaje}") },
            )
            ArchivosTemporales.limpiarCamara()
        }
    }

    fun guardar() {
        if (ocupado || !draft.isValid) return
        alcance.launch {
            guardando = true
            errorGuardar = modelo.save(draft.medication(id, recipientID), updating = editing != null)
            guardando = false
            if (errorGuardar == null) cerrar()
        }
    }

    HojaCompleta({ if (!ocupado) cerrar() }, agrupada = true) {
        BarraHoja(
            if (editing == null) "Agregar medicamento" else "Editar medicamento", confirmar = "Guardar",
            puedeCancelar = !ocupado, puedeConfirmar = draft.isValid && !ocupado,
            alCancelar = cerrar, alConfirmar = ::guardar,
        )
        Column(Modifier.verticalScroll(rememberScrollState()).padding(16.dp), Arrangement.spacedBy(24.dp)) {
            SeccionReceta(
                receta, !ocupado, ::leer, { receta = LecturaReceta(error = it) },
            ) {
                draft = draft.aplicar(it)
                receta = receta.copy(candidatos = emptyList(), aplicada = true)
            }
            SeccionForm(
                "Medicamento", "La dosis debe ser mayor que cero y tener como máximo dos decimales.",
            ) {
                CampoForm("Nombre del medicamento", draft.name) { draft = draft.copy(name = it) }
                CampoForm("Presentación (opcional, ej. tableta)", draft.presentation) {
                    draft = draft.copy(presentation = it)
                }
                CampoForm("Dosis numérica (ej. 500 o 0,5)", draft.dose, teclado = KeyboardType.Decimal) {
                    draft = draft.copy(dose = it)
                }
                CampoForm("Unidad (opcional, ej. mg o ml)", draft.unit) { draft = draft.copy(unit = it) }
                CampoForm("Frecuencia (opcional)", draft.frequency, ultima = true) {
                    draft = draft.copy(frequency = it)
                }
            }
            SeccionForm("Fechas", "Los tratamientos cuya fecha de fin ya pasó aparecen en Anteriores.") {
                FilaForm {
                    SelectorFecha("Fecha de inicio", draft.startDate) {
                        draft = draft.copy(startDate = it, endDate = maxOf(it, draft.endDate))
                    }
                }
                FilaForm(ultima = !draft.hasEndDate) {
                    FilaInterruptor(draft.hasEndDate, { draft = draft.copy(hasEndDate = it) }) {
                        Texto("Tiene fecha de fin")
                    }
                }
                if (draft.hasEndDate) {
                    FilaForm(ultima = true) {
                        SelectorFecha("Fecha de fin", draft.endDate, desde = draft.startDate) {
                            draft = draft.copy(endDate = it)
                        }
                    }
                }
            }
            SeccionForm(
                "Información adicional",
                "Registra únicamente indicaciones confirmadas por un profesional de salud. Esta app no calcula ni recomienda dosis.",
            ) {
                CampoForm("Indicación (opcional)", draft.indication, lineas = 1..6) {
                    draft = draft.copy(indication = it)
                }
                CampoForm("Existencias (opcional)", draft.stock, teclado = KeyboardType.Decimal) {
                    draft = draft.copy(stock = it)
                }
                FilaForm(ultima = true) {
                    Contador(
                        "Umbral de resurtido: ${draft.refillThresholdDays} días", draft.refillThresholdDays, 0..32767,
                    ) { draft = draft.copy(refillThresholdDays = it) }
                }
            }
        }
        DialogoAviso("No se pudo guardar", errorGuardar) { errorGuardar = null }
    }
}

@Composable
private fun SeccionReceta(
    receta: LecturaReceta, habilitada: Boolean, leer: (Uri?) -> Unit, reportar: (String) -> Unit,
    elegir: (MedicamentoTranscrito) -> Unit,
) {
    val contexto = LocalContext.current
    val actividad = LocalActivity.current
    var menu by remember { mutableStateOf(false) }
    var foto by rememberSaveable { mutableStateOf<Uri?>(null) }

    val elegirFoto = rememberSelector(ActivityResultContracts.PickVisualMedia(), leer)
    val tomarFoto = rememberSelector(ActivityResultContracts.TakePicture()) { tomada -> if (tomada) leer(foto) }
    val escanear = rememberSelector(ActivityResultContracts.StartIntentSenderForResult()) { resultado ->
        if (resultado.resultCode == Activity.RESULT_OK) {
            // Las recetas suelen ser de una página; se usa la primera.
            leer(GmsDocumentScanningResult.fromActivityResultIntent(resultado.data)?.pages?.firstOrNull()?.imageUri)
        }
    }

    fun abrirEscaner() {
        val opciones = GmsDocumentScannerOptions.Builder()
            .setPageLimit(1)
            .setGalleryImportAllowed(false)
            .setResultFormats(GmsDocumentScannerOptions.RESULT_FORMAT_JPEG)
            .setScannerMode(GmsDocumentScannerOptions.SCANNER_MODE_BASE)
            .build()
        GmsDocumentScanning.getClient(opciones).getStartScanIntent(actividad ?: return)
            .addOnSuccessListener { escanear(IntentSenderRequest.Builder(it).build()) }
            .addOnFailureListener {
                reportar("El escáner no está disponible en este teléfono. Puedes tomar una foto o elegirla.")
            }
    }

    SeccionForm(
        "Receta médica",
        "La receta se transcribe en el dispositivo. Revisa cada dato contra la receta antes de guardar.",
    ) {
        Box {
            FilaAccion(
                "Transcribir receta", Iconos.Escaner, ultima = true, habilitado = habilitada,
            ) { menu = true }
            MenuOpciones(menu, { menu = false }, listOf(
                OpcionMenu("Escanear receta", Iconos.Escaner) { abrirEscaner() },
                OpcionMenu("Tomar foto", Iconos.Foto) {
                    val archivo = ArchivosTemporales.nuevo("camara", "${UUID.randomUUID()}.jpg")
                    ArchivosTemporales.uri(contexto, archivo).let {
                        foto = it
                        tomarFoto(it)
                    }
                },
                OpcionMenu("Elegir de Fotos", Iconos.Foto) { elegirFoto(PickVisualMediaRequest(ImageOnly)) },
            ))
        }
        if (receta.leyendo) Cargando("Leyendo receta...")
        Column(Modifier.padding(horizontal = 16.dp), Arrangement.spacedBy(10.dp)) {
            if (receta.guardada) {
                Etiqueta(
                    "Foto guardada en Información médica › Documentos.", Iconos.Listo, Tipo.nota,
                    color = Tema.colores.textoSuave,
                )
            }
            MensajeError(receta.error, Tipo.nota)
            if (receta.sinMedicamentos) {
                Texto("No se detectaron medicamentos. Puedes capturarlos manualmente.", Tipo.nota)
            }
            if (receta.aplicada) {
                Etiqueta(
                    "Formulario actualizado con el texto reconocido. Verifica cada dato con la receta y completa lo que falte.",
                    Iconos.Listo, Tipo.nota, color = Tema.colores.textoSuave,
                )
            }
            if (receta.candidatos.isNotEmpty()) {
                TextoSuave(
                    "Se detectaron varios medicamentos. Elige cuál quieres aplicar al formulario.", Tipo.nota,
                )
            }
            receta.candidatos.forEach { medicamento ->
                Column(
                    Modifier.fillMaxWidth().tenue().boton { elegir(medicamento) }.padding(12.dp),
                    Arrangement.spacedBy(4.dp),
                ) {
                    Texto(medicamento.nombre, Tipo.encabezado)
                    TextoSuave(
                        listOfNotNull(medicamento.dosis, medicamento.unidad).joinToString(" ")
                            .ifEmpty { "Dosis no detectada" },
                    )
                    medicamento.frecuencia?.let { TextoSuave(it) }
                    Texto("Usar este medicamento", Tipo.nota, color = Tema.colores.marca)
                }
            }
            if (receta != LecturaReceta() && !receta.leyendo) Spacer(Modifier.height(4.dp))
        }
    }
}
