package com.bushbeck.cruzcontigo.ui.pantallas

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.bushbeck.cruzcontigo.R
import com.bushbeck.cruzcontigo.model.*
import com.bushbeck.cruzcontigo.service.FichasEmergenciaGuardadas
import com.bushbeck.cruzcontigo.service.enDisco
import com.bushbeck.cruzcontigo.service.marcar
import com.bushbeck.cruzcontigo.ui.componentes.*
import com.bushbeck.cruzcontigo.ui.tema.LetraLimitada
import com.bushbeck.cruzcontigo.ui.tema.Preferencias
import com.bushbeck.cruzcontigo.ui.tema.Tema
import com.bushbeck.cruzcontigo.ui.tema.Tipo
import com.bushbeck.cruzcontigo.viewmodel.Estado
import java.time.LocalTime
import kotlinx.coroutines.launch

@Composable
fun DashboardView(abrir: (Ruta) -> Unit, cambiarPestana: (Pestana) -> Unit, hablarConFrida: () -> Unit) {
    val store = LocalFamiliares.current
    val recibe = Preferencias.recibeCuidados
    val persona = store.seleccionada(Preferencias.personaSeleccionada)
    var emergencia by remember { mutableStateOf(false) }

    Desplazable(horizontal = 20.dp, arriba = 8.dp, espacio = 28.dp, actualizar = store::cargar) {
        Encabezado { cambiarPestana(Pestana.mas) }
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Titulo(saludo())
            TextoSuave(subtitulo(store.familiares, recibe))
        }
        AccesoFrida(hablarConFrida)
        if (!recibe) SeccionPersonas(persona, abrir)
        EmergenciaCard { emergencia = true }
        if (persona != null) {
            SeccionAccesos(persona, recibe, abrir)
            if (Preferencias.lecturaFacil) {
                BotonTenue("Ajustes de accesibilidad", icono = Iconos.Accesibilidad) {
                    abrir(Ruta.modulo(Modulo.accesibilidad, null))
                }
            } else {
                if (!recibe && !Preferencias.primerosPasosOcultos) PrimerosPasos(persona, abrir)
                Row(
                    Modifier
                        .fillMaxWidth()
                        .tarjeta()
                        .boton { cambiarPestana(Pestana.recordatorios) }
                        .padding(16.dp),
                    Arrangement.spacedBy(14.dp),
                    Alignment.CenterVertically,
                ) {
                    Icono(Iconos.CampanaContorno, 28.dp)
                    Texto("Ver recordatorios", Tipo.subtitulo, Modifier.weight(1f), FontWeight.SemiBold)
                    Icono(Iconos.Adelante, 22.dp, Tema.colores.texto)
                }
            }
        }
    }

    if (emergencia) {
        EmergenciaSheet(persona, { emergencia = false }) {
            emergencia = false
            abrir(if (persona == null) Ruta.AgregarFamiliar else Ruta.modulo(Modulo.emergencia, persona.id))
        }
    }
}

private fun saludo() = when (LocalTime.now().hour) {
    in 5..11 -> "¡Buenos días!"
    in 12..18 -> "¡Buenas tardes!"
    else -> "¡Buenas noches!"
}

private fun subtitulo(personas: List<Familiar>, recibe: Boolean) = when {
    recibe && personas.isEmpty() -> "Tu información aparecerá aquí cuando se registre."
    recibe -> "Aquí tienes tu información de salud."
    personas.isEmpty() -> "Empecemos por registrar a la persona que cuidas."
    personas.size == 1 -> "Aquí tienes lo importante sobre ${personas[0].nombre}."
    else -> "Elige a quién quieres atender ahora."
}

@Composable
private fun Encabezado(abrirMas: () -> Unit) {
    Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(10.dp), Alignment.CenterVertically) {
        Image(painterResource(R.drawable.logo_icono), null, Modifier.size(44.dp))
        Column(Modifier.weight(1f)) {
            LetraLimitada(1.35f) { NombreMarca(Tipo.titulo3) }
            if (!Tema.simplificado) TextoSuave("Cuidar es estar juntos", Tipo.pie2)
        }
        BotonIcono(
            Iconos.PersonaCirculo, "Tu perfil y más opciones",
            color = Tema.colores.textoSuave, fondo = Tema.colores.rellenoSuave, accion = abrirMas,
        )
    }
}

