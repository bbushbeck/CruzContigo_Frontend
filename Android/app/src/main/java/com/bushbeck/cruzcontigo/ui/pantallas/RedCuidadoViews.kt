package com.bushbeck.cruzcontigo.ui.pantallas

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.bushbeck.cruzcontigo.model.*
import com.bushbeck.cruzcontigo.service.*
import com.bushbeck.cruzcontigo.ui.componentes.*
import com.bushbeck.cruzcontigo.ui.tema.Preferencias
import com.bushbeck.cruzcontigo.ui.tema.Tema
import com.bushbeck.cruzcontigo.ui.tema.Tipo
import com.bushbeck.cruzcontigo.viewmodel.ContactosEmergenciaViewModel
import com.bushbeck.cruzcontigo.viewmodel.Estado
import com.bushbeck.cruzcontigo.viewmodel.RedCuidadoViewModel
import java.time.LocalDate
import java.time.ZoneId
import java.util.UUID
import kotlinx.coroutines.launch

@Composable
fun RedCuidadoView(familiarID: UUID?, regresar: () -> Unit) {
    val store = LocalFamiliares.current
    val alcance = rememberCoroutineScope()
    val modelo = viewModel { RedCuidadoViewModel() }
    val soloLectura = Preferencias.recibeCuidados
    var seleccion by rememberSaveable { mutableStateOf(familiarID?.toString()) }
    var invitando by remember { mutableStateOf(false) }
    var canjeando by remember { mutableStateOf(false) }
    var accesos by remember { mutableStateOf(false) }
    var contactos by remember { mutableStateOf(false) }
    var porCancelar by remember { mutableStateOf<InvitacionEnviada?>(null) }
    var aceptada by remember { mutableStateOf<ResultadoAceptacion?>(null) }

    // Un acceso temporal o profesional no ve la red (minimización por rol).
    val personas = store.familiares.filter { it.veRedDeCuidado }
    val persona = personas.firstOrNull { it.id.toString() == seleccion } ?: personas.firstOrNull()

    suspend fun recargar() {
        modelo.cargarRecibidas()
        persona?.let { modelo.cargarRed(it.id) }
    }
    LaunchedEffect(Unit) { modelo.cargarRecibidas() }
    LaunchedEffect(persona?.id) { persona?.let { modelo.cargarRed(it.id) } }

    PantallaConRegreso(regresar) {
        Desplazable(Modifier.weight(1f), espacio = 24.dp, actualizar = ::recargar) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Titulo("Red de cuidado")
                TextoSuave("Reparte el cuidado con tu familia. Cada quien ve solo lo que su rol permite.")
            }
            if (modelo.recibidas.isNotEmpty()) {
                Etiqueta("Te invitaron", Iconos.Sobre)
                modelo.recibidas.forEach { invitacion ->
                    InvitacionRecibidaCard(
                        invitacion, !modelo.procesando,
                        rechazar = { alcance.launch { modelo.rechazar(invitacion) } },
                        aceptar = {
                            alcance.launch {
                                modelo.aceptar(invitacion)?.let {
                                    store.cargar()
                                    seleccion = it.familiarID.toString()
                                    aceptada = it
                                }
                            }
                        },
                    )
                }
            }
            if (!soloLectura) {
                BotonTenue("Tengo un código de invitación", icono = Iconos.Boleto) { canjeando = true }
            }
            if (persona == null) {
                TextoSuave(
                    if (soloLectura) "Aquí verás a las personas que te cuidan."
                    else "Cuando agregues a una persona o aceptes una invitación, aquí verás quién más la cuida.",
                    Tipo.subtitulo,
                )
            } else {
                if (personas.size > 1) {
                    ChipSelector(personas, persona, { it.nombre }) { seleccion = it.id.toString() }
                }
                val red = modelo.red
                val estado = modelo.estadoRed
                when {
                    estado is Estado.Error ->
                        EstadoErrorView(estado.mensaje) { alcance.launch { modelo.cargarRed(persona.id) } }
                    red == null -> Cargando("Cargando red…")
                    else -> RedDePersona(
                        persona, red, soloLectura, { contactos = true }, { porCancelar = it },
                        { invitando = true }, { accesos = true },
                    )
                }
            }
        }
    }

    if (persona != null) {
        if (invitando) {
            InvitarView(persona.nombre, { modelo.invitar(it, persona.id) }) { invitando = false }
        }
        if (accesos) {
            AccesosFichaView(persona.id, persona.nombre) {
                accesos = false
                alcance.launch { modelo.cargarRed(persona.id) }
            }
        }
        if (contactos) {
            ContactosEmergenciaView(persona.id, persona.nombre, persona.puedeEditar) { contactos = false }
        }
        porCancelar?.let { invitacion ->
            DialogoConfirmar(
                "¿Cancelar la invitación?", "El código dejará de funcionar.", "Cancelar invitación", "Volver",
                { porCancelar = null },
            ) { alcance.launch { modelo.cancelar(invitacion, persona.id) } }
        }
    }
    if (canjeando) {
        AceptarInvitacionView(null) {
            canjeando = false
            alcance.launch { recargar() }
        }
    }
    DialogoAviso(
        "Ya formas parte de la red",
        aceptada?.let { "Ahora ayudas a cuidar a ${it.nombre} como ${it.rol.titulo.lowercase(esMX)}." },
    ) { aceptada = null }
    DialogoAviso("No se pudo completar", modelo.error) { modelo.error = null }
}

