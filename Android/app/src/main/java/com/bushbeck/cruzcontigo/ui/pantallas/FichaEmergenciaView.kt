package com.bushbeck.cruzcontigo.ui.pantallas

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.bushbeck.cruzcontigo.model.*
import com.bushbeck.cruzcontigo.service.GeneradorQR
import com.bushbeck.cruzcontigo.service.marcar
import com.bushbeck.cruzcontigo.ui.componentes.*
import com.bushbeck.cruzcontigo.ui.tema.Tema
import com.bushbeck.cruzcontigo.ui.tema.Tipo
import com.bushbeck.cruzcontigo.viewmodel.Estado
import com.bushbeck.cruzcontigo.viewmodel.FichaEmergenciaViewModel
import java.util.UUID
import kotlinx.coroutines.launch

private val numerosFijos = listOf(
    ContactoEmergencia("Emergencias", "911", "911"),
    ContactoEmergencia("Cruz Roja", "(81) 1477 1482 · Ambulancias", "8114771482"),
)

@Composable
fun FichaEmergenciaView(familiarID: UUID, regresar: () -> Unit) {
    val contexto = LocalContext.current
    val alcance = rememberCoroutineScope()
    val familiar = LocalFamiliares.current.buscar(familiarID)
    val modelo = viewModel(key = "emergencia-$familiarID") { FichaEmergenciaViewModel(familiarID) }
    var llamada by remember { mutableStateOf<ContactoEmergencia?>(null) }
    var mostrarQR by remember { mutableStateOf(false) }
    var pedirConsentimiento by remember { mutableStateOf(false) }
    var editarContactos by remember { mutableStateOf(false) }
    // Se vuelve a intentar si la lista de familiares termina de cargar después.
    LaunchedEffect(familiar) { modelo.cargar(familiar) }
    VibrarAlCambiar(llamada)

    val estado = modelo.estado
    val ficha = modelo.ficha

    PantallaConRegreso(regresar) {
        when {
            estado is Estado.SinAcceso ->
                Mensaje(Iconos.Candado, "Ya no tienes acceso a esta ficha", estado.mensaje, Modifier.weight(1f))
            estado != Estado.Listo -> Cargando("Abriendo ficha…", Modifier.weight(1f))
            ficha == null -> Mensaje(
                Iconos.SinRed, "No hay una ficha guardada",
                "Abre esta ficha una vez con internet para tenerla disponible sin conexión.", Modifier.weight(1f),
            )
            else -> Desplazable(Modifier.weight(1f), actualizar = { modelo.cargar(familiar) }) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Texto("FICHA DE EMERGENCIA", Tipo.pie, peso = FontWeight.Bold, color = Tema.colores.marca)
                    Titulo(ficha.nombre, Tipo.titulo1)
                    ficha.edad?.let { TextoSuave("$it años", Tipo.titulo3) }
                }
                if (modelo.sinConexion) {
                    Etiqueta(
                        "Sin conexión. Datos guardados el ${ficha.actualizada.fechaHoraAbreviada}.", Iconos.SinRed,
                        Tipo.nota, Modifier.fillMaxWidth().tenue(12.dp).padding(12.dp), FontWeight.SemiBold,
                        Tema.colores.textoSuave,
                    )
                }
                TarjetaEmergencia(ficha.tipoSanguineo, ficha.alergias)
                if (ficha.enfermedades.isNotEmpty()) {
                    SeccionFicha("Enfermedades", Iconos.CorazonPulso) {
                        ficha.enfermedades.forEach { Texto(it.nombre, modifier = Modifier.padding(vertical = 4.dp)) }
                    }
                }
                if (ficha.medicamentos.isNotEmpty()) {
                    SeccionFicha("Medicamentos que toma", Iconos.Pastillas) {
                        ficha.medicamentos.forEach {
                            Column(
                                Modifier.semantics(mergeDescendants = true) {}.padding(vertical = 4.dp),
                                Arrangement.spacedBy(2.dp),
                            ) {
                                Texto(it.nombre, peso = FontWeight.SemiBold)
                                if (it.detalle.isNotEmpty()) TextoSuave(it.detalle, Tipo.pie)
                            }
                        }
                    }
                }
                ficha.observaciones?.let { SeccionFicha("Importante", Iconos.Alerta) { Texto(it) } }

                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Etiqueta("Llamar", Iconos.Telefono)
                    (ficha.contactos + numerosFijos).forEach { contacto ->
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .tarjeta(14.dp)
                                .boton(etiqueta = "llamar; se pide confirmación") { llamada = contacto }
                                .heightIn(min = 56.dp)
                                .padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(Modifier.weight(1f), Arrangement.spacedBy(2.dp)) {
                                Texto(contacto.nombre, peso = FontWeight.SemiBold)
                                TextoSuave(contacto.detalle, Tipo.pie)
                            }
                            Icono(Iconos.LlamadaSaliente)
                        }
                    }
                    if (familiar != null && familiar.puedeEditar && !modelo.sinConexion) {
                        BotonTexto("Cambiar contactos de emergencia", Modifier.fillMaxWidth()) { editarContactos = true }
                    }
                }

                val gestiona = familiar?.puedeGestionarAccesos == true && !modelo.sinConexion
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (ficha.qrConsentido) {
                        BotonPrincipal("Mostrar código QR") { mostrarQR = true }
                        if (gestiona) {
                            BotonTexto(
                                "Dejar de mostrar el código QR", Modifier.fillMaxWidth(),
                                habilitado = !modelo.procesandoQR,
                            ) { alcance.launch { modelo.cambiarQR(false, familiar) } }
                        }
                    } else if (gestiona) {
                        BotonTenue(
                            "Permitir código QR", icono = Iconos.QR, habilitado = !modelo.procesandoQR,
                        ) { pedirConsentimiento = true }
                    } else {
                        Etiqueta(
                            "El código QR solo aparece si la persona titular lo permite.", Iconos.QR, Tipo.nota,
                            color = Tema.colores.textoSuave,
                        )
                    }
                }
            }
        }
    }

    llamada?.let { contacto ->
        DialogoConfirmar(
            "¿Llamar a ${contacto.nombre}?", confirmar = "Llamar al ${contacto.telefono}",
            cerrar = { llamada = null },
        ) { contexto.marcar(contacto.telefono) }
    }
    if (mostrarQR && ficha != null) CodigoQRHoja(ficha) { mostrarQR = false }
    if (pedirConsentimiento) {
        ConsentimientoQRHoja(familiar?.nombre.orEmpty(), modelo.errorQR, { modelo.errorQR = null }, {
            modelo.cambiarQR(true, familiar)
        }) { pedirConsentimiento = false }
    } else {
        DialogoAviso("No se pudo cambiar el código QR", modelo.errorQR) { modelo.errorQR = null }
    }
    if (editarContactos && familiar != null) {
        ContactosEmergenciaView(familiar.id, familiar.nombre, familiar.puedeEditar) {
            editarContactos = false
            alcance.launch { modelo.cargar(familiar) }
        }
    }
}

