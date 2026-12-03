package com.bushbeck.cruzcontigo.ui.pantallas

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.bushbeck.cruzcontigo.model.*
import com.bushbeck.cruzcontigo.model.FamiliarDraft.Campo
import com.bushbeck.cruzcontigo.model.FamiliarDraft.Paso
import com.bushbeck.cruzcontigo.service.mensaje
import com.bushbeck.cruzcontigo.ui.componentes.*
import com.bushbeck.cruzcontigo.ui.tema.Preferencias
import com.bushbeck.cruzcontigo.ui.tema.Tema
import com.bushbeck.cruzcontigo.ui.tema.Tipo
import kotlinx.coroutines.launch

@Composable
fun AltaPersonaView(salir: () -> Unit, completarFicha: (Familiar) -> Unit) {
    val store = LocalFamiliares.current
    val alcance = rememberCoroutineScope()
    val enfoque = LocalFocusManager.current
    val focos = remember { Campo.entries.associateWith { FocusRequester() } }

    var draft by remember { mutableStateOf(FamiliarDraft()) }
    var paso by remember { mutableStateOf(Paso.nombre) }
    var intentados by remember { mutableStateOf(emptySet<Paso>()) }
    var volverARevision by remember { mutableStateOf(false) }
    var guardando by remember { mutableStateOf(false) }
    var errorGuardado by remember { mutableStateOf<String?>(null) }
    var creado by remember { mutableStateOf<Familiar?>(null) }
    var confirmarSalida by remember { mutableStateOf(false) }
    var fallos by remember { mutableIntStateOf(0) }
    VibrarAlCambiar(fallos, error = true)
    VibrarAlCambiar(creado != null)

    creado?.let {
        AltaExitosa(it, { completarFicha(it) }, salir)
        return
    }

    val nombre = draft.nombreCorto.ifEmpty { "esta persona" }

    fun intentarSalir() {
        if (draft.tieneDatos) confirmarSalida = true else salir()
    }

    fun atras() {
        if (guardando) return
        enfoque.clearFocus()
        volverARevision = false
        val anterior = Paso.entries.getOrNull(paso.ordinal - 1)
        if (anterior == null) intentarSalir() else paso = anterior
    }

    fun ir(destino: Paso) {
        volverARevision = true
        paso = destino
    }

    fun guardar() {
        val familiar = draft.construir()
        if (familiar == null) {
            Paso.preguntas.firstOrNull { draft.errores(it).isNotEmpty() }?.let {
                intentados = intentados + it
                ir(it)
            }
            fallos++
            return
        }
        alcance.launch {
            guardando = true
            store.agregar(familiar)
                .onSuccess {
                    Preferencias.personaSeleccionada = it.id.toString()
                    creado = it
                }
                .onFailure { errorGuardado = it.mensaje }
            guardando = false
        }
    }

    fun continuar() {
        if (guardando) return
        if (paso == Paso.revision) {
            guardar()
            return
        }
        intentados = intentados + paso
        val errores = draft.errores(paso)
        if (errores.isNotEmpty()) {
            fallos++
            val campo = paso.campos.first { it in errores }
            if (campo in listOf(Campo.nombre, Campo.apellidos, Campo.dia, Campo.anio, Campo.telefono)) {
                runCatching { focos.getValue(campo).requestFocus() }
            }
            return
        }
        enfoque.clearFocus()
        paso = if (volverARevision) Paso.revision else Paso.entries[paso.ordinal + 1]
        volverARevision = false
    }

    BackHandler { atras() }

    Column(Modifier.fillMaxSize().background(Tema.colores.fondo).safeDrawingPadding()) {
        Column(Modifier.padding(horizontal = 20.dp, vertical = 8.dp), Arrangement.spacedBy(12.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                BotonIcono(Iconos.Atras, if (paso == Paso.nombre) "Salir" else "Paso anterior") { atras() }
                TextoSuave(
                    if (paso == Paso.revision) "Revisión final" else "Paso ${paso.ordinal + 1} de ${Paso.preguntas.size}",
                    Tipo.subtitulo, Modifier.weight(1f), TextAlign.Center, FontWeight.SemiBold,
                )
                BotonCerrar("Cancelar y salir") { if (!guardando) intentarSalir() }
            }
            BarraProgreso((paso.ordinal + 1f) / Paso.entries.size)
        }

        AnimatedContent(
            paso, Modifier.weight(1f).fillMaxWidth(),
            transitionSpec = {
                if (Tema.sinMovimiento) {
                    EnterTransition.None togetherWith ExitTransition.None
                } else {
                    val sentido = if (targetState > initialState) 1 else -1
                    (slideInHorizontally(tween(300)) { it * sentido } + fadeIn(tween(300))) togetherWith
                        (slideOutHorizontally(tween(300)) { -it * sentido } + fadeOut(tween(300)))
                }
            },
            label = "paso",
        ) { actual ->
            val errores = if (actual in intentados) draft.errores(actual) else emptyMap()
            Desplazable(arriba = 20.dp) {
                when (actual) {
                    Paso.nombre -> PasoNombre(draft, errores, focos, { draft = it }, ::continuar)
                    Paso.relacion -> {
                        Pregunta("¿Qué es $nombre para ti?", "Nos ayuda a personalizar los mensajes y recordatorios.")
                        MensajeError(errores[Campo.parentesco])
                        VibrarAlCambiar(draft.parentesco)
                        Cuadricula(Parentesco.entries, 140.dp, 12.dp) { opcion, modificador ->
                            OpcionGrande(opcion.titulo, draft.parentesco == opcion, modificador, compacta = true) {
                                draft = draft.copy(parentesco = opcion)
                            }
                        }
                    }
                    Paso.nacimiento -> PasoNacimiento(nombre, draft, errores, focos) { draft = it }
                    Paso.cuidado -> {
                        Pregunta(
                            "¿Qué tipo de cuidado necesita $nombre?",
                            "Elige la opción que más se parezca. Podrás cambiarla después.",
                        )
                        MensajeError(errores[Campo.tipoCuidado])
                        VibrarAlCambiar(draft.tipoCuidado)
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            TipoCuidado.entries.forEach { opcion ->
                                OpcionGrande(
                                    opcion.titulo, draft.tipoCuidado == opcion,
                                    descripcion = opcion.descripcion, icono = opcion.icono,
                                ) { draft = draft.copy(tipoCuidado = opcion) }
                            }
                        }
                    }
                    Paso.contacto -> {
                        Pregunta(
                            "¿Quieres agregar el teléfono de $nombre?",
                            "Es opcional. Te permitirá llamarle desde la app, incluso en una emergencia.",
                        )
                        CampoAlta(
                            "Teléfono (opcional)", "Ej. 81 1234 5678", draft.telefono, errores[Campo.telefono],
                            focos.getValue(Campo.telefono), KeyboardType.Phone,
                        ) { draft = draft.copy(telefono = it) }
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Texto("¿Algo que debamos saber? (opcional)", Tipo.encabezado)
                            CampoBorde(
                                draft.notas, { draft = draft.copy(notas = it) },
                                "Ej. Usa bastón, prefiere que le digan Rosy",
                                tipo = Tipo.titulo3, etiqueta = "Notas, opcional", lineas = 3..6,
                            )
                        }
                    }
                    Paso.revision -> PasoRevision(nombre, draft, ::ir)
                }
            }
        }

        Separador()
        Column(
            Modifier.padding(start = 24.dp, end = 24.dp, top = 10.dp, bottom = 12.dp),
            Arrangement.spacedBy(8.dp), Alignment.CenterHorizontally,
        ) {
            BotonPrincipal(
                when {
                    guardando -> "Guardando…"
                    paso == Paso.revision -> "Guardar a $nombre"
                    volverARevision -> "Volver a la revisión"
                    else -> "Continuar"
                },
                habilitado = !guardando, accion = ::continuar,
            )
            if (paso == Paso.contacto && draft.telefono.isEmpty() && draft.notas.isEmpty()) {
                BotonTexto("Omitir por ahora", tipo = Tipo.encabezado, accion = ::continuar)
            }
        }
    }

    if (confirmarSalida) {
        DialogoConfirmar(
            "¿Salir sin guardar?", "Se perderán los datos que escribiste.", "Salir sin guardar", "Seguir editando",
            { confirmarSalida = false }, salir,
        )
    }
    DialogoAviso("No se pudo guardar", errorGuardado) { errorGuardado = null }
}