@Composable
private fun InvitacionRecibidaCard(
    invitacion: InvitacionRecibida, habilitada: Boolean, rechazar: () -> Unit, aceptar: () -> Unit,
) {
    Column(Modifier.fillMaxWidth().tarjeta(18.dp).padding(16.dp), Arrangement.spacedBy(10.dp)) {
        Texto(
            "${invitacion.invitadaPor} te invita a cuidar a ${invitacion.familiarNombre}", peso = FontWeight.SemiBold,
        )
        TextoSuave(
            invitacion.rol.titulo + invitacion.accesoHasta?.let { " · hasta el ${it.fechaAbreviada}" }.orEmpty(),
            Tipo.subtitulo,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            BotonRelleno(
                "No, gracias", Tema.colores.tintaSuave, Tema.colores.marca, Modifier.weight(1f).heightIn(min = 48.dp),
                habilitado = habilitada, radio = 12.dp, tipo = Tipo.subtitulo, accion = rechazar,
            )
            BotonRelleno(
                "Aceptar", Tema.colores.rojoSolido, Color.White, Modifier.weight(1f).heightIn(min = 48.dp),
                habilitado = habilitada, radio = 12.dp, tipo = Tipo.subtitulo, accion = aceptar,
            )
        }
    }
}

@Composable
private fun RedDePersona(
    persona: Familiar, red: RespuestaRed, soloLectura: Boolean, verContactos: () -> Unit,
    cancelar: (InvitacionEnviada) -> Unit, invitar: () -> Unit, verAccesos: () -> Unit,
) {
    SeccionFicha(
        "Quién cuida a ${persona.nombre}", Iconos.Grupo, "Solo tú por ahora".takeIf { red.miembros.isEmpty() },
    ) {
        red.miembros.forEachIndexed { indice, miembro ->
            if (indice > 0) Separador()
            val vencido = miembro.estado == EstadoAcceso.vencido
            val detalle = listOfNotNull(
                miembro.rol.titulo,
                miembro.relacion?.oNulo()?.replaceFirstChar { it.uppercase(esMX) },
                miembro.venceEn?.let { (if (vencido) "venció el " else "hasta el ") + it.fechaAbreviada },
            ).joinToString(" · ")
            Column(
                Modifier.fillMaxWidth().semantics(mergeDescendants = true) {}.padding(vertical = 8.dp),
                Arrangement.spacedBy(2.dp),
            ) {
                Texto(miembro.nombreVisible + if (miembro.esTuCuenta) " (tú)" else "", peso = FontWeight.SemiBold)
                Texto(detalle, Tipo.pie, color = if (vencido) Tema.colores.marca else Tema.colores.textoSuave)
            }
        }
    }
    BotonTenue("Contactos de emergencia", icono = Iconos.LlamadaSaliente, accion = verContactos)
    if (red.puedeInvitar && !soloLectura) {
        if (red.invitaciones.isNotEmpty()) {
            SeccionFicha("Invitaciones pendientes", Iconos.RelojArena) {
                red.invitaciones.forEachIndexed { indice, invitacion ->
                    if (indice > 0) Separador()
                    Row(
                        Modifier.fillMaxWidth().padding(vertical = 8.dp), Arrangement.spacedBy(12.dp),
                        Alignment.CenterVertically,
                    ) {
                        Column(Modifier.weight(1f), Arrangement.spacedBy(2.dp)) {
                            Texto(invitacion.destino, peso = FontWeight.SemiBold)
                            TextoSuave(
                                "${invitacion.rol.titulo} · el código vence el ${invitacion.expiraEn.fechaAbreviada}",
                                Tipo.pie,
                            )
                        }
                        BotonTexto(
                            "Cancelar", descripcion = "Cancelar la invitación a ${invitacion.destino}",
                        ) { cancelar(invitacion) }
                    }
                }
            }
        }
        BotonPrincipal("Invitar a alguien", accion = invitar)
        BotonTexto("Retirar o cambiar accesos", Modifier.fillMaxWidth(), accion = verAccesos)
    } else if (!soloLectura) {
        Etiqueta(
            "Solo la persona titular o su responsable puede invitar.", Iconos.Info, Tipo.nota,
            color = Tema.colores.textoSuave,
        )
    }
}