@Composable
private fun AccesoFrida(accion: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().tarjeta().boton(accion = accion).padding(12.dp),
        Arrangement.spacedBy(12.dp),
        Alignment.CenterVertically,
    ) {
        Image(
            painterResource(R.drawable.frida_avatar), null,
            Modifier.size(56.dp).clip(CircleShape).background(Tema.colores.tintaSuave),
        )
        Column(Modifier.weight(1f), Arrangement.spacedBy(2.dp)) {
            Texto("Habla con Frida", Tipo.encabezado)
            TextoSuave("Cuenta cómo estuvo tu día o haz una consulta", Tipo.subtitulo)
        }
        Icono(Iconos.Adelante, 22.dp, Tema.colores.texto)
    }
}

@Composable
private fun SeccionPersonas(seleccionada: Familiar?, abrir: (Ruta) -> Unit) {
    val store = LocalFamiliares.current
    val alcance = rememberCoroutineScope()
    val personas = store.familiares
    val estado = store.estado
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        SeccionHeader("Personas a tu cuidado") {
            if (personas.isNotEmpty()) {
                BotonTexto("Agregar", icono = Iconos.Mas) { abrir(Ruta.AgregarFamiliar) }
            }
        }
        when {
            personas.isEmpty() && (estado == Estado.Inicial || estado == Estado.Cargando) -> Cargando("Cargando…")
            personas.isEmpty() && estado is Estado.Error ->
                EstadoErrorView(estado.mensaje) { alcance.launch { store.cargar() } }
            personas.isEmpty() -> EstadoVacioFamiliares { abrir(Ruta.AgregarFamiliar) }
            Tema.simplificado -> personas.forEach { persona ->
                FamiliarCard(persona, persona.id == seleccionada?.id) {
                    Preferencias.personaSeleccionada = persona.id.toString()
                }
            }
            else -> Carrusel(personas, seleccionada, abrir)
        }
    }
}

@Composable
private fun Carrusel(personas: List<Familiar>, seleccionada: Familiar?, abrir: (Ruta) -> Unit) {
    val contexto = LocalContext.current
    VibrarAlCambiar(Preferencias.personaSeleccionada)
    Row(
        Modifier
            .ocuparMargen()
            .horizontalScroll(rememberScrollState())
            .height(IntrinsicSize.Min)
            .padding(horizontal = 20.dp, vertical = 2.dp),
        Arrangement.spacedBy(12.dp),
    ) {
        personas.forEach { persona ->
            val opciones = listOfNotNull(
                OpcionMenu("Ver perfil", Iconos.Persona) { abrir(Ruta.perfil(persona.id)) },
                persona.telefono?.let { tel ->
                    OpcionMenu("Llamar a ${persona.nombre}", Iconos.Telefono) { contexto.marcar(tel) }
                },
            )
            PersonaTile(persona, persona.id == seleccionada?.id, opciones) {
                Preferencias.personaSeleccionada = persona.id.toString()
            }
        }
        AgregarPersonaTile(Modifier.fillMaxHeight()) { abrir(Ruta.AgregarFamiliar) }
    }
}

/** Ignora el margen de 20 dp de la pantalla para que el carrusel llegue a los bordes. */
private fun Modifier.ocuparMargen() = layout { medible, limites ->
    val margen = 20.dp.roundToPx()
    val ancho = limites.maxWidth + margen * 2
    val colocado = medible.measure(limites.copy(minWidth = ancho, maxWidth = ancho))
    layout(limites.maxWidth, colocado.height) { colocado.place(-margen, 0) }
}