@Composable
fun Pregunta(texto: String, ayuda: String, tipo: Tipo = Tipo.titulo1) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Titulo(texto, tipo)
        TextoSuave(ayuda)
    }
}

@Composable
private fun CampoAlta(
    titulo: String, marcador: String, valor: String, error: String?, foco: FocusRequester,
    teclado: KeyboardType = KeyboardType.Text, accion: ImeAction = ImeAction.Done,
    alTerminar: (() -> Unit)? = null, cambiar: (String) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Texto(titulo, Tipo.encabezado)
        CampoBorde(
            valor, cambiar, marcador, tipo = Tipo.titulo3, etiqueta = titulo, error = error, teclado = teclado,
            mayusculas = if (teclado == KeyboardType.Text) KeyboardCapitalization.Words else KeyboardCapitalization.None,
            corregir = false, alto = 56.dp, modifierCampo = Modifier.focusRequester(foco),
            accionTeclado = accion, alTerminar = alTerminar,
        )
        MensajeError(error)
    }
}

@Composable
private fun PasoNombre(
    draft: FamiliarDraft, errores: Map<Campo, String>, focos: Map<Campo, FocusRequester>,
    cambiar: (FamiliarDraft) -> Unit, continuar: () -> Unit,
) {
    val elegirContacto = rememberSelectorContacto { contacto ->
        // Android entrega el nombre en una sola línea: la primera palabra va como nombre y se puede corregir.
        val partes = contacto.nombre.trim().split(Regex("\\s+"), limit = 2)
        cambiar(
            draft.copy(
                nombre = partes.first().ifEmpty { draft.nombre },
                apellidos = partes.getOrNull(1) ?: draft.apellidos,
                telefono = contacto.telefono.ifEmpty { draft.telefono },
            ),
        )
    }
    LaunchedEffect(Unit) {
        if (draft.nombre.isEmpty()) runCatching { focos.getValue(Campo.nombre).requestFocus() }
    }
    Pregunta("¿Cómo se llama la persona que cuidas?", "Escribe su nombre como aparece en su identificación.")
    BotonTenue("Elegir de mis contactos", icono = Iconos.ContactoNuevo, accion = elegirContacto)
    CampoAlta(
        "Nombre(s)", "Ej. Rosa María", draft.nombre, errores[Campo.nombre], focos.getValue(Campo.nombre),
        accion = ImeAction.Next, alTerminar = { focos.getValue(Campo.apellidos).requestFocus() },
    ) { cambiar(draft.copy(nombre = it)) }
    CampoAlta(
        "Apellidos", "Ej. Hernández López", draft.apellidos, errores[Campo.apellidos],
        focos.getValue(Campo.apellidos), accion = ImeAction.Next, alTerminar = continuar,
    ) { cambiar(draft.copy(apellidos = it)) }
}