@Composable
private fun InvitarView(
    nombre: String, invitar: suspend (SolicitudInvitacion) -> Result<InvitacionCreada>, cerrar: () -> Unit,
) {
    val alcance = rememberCoroutineScope()
    val hoy = remember { LocalDate.now() }
    var porTelefono by remember { mutableStateOf(true) }
    var telefono by remember { mutableStateOf("") }
    var hasta by remember { mutableStateOf(hoy.plusDays(7)) }
    var datos by remember { mutableStateOf(SolicitudInvitacion(relacion = "")) }
    var intento by remember { mutableStateOf(false) }
    var guardando by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var creada by remember { mutableStateOf<InvitacionCreada?>(null) }
    val elegirContacto = rememberSelectorContacto { telefono = it.telefono.digitos().takeLast(10) }

    val temporal = datos.rol == RolAcceso.temporal
    val solicitud = datos.copy(
        telefono = if (porTelefono) telefono else null,
        // El acceso temporal termina al final del día elegido.
        accesoHasta = if (temporal) hasta.atTime(23, 59).atZone(ZoneId.systemDefault()).toInstant() else null,
        permisoFicha = temporal && datos.permisoFicha,
    )

    HojaCompleta({ if (!guardando) cerrar() }) {
        BarraHoja(
            "Invitar", if (creada == null) "Cancelar" else "Listo", puedeCancelar = !guardando, alCancelar = cerrar,
        )
        creada?.let {
            InvitacionLista(it, nombre, Modifier.weight(1f), cerrar)
            return@HojaCompleta
        }
        Desplazable(Modifier.weight(1f), espacio = 24.dp) {
            Titulo("¿A quién quieres invitar a cuidar a $nombre?", Tipo.titulo2)
            ControlSegmentado(listOf(true to "Por teléfono", false to "Con enlace"), porTelefono) { porTelefono = it }
            if (porTelefono) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    CampoMarca(
                        "Teléfono", "10 dígitos", telefono, obligatorio = true, teclado = KeyboardType.Phone,
                        error = "Escribe un teléfono de 10 dígitos."
                            .takeIf { intento && telefono.digitos().length != 10 },
                    ) { telefono = it }
                    BotonTexto("Elegir de mis contactos", icono = Iconos.ContactoNuevo, accion = elegirContacto)
                    TextoSuave(
                        "Verá la invitación al entrar a la app con ese número. También te daremos un código para enviárselo.",
                        Tipo.nota,
                    )
                }
            } else {
                TextoSuave(
                    "Te daremos un código para enviarlo por WhatsApp o mensaje. Lo puede usar una sola persona.",
                    Tipo.subtitulo,
                )
            }
            GrupoCampo("¿Qué podrá hacer?", obligatorio = true) {
                ChipSelector(RolAcceso.invitables, datos.rol, { it.titulo }) { datos = datos.copy(rol = it) }
                TextoSuave(datos.rol.descripcion, Tipo.nota)
            }
            if (temporal) {
                GrupoCampo("¿Hasta cuándo?", obligatorio = true) {
                    // Un día menos que el máximo: el acceso dura hasta las 11:59 p. m.
                    val limite = hoy.plusDays(SolicitudInvitacion.diasMaximos - 1)
                    SelectorFecha("Acceso hasta", hasta, hoy.plusDays(1), limite) { hasta = it }
                    TextoSuave("El acceso termina solo ese día a las 11:59 p. m.", Tipo.nota)
                }
                FilaInterruptor(datos.permisoFicha, { datos = datos.copy(permisoFicha = it) }) {
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Texto("También puede ver la ficha médica", peso = FontWeight.SemiBold)
                        TextoSuave("Tipo de sangre, alergias y enfermedades.", Tipo.nota)
                    }
                }
            }
            CampoMarca(
                "Relación con $nombre (opcional)", "Ej. Nieta, hijo, enfermera", datos.relacion.orEmpty(),
            ) { datos = datos.copy(relacion = it) }
            AvisoPrivacidadCard(
                "Leí el aviso y autorizo compartir la información de $nombre.", datos.aceptaAviso,
            ) { datos = datos.copy(aceptaAviso = it) }
        }
        Column(Modifier.padding(24.dp, 12.dp), Arrangement.spacedBy(10.dp)) {
            if (intento) MensajeError(solicitud.errores.firstOrNull(), Tipo.nota)
            BotonPrincipal(if (guardando) "Creando invitación…" else "Crear invitación", habilitado = !guardando) {
                intento = true
                if (solicitud.esValida) {
                    alcance.launch {
                        guardando = true
                        invitar(solicitud).onSuccess { creada = it }.onFailure { error = it.mensaje }
                        guardando = false
                    }
                }
            }
        }
        DialogoAviso("No se pudo invitar", error) { error = null }
    }
}