@Composable
private fun EmergenciaCard(accion: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .tarjeta(fondo = Tema.colores.tintaSuave, borde = Tema.colores.marca.copy(alpha = 0.35f))
            .boton(etiqueta = "ver opciones para pedir ayuda", accion = accion)
            .padding(16.dp),
        Arrangement.spacedBy(14.dp),
        Alignment.CenterVertically,
    ) {
        Box(Modifier.widthIn(min = 52.dp).heightIn(min = 52.dp), Alignment.Center) { Icono(Iconos.Telefono, 32.dp) }
        Column(Modifier.weight(1f), Arrangement.spacedBy(2.dp)) {
            Texto("Emergencia", Tipo.encabezado, color = Tema.colores.marca)
            TextoSuave("Ver contactos y opciones de ayuda", Tipo.subtitulo)
        }
        Icono(Iconos.Adelante, 22.dp)
    }
}

@Composable
private fun SeccionAccesos(persona: Familiar, recibe: Boolean, abrir: (Ruta) -> Unit) {
    val modulos = Modulo.accesosRapidos.filter { it in persona.modulosVisibles }
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        SeccionHeader("Accesos rápidos") {
            BotonTexto(if (recibe) "Mi perfil" else "Perfil de ${persona.nombre}") { abrir(Ruta.perfil(persona.id)) }
        }
        if (Tema.simplificado) {
            modulos.forEach { ModuloFila(it, Modifier.tarjeta(18.dp)) { abrir(Ruta.modulo(it, persona.id)) } }
        } else {
            Row(Modifier.height(IntrinsicSize.Min), Arrangement.spacedBy(10.dp)) {
                modulos.forEach { modulo ->
                    AccesoRapidoTile(modulo, Modifier.weight(1f).fillMaxHeight()) {
                        abrir(Ruta.modulo(modulo, persona.id))
                    }
                }
            }
        }
    }
}

@Composable
private fun PrimerosPasos(persona: Familiar, abrir: (Ruta) -> Unit) {
    val pendientes = listOf(
        "Completa la información médica de ${persona.nombre}" to Ruta.modulo(Modulo.fichaMedica, persona.id),
        "Invita a alguien a cuidar contigo" to Ruta.modulo(Modulo.redCuidado, null),
    )
    Column(Modifier.fillMaxWidth().tenue(20.dp).padding(16.dp), Arrangement.spacedBy(14.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f), Arrangement.spacedBy(2.dp)) {
                Titulo("Primeros pasos", Tipo.encabezado, peso = FontWeight.SemiBold)
                TextoSuave("1 de 3 completados", Tipo.nota)
            }
            BotonTexto("Ocultar", tipo = Tipo.nota, peso = FontWeight.SemiBold, color = Tema.colores.textoSuave) {
                Preferencias.primerosPasosOcultos = true
            }
        }
        BarraProgreso(1 / 3f)
        Column {
            Row(Modifier.heightIn(min = 48.dp), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
                Icono(Iconos.Listo, 24.dp, Tema.colores.verde, "Completado")
                Texto(
                    "Agrega a una persona a tu cuidado", Tipo.subtitulo, Modifier.weight(1f), FontWeight.SemiBold,
                    Tema.colores.textoSuave, tachado = true,
                )
            }
            pendientes.forEachIndexed { indice, (titulo, ruta) ->
                Row(
                    Modifier.fillMaxWidth().boton { abrir(ruta) }.heightIn(min = 48.dp),
                    Arrangement.spacedBy(12.dp),
                    Alignment.CenterVertically,
                ) {
                    Box(
                        Modifier.size(24.dp).border(1.5.dp, Tema.colores.marca, CircleShape), Alignment.Center,
                    ) { Texto("${indice + 2}", Tipo.pie, peso = FontWeight.Bold, color = Tema.colores.marca) }
                    Texto(titulo, Tipo.subtitulo, Modifier.weight(1f), FontWeight.SemiBold)
                    Icono(Iconos.Adelante, 22.dp, Tema.colores.iconoSuave)
                }
            }
        }
    }
}