@Composable
private fun PasoNacimiento(
    nombre: String, draft: FamiliarDraft, errores: Map<Campo, String>, focos: Map<Campo, FocusRequester>,
    cambiar: (FamiliarDraft) -> Unit,
) {
    val enfoque = LocalFocusManager.current
    Pregunta("¿Cuándo nació $nombre?", "Por ejemplo: 15 de marzo de 1952.")
    val dia = @Composable { modificador: Modifier ->
        CampoNumero("Día", "15", draft.dia, 2, errores[Campo.dia], focos.getValue(Campo.dia), modificador) {
            if (it.length == 2 && draft.dia.length < 2) enfoque.clearFocus()
            cambiar(draft.copy(dia = it))
        }
    }
    val mes = @Composable { modificador: Modifier ->
        SelectorMes(draft.mes, errores[Campo.mes] != null, modificador) { cambiar(draft.copy(mes = it)) }
    }
    val anio = @Composable { modificador: Modifier ->
        CampoNumero("Año", "1952", draft.anio, 4, errores[Campo.anio], focos.getValue(Campo.anio), modificador) {
            cambiar(draft.copy(anio = it))
        }
    }
    if (Tema.letraMuyGrande) {
        dia(Modifier.fillMaxWidth())
        mes(Modifier.fillMaxWidth())
        anio(Modifier.fillMaxWidth())
    } else {
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            dia(Modifier.weight(0.8f))
            mes(Modifier.weight(1.7f))
            anio(Modifier.weight(1.1f))
        }
    }
    listOf(Campo.dia, Campo.mes, Campo.anio).forEach { MensajeError(errores[it]) }
    draft.edad?.let { edad ->
        Etiqueta(
            "Tiene $edad ${if (edad == 1) "año" else "años"}", Iconos.Pastel,
            modifier = Modifier.clip(CircleShape).background(Tema.colores.tintaSuave).padding(14.dp, 10.dp),
            color = Tema.colores.marca,
        )
    }
}

@Composable
private fun CampoNumero(
    titulo: String, ejemplo: String, valor: String, maximo: Int, error: String?, foco: FocusRequester,
    modifier: Modifier, cambiar: (String) -> Unit,
) {
    Column(modifier, Arrangement.spacedBy(8.dp)) {
        Texto(titulo, Tipo.encabezado)
        CampoBorde(
            valor, { cambiar(it.digitos().take(maximo)) }, ejemplo, tipo = Tipo.titulo3, etiqueta = titulo,
            error = error, teclado = KeyboardType.Number, alinear = TextAlign.Center, alto = 56.dp,
            modifierCampo = Modifier.focusRequester(foco),
        )
    }
}