@Composable
private fun InvitacionLista(creada: InvitacionCreada, nombre: String, modifier: Modifier, terminar: () -> Unit) {
    val contexto = LocalContext.current
    Desplazable(modifier) {
        Column(Modifier.fillMaxWidth(), Arrangement.spacedBy(20.dp), Alignment.CenterHorizontally) {
            Icono(Iconos.Listo, 60.dp, Tema.colores.verde)
            Titulo("Invitación lista", Tipo.titulo2)
            TextoSuave(
                "Envíala a quien quieres invitar. Al abrirla podrá ayudar a cuidar a $nombre como " +
                    "${creada.invitacion.rol.titulo.lowercase(esMX)}.",
                alinear = TextAlign.Center,
            )
            Column(
                Modifier.fillMaxWidth().tarjeta(18.dp).padding(20.dp), Arrangement.spacedBy(6.dp),
                Alignment.CenterHorizontally,
            ) {
                TextoSuave("Código", Tipo.pie, peso = FontWeight.Bold)
                SelectionContainer {
                    Text(
                        creada.codigo,
                        Modifier.semantics { contentDescription = creada.codigo.toList().joinToString(" ") },
                        textAlign = TextAlign.Center,
                        style = Tipo.titulo1.estilo(FontWeight.Bold).copy(fontFamily = FontFamily.Monospace),
                    )
                }
            }
            BotonPrincipal("Enviar invitación", icono = Iconos.Compartir) {
                contexto.compartirTexto(creada.mensaje(nombre))
            }
            TextoSuave(
                "Sirve una sola vez y vence el ${creada.invitacion.expiraEn.fechaLarga}. Puedes cancelarla desde Red de cuidado.",
                Tipo.nota, alinear = TextAlign.Center,
            )
            BotonTexto("Listo", tipo = Tipo.encabezado, accion = terminar)
        }
    }
}