@Composable
private fun EmergenciaSheet(persona: Familiar?, cerrar: () -> Unit, abrirFicha: () -> Unit) {
    val contexto = LocalContext.current
    /** Copias guardadas para cuando la lista de familiares no cargó (por ejemplo, sin red). */
    var guardadas by remember { mutableStateOf<List<FichaEmergencia>>(emptyList()) }
    var fichaAbierta by remember { mutableStateOf<FichaEmergencia?>(null) }
    var llamada by remember { mutableStateOf<Pair<String, String>?>(null) }
    LaunchedEffect(Unit) { guardadas = enDisco { FichasEmergenciaGuardadas.todas() } }
    VibrarAlCambiar(llamada)

    val veFicha = persona == null || Modulo.emergencia in persona.modulosVisibles
    val contactos = if (persona == null || !veFicha) emptyList() else
        guardadas.firstOrNull { it.familiarID == persona.id }?.contactos.orEmpty().filterNot { it.esPropio }.take(3)

    HojaInferior(cerrar) {
        Column(
            Modifier.verticalScroll(rememberScrollState()).padding(start = 24.dp, end = 24.dp, bottom = 24.dp),
            Arrangement.spacedBy(20.dp),
        ) {
            Box(Modifier.align(Alignment.End)) { BotonCerrar(accion = cerrar) }
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Titulo("¿Necesitas ayuda?")
                TextoSuave("Elige una opción. Antes de llamar te pediremos confirmar.")
            }
            Row(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(20.dp))
                    .background(Tema.colores.rojoSolido)
                    .boton { llamada = "¿Llamar a Cruz Roja al (81) 1477 1482?" to "8114771482" }
                    .heightIn(min = 80.dp)
                    .padding(20.dp),
                Arrangement.spacedBy(14.dp),
                Alignment.CenterVertically,
            ) {
                Icono(Iconos.Telefono, 32.dp, Color.White)
                Column(Modifier.weight(1f), Arrangement.spacedBy(2.dp)) {
                    Texto("Llamar a Cruz Roja", Tipo.titulo3, peso = FontWeight.Bold, color = Color.White)
                    Texto("(81) 1477 1482 · Ambulancias en Monterrey, N.L.", Tipo.subtitulo, color = Color.White)
                }
            }
            persona?.telefono?.let { telefono ->
                FilaOpcion(
                    Iconos.LlamadaSaliente, "Llamar a ${persona.nombre}", formatearTelefono(telefono), Modifier.tarjeta(),
                ) { llamada = "¿Llamar a ${persona.nombre}?" to telefono }
            }
            // RF-15: sus contactos de emergencia, desde la copia guardada (abre sin conexión).
            contactos.forEach { contacto ->
                FilaOpcion(
                    Iconos.PersonaCirculo, "Llamar a ${contacto.nombre}",
                    "${contacto.detalle} · ${formatearTelefono(contacto.telefono)}", Modifier.tarjeta(),
                ) { llamada = "¿Llamar a ${contacto.nombre}?" to contacto.telefono }
            }
            if (persona == null && guardadas.isNotEmpty()) {
                guardadas.forEach { ficha ->
                    FilaOpcion(
                        Modulo.emergencia.icono, "Ficha de emergencia de ${ficha.nombre}",
                        "Guardada en este teléfono. Abre sin conexión.", Modifier.tarjeta(),
                    ) { fichaAbierta = ficha }
                }
            } else if (veFicha) {
                FilaOpcion(
                    Modulo.emergencia.icono,
                    persona?.let { "Ficha de emergencia de ${it.nombre}" } ?: "Ficha de emergencia",
                    "Alergias, tipo de sangre, medicamentos y contactos. Abre sin conexión.",
                    Modifier.tarjeta(), accion = abrirFicha,
                )
            }
            Etiqueta(
                "CruzContigo no envía ambulancias ni llama de forma automática. Siempre eres tú quien confirma la llamada.",
                Iconos.Info, Tipo.nota, color = Tema.colores.textoSuave,
            )
        }
        llamada?.let { (pregunta, numero) ->
            DialogoConfirmar(pregunta, confirmar = "Llamar ahora", cerrar = { llamada = null }) {
                contexto.marcar(numero)
            }
        }
        fichaAbierta?.let { ficha ->
            HojaCompleta({ fichaAbierta = null }) {
                FichaEmergenciaView(ficha.familiarID) { fichaAbierta = null }
            }
        }
    }
}