@Composable
private fun SelectorMes(mes: Int?, conError: Boolean, modifier: Modifier, elegir: (Int) -> Unit) {
    var abierto by remember { mutableStateOf(false) }
    val meses = FamiliarDraft.meses.map { nombre -> nombre.replaceFirstChar { it.uppercase(esMX) } }
    val texto = mes?.let { meses[it - 1] }
    Column(modifier, Arrangement.spacedBy(8.dp)) {
        Texto("Mes", Tipo.encabezado)
        Box {
            Row(
                Modifier
                    .fillMaxWidth()
                    .tarjeta(14.dp, borde = if (conError) Tema.colores.marca else Tema.colores.borde)
                    .boton(rol = Role.DropdownList) { abierto = true }
                    .semantics { contentDescription = "Mes, ${texto ?: "sin elegir"}" }
                    .heightIn(min = 56.dp)
                    .padding(horizontal = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Texto(
                    texto ?: "Elegir", Tipo.cuerpo, Modifier.weight(1f), lineas = 1,
                    color = if (texto == null) Tema.colores.marcador else Tema.colores.texto,
                )
                Icono(Iconos.Desplegar, 16.dp, Tema.colores.textoSuave)
            }
            MenuOpciones(abierto, { abierto = false }, meses.mapIndexed { indice, nombre ->
                OpcionMenu(nombre) { elegir(indice + 1) }
            })
        }
    }
}

@Composable
private fun PasoRevision(nombre: String, draft: FamiliarDraft, ir: (Paso) -> Unit) {
    val fecha = draft.fechaNacimiento?.alMediodia()?.fechaLarga
        ?.let { texto -> draft.edad?.let { "$texto · $it años" } ?: texto } ?: "—"
    val filas = listOfNotNull(
        Triple("Nombre", "${draft.nombre} ${draft.apellidos}", Paso.nombre),
        Triple("Relación contigo", draft.parentesco?.titulo ?: "—", Paso.relacion),
        Triple("Fecha de nacimiento", fecha, Paso.nacimiento),
        Triple("Tipo de cuidado", draft.tipoCuidado?.titulo ?: "—", Paso.cuidado),
        Triple(
            "Teléfono",
            if (draft.telefono.isEmpty()) "Sin teléfono" else formatearTelefono(draft.telefonoDigitos),
            Paso.contacto,
        ),
        if (draft.notas.isEmpty()) null else Triple("Notas", draft.notas, Paso.contacto),
    )
    Pregunta("Revisa los datos de $nombre", "Si algo no está bien, toca «Cambiar».")
    Column(Modifier.tarjeta()) {
        filas.forEachIndexed { indice, (titulo, valor, destino) ->
            if (indice > 0) Separador(16.dp)
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
                Arrangement.spacedBy(12.dp),
            ) {
                Column(Modifier.weight(1f), Arrangement.spacedBy(4.dp)) {
                    TextoSuave(titulo, Tipo.subtitulo)
                    Texto(valor, peso = FontWeight.SemiBold)
                }
                BotonTexto("Cambiar", descripcion = "Cambiar ${titulo.lowercase(esMX)}") { ir(destino) }
            }
        }
    }
    Etiqueta(
        "Solo tú y las personas que invites podrán ver estos datos.", Iconos.Candado, Tipo.nota,
        color = Tema.colores.textoSuave,
    )
}

@Composable
private fun AltaExitosa(persona: Familiar, completar: () -> Unit, terminar: () -> Unit) {
    Column(
        Modifier.fillMaxSize().background(Tema.colores.fondo).safeDrawingPadding().padding(24.dp),
        Arrangement.spacedBy(12.dp),
    ) {
        Column(
            Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()),
            Arrangement.spacedBy(20.dp, Alignment.CenterVertically),
            Alignment.CenterHorizontally,
        ) {
            Box(
                // Sin recortar: la palomita sobresale un poco del círculo.
                Modifier.size(140.dp).background(Tema.colores.tintaSuave, CircleShape), Alignment.Center,
            ) {
                FamiliarAvatar(persona, 96.dp)
                Box(Modifier.align(Alignment.BottomEnd).padding(8.dp).clip(CircleShape).background(Tema.colores.fondo)) {
                    Icono(Iconos.Listo, 40.dp, Tema.colores.verde)
                }
            }
            Titulo("¡${persona.nombre} ya está en CruzContigo!", Tipo.titulo1, alinear = TextAlign.Center)
            TextoSuave(
                "Ahora completa su información médica para tenerla a la mano en una emergencia.",
                alinear = TextAlign.Center,
            )
        }
        BotonPrincipal("Completar información médica", accion = completar)
        BotonTexto("Ir al inicio", Modifier.fillMaxWidth(), Tipo.encabezado, accion = terminar)
    }
}