@Composable
fun AceptarInvitacionView(codigoInicial: String?, cerrar: () -> Unit) {
    val store = LocalFamiliares.current
    val alcance = rememberCoroutineScope()
    var codigo by remember { mutableStateOf(CodigoInvitacion.normalizar(codigoInicial.orEmpty())) }
    var previa by remember { mutableStateOf<InvitacionRecibida?>(null) }
    var aceptada by remember { mutableStateOf<ResultadoAceptacion?>(null) }
    var cargando by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    val completo = CodigoInvitacion.esCompleto(codigo)

    fun procesar(operacion: suspend () -> Unit) {
        if (cargando) return
        alcance.launch {
            cargando = true
            intentar { operacion() }.onFailure { error = it.mensaje }
            cargando = false
        }
    }

    fun consultar() = procesar { previa = RedCuidadoRepository.consultar(codigo) }
    LaunchedEffect(Unit) { if (codigoInicial != null && completo) consultar() }

    HojaCompleta({ if (!cargando) cerrar() }) {
        BarraHoja(
            "Invitación", if (aceptada == null) "Cancelar" else "Listo", puedeCancelar = !cargando,
            alCancelar = cerrar,
        )
        Desplazable(Modifier.weight(1f)) {
            val lista = aceptada
            val invitacion = previa
            when {
                lista != null -> Mensaje(
                    Iconos.Grupo, "Ya formas parte de la red",
                    "Ahora ayudas a cuidar a ${lista.nombre}. Encontrarás su perfil en Inicio.",
                ) { BotonPrincipal("Listo", accion = cerrar) }
                invitacion != null -> {
                    Titulo("${invitacion.invitadaPor} te invita a cuidar a ${invitacion.familiarNombre}", Tipo.titulo2)
                    Column(Modifier.fillMaxWidth().tarjeta(18.dp).padding(16.dp), Arrangement.spacedBy(8.dp)) {
                        Texto(invitacion.rol.titulo, Tipo.encabezado)
                        TextoSuave(invitacion.rol.descripcion, Tipo.subtitulo)
                        invitacion.accesoHasta?.let {
                            Etiqueta("Tu acceso termina el ${it.fechaHoraLarga}", Iconos.Reloj, Tipo.subtitulo)
                        }
                        if (invitacion.rol == RolAcceso.temporal) {
                            val incluye = invitacion.permisoFicha
                            Etiqueta(
                                if (incluye) "Incluye la ficha médica" else "No incluye la ficha médica",
                                if (incluye) Iconos.ListoContorno else Iconos.No, Tipo.subtitulo,
                            )
                        }
                    }
                    TextoSuave(
                        "Al aceptar, verás información de salud de ${invitacion.familiarNombre}. Úsala solo para su cuidado.",
                        Tipo.nota,
                    )
                    BotonPrincipal(if (cargando) "Aceptando…" else "Aceptar invitación", habilitado = !cargando) {
                        procesar {
                            aceptada = RedCuidadoRepository.aceptar(codigo)
                            store.cargar()
                        }
                    }
                    BotonTexto(
                        "No, gracias", Modifier.fillMaxWidth(), Tipo.encabezado, habilitado = !cargando, accion = cerrar,
                    )
                }
                else -> {
                    Titulo("Escribe el código de invitación", Tipo.titulo2)
                    TextoSuave("Son 10 letras y números que te enviaron por mensaje.")
                    CampoCodigoInvitacion(codigo) { codigo = it }
                    BotonPrincipal(
                        if (cargando) "Buscando…" else "Ver invitación", habilitado = completo && !cargando,
                    ) { consultar() }
                }
            }
        }
        DialogoAviso("No se pudo abrir la invitación", error) { error = null }
    }
}