@Composable
private fun CodigoQRHoja(ficha: FichaEmergencia, cerrar: () -> Unit) {
    val imagen = remember(ficha) { GeneradorQR.imagen(ficha.textoQR)?.asImageBitmap() }
    HojaCompleta(cerrar) {
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(24.dp),
            Arrangement.spacedBy(20.dp), Alignment.CenterHorizontally,
        ) {
            BotonTexto("Cerrar", Modifier.align(Alignment.End), Tipo.cuerpo, accion = cerrar)
            Titulo(ficha.nombre, Tipo.titulo2, alinear = TextAlign.Center)
            if (imagen != null) {
                Image(
                    imagen, "Código QR con la ficha de emergencia de ${ficha.nombre}",
                    Modifier
                        .widthIn(max = 420.dp)
                        .fillMaxWidth()
                        .aspectRatio(1f)
                        .clip(RoundedCornerShape(16.dp))
                        .background(Color.White)
                        .padding(16.dp),
                    filterQuality = FilterQuality.None,
                )
            }
            TextoSuave(
                "Los paramédicos pueden leerlo con la cámara de su teléfono, sin internet.",
                alinear = TextAlign.Center,
            )
        }
    }
}

@Composable
private fun ConsentimientoQRHoja(
    nombre: String, error: String?, limpiarError: () -> Unit, confirmar: suspend () -> Boolean, cerrar: () -> Unit,
) {
    val alcance = rememberCoroutineScope()
    var acepta by remember { mutableStateOf(false) }
    var guardando by remember { mutableStateOf(false) }
    HojaCompleta({ if (!guardando) cerrar() }) {
        BarraHoja("Código QR", puedeCancelar = !guardando, alCancelar = cerrar)
        Desplazable(Modifier.weight(1f)) {
            Titulo("¿Permitir el código QR?", Tipo.titulo2)
            Texto(
                "El código QR muestra la ficha de emergencia de ${nombre.ifEmpty { "esta persona" }} a quien lo lea " +
                    "con su cámara, sin necesidad de la app. Úselo solo con personal de emergencias.",
            )
            AvisoPrivacidadCard("Leí el aviso y permito mostrar el código QR.", acepta) { acepta = it }
        }
        BotonPrincipal(
            if (guardando) "Guardando…" else "Permitir código QR", Modifier.padding(24.dp, 12.dp),
            habilitado = acepta && !guardando,
        ) {
            alcance.launch {
                guardando = true
                val listo = confirmar()
                guardando = false
                if (listo) cerrar()
            }
        }
        DialogoAviso("No se pudo cambiar el código QR", error, limpiarError)
    }
}