/** El guion se muestra aparte, en la línea de abajo, para que el cursor no salte al escribir. */
@Composable
private fun CampoCodigoInvitacion(codigo: String, cambiar: (String) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        CampoBorde(
            codigo, { cambiar(CodigoInvitacion.normalizar(it).take(CodigoInvitacion.largo)) }, "ABCDEFGHJK",
            tipo = Tipo.titulo1, peso = FontWeight.Bold, etiqueta = "Código de invitación",
            mayusculas = KeyboardCapitalization.Characters, corregir = false, alinear = TextAlign.Center,
            alto = 64.dp,
        )
        if (codigo.length > 5) {
            TextoSuave(
                CodigoInvitacion.formatear(codigo), Tipo.subtitulo, Modifier.fillMaxWidth(), TextAlign.Center,
            )
        }
    }
}

@Composable
fun ContactosEmergenciaView(familiarID: UUID, nombre: String, puedeEditar: Boolean, cerrar: () -> Unit) {
    val contexto = LocalContext.current
    val alcance = rememberCoroutineScope()
    val modelo = remember { ContactosEmergenciaViewModel(familiarID) }
    var edicion by remember { mutableStateOf<Edicion<ContactoRegistrado>?>(null) }
    var porEliminar by remember { mutableStateOf<ContactoRegistrado?>(null) }
    LaunchedEffect(Unit) { modelo.cargar() }

    HojaCompleta(cerrar, agrupada = true) {
        BarraHoja("Contactos de emergencia", "Cerrar", alCancelar = cerrar)
        when (val estado = modelo.estado) {
            is Estado.Error ->
                EstadoErrorView(estado.mensaje, Modifier.weight(1f)) { alcance.launch { modelo.cargar() } }
            Estado.Listo -> Desplazable(Modifier.weight(1f), 16.dp, espacio = 24.dp, actualizar = modelo::cargar) {
                TextoSuave(
                    "A quién avisar si a $nombre le pasa algo. El primero es a quien se llama primero.",
                    Tipo.subtitulo, Modifier.padding(horizontal = 16.dp),
                )
                SeccionForm {
                    if (modelo.contactos.isEmpty()) {
                        FilaForm(ultima = true) { TextoSuave("Aún no hay contactos.") }
                    }
                    modelo.contactos.forEachIndexed { indice, contacto ->
                        if (indice > 0) Separador(62.dp)
                        // iOS ordena arrastrando; aquí se usa un menú, que también funciona con TalkBack.
                        val opciones = listOfNotNull(
                            OpcionMenu("Editar", Iconos.Editar) { edicion = Edicion(contacto) },
                            OpcionMenu("Subir", Iconos.Plegar) { alcance.launch { modelo.mover(contacto, -1) } }
                                .takeIf { indice > 0 },
                            OpcionMenu("Bajar", Iconos.Bajar) { alcance.launch { modelo.mover(contacto, 1) } }
                                .takeIf { indice < modelo.contactos.lastIndex },
                            OpcionMenu("Quitar", Iconos.Eliminar, destacada = true) { porEliminar = contacto },
                        )
                        FilaContacto(
                            contacto, indice + 1, opciones.takeIf { puedeEditar }, !modelo.procesando,
                        ) { contexto.marcar(contacto.telefono) }
                    }
                }
                if (puedeEditar && modelo.puedeAgregar) {
                    SeccionForm {
                        FilaAccion("Agregar contacto", Iconos.Mas, ultima = true) { edicion = Edicion(null) }
                    }
                }
            }
            else -> Cargando("Cargando contactos…", Modifier.weight(1f))
        }
        edicion?.let { actual ->
            EditarContactoView(actual.valor, { edicion = null }) { modelo.guardar(it, actual.valor?.id) }
        }
        porEliminar?.let { contacto ->
            DialogoConfirmar(
                "¿Quitar este contacto?", confirmar = "Quitar a ${contacto.nombre}", cancelar = "Volver",
                cerrar = { porEliminar = null },
            ) { alcance.launch { modelo.eliminar(contacto) } }
        }
        DialogoAviso("No se pudo completar", modelo.error) { modelo.error = null }
    }
}

@Composable
private fun FilaContacto(
    contacto: ContactoRegistrado, lugar: Int, opciones: List<OpcionMenu>?, habilitado: Boolean, llamar: () -> Unit,
) {
    Row(
        Modifier.fillMaxWidth().padding(start = 16.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier.clip(CircleShape).background(Tema.colores.rojoSolido).defaultMinSize(32.dp, 32.dp),
            Alignment.Center,
        ) { Texto("$lugar", Tipo.encabezado, color = Color.White) }
        Column(Modifier.weight(1f).padding(horizontal = 14.dp), Arrangement.spacedBy(2.dp)) {
            Texto(contacto.nombre, peso = FontWeight.SemiBold)
            TextoSuave(listOfNotNull(contacto.parentesco, contacto.telefono).joinToString(" · "), Tipo.subtitulo)
        }
        BotonIcono(Iconos.Telefono, "Llamar a ${contacto.nombre}", accion = llamar)
        if (opciones != null) {
            BotonMenu(Iconos.MasOpciones, "Opciones de ${contacto.nombre}", opciones, habilitado)
        }
    }
}

@Composable
private fun EditarContactoView(
    contacto: ContactoRegistrado?, cerrar: () -> Unit, guardar: suspend (SolicitudContacto) -> String?,
) {
    val alcance = rememberCoroutineScope()
    var datos by remember {
        mutableStateOf(
            SolicitudContacto(contacto?.nombre.orEmpty(), contacto?.telefono.orEmpty(), contacto?.parentesco.orEmpty()),
        )
    }
    var intento by remember { mutableStateOf(false) }
    var guardando by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    val elegirContacto = rememberSelectorContacto {
        datos = datos.copy(nombre = it.nombre, telefono = it.telefono.digitos().takeLast(10))
    }

    HojaCompleta({ if (!guardando) cerrar() }) {
        BarraHoja(
            if (contacto == null) "Nuevo contacto" else "Editar contacto", confirmar = "Guardar",
            puedeCancelar = !guardando, puedeConfirmar = !guardando, alCancelar = cerrar,
            alConfirmar = {
                intento = true
                if (datos.esValida) {
                    alcance.launch {
                        guardando = true
                        error = guardar(datos)
                        guardando = false
                        if (error == null) cerrar()
                    }
                }
            },
        )
        Desplazable(Modifier.weight(1f)) {
            BotonTenue("Elegir de mis contactos", icono = Iconos.ContactoNuevo, accion = elegirContacto)
            CampoMarca(
                "Nombre", "Ej. Laura", datos.nombre, obligatorio = true,
                error = "Escribe el nombre.".takeIf { intento && datos.nombre.trim().length < 2 },
            ) { datos = datos.copy(nombre = it) }
            CampoMarca(
                "Teléfono", "10 dígitos", datos.telefono, obligatorio = true, teclado = KeyboardType.Phone,
                error = "Escribe un teléfono de 10 dígitos."
                    .takeIf { intento && datos.telefono.digitos().length !in 10..15 },
            ) { datos = datos.copy(telefono = it) }
            GrupoCampo("¿Quién es? (opcional)") {
                ChipSelector(SolicitudContacto.parentescosSugeridos, datos.parentesco, { it }) {
                    datos = datos.copy(parentesco = it)
                }
                CampoBorde(
                    datos.parentesco.orEmpty(), { datos = datos.copy(parentesco = it) }, "Otro",
                    etiqueta = "¿Quién es?",
                )
            }
        }
        DialogoAviso("No se pudo guardar", error) { error = null }
    }
}
