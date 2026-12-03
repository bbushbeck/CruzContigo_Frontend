package com.bushbeck.cruzcontigo.ui.pantallas

import android.content.ClipData
import android.content.Intent
import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.layout.*
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewModelScope
import com.bushbeck.cruzcontigo.model.Modulo
import com.bushbeck.cruzcontigo.service.*
import com.bushbeck.cruzcontigo.ui.componentes.*
import com.bushbeck.cruzcontigo.ui.tema.Preferencias
import com.bushbeck.cruzcontigo.ui.tema.Tema
import com.bushbeck.cruzcontigo.ui.tema.Tipo
import java.io.File
import kotlinx.coroutines.launch

@Composable
fun PersonasView(abrir: (Ruta) -> Unit) {
    val store = LocalFamiliares.current
    val total = store.familiares.size
    Desplazable(horizontal = 20.dp, arriba = 8.dp, actualizar = store::cargar) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Titulo("Personas", modifier = Modifier.weight(1f))
            BotonTexto("Agregar", icono = Iconos.Mas) { abrir(Ruta.AgregarFamiliar) }
        }
        if (total == 0) {
            EstadoVacioFamiliares { abrir(Ruta.AgregarFamiliar) }
        } else {
            TextoSuave("$total persona${if (total == 1) "" else "s"} a tu cuidado", Tipo.subtitulo)
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                store.familiares.forEach { FamiliarCard(it) { abrir(Ruta.perfil(it.id)) } }
            }
        }
    }
}

@Composable
fun MasView(abrir: (Ruta) -> Unit) {
    val auth = LocalAuth.current
    val contexto = LocalContext.current
    val actividad = LocalActivity.current
    val alcance = rememberCoroutineScope()
    var confirmarCierre by remember { mutableStateOf(false) }
    var confirmarEliminacion by remember { mutableStateOf(false) }
    var cambiarRol by remember { mutableStateOf(false) }
    var procesando by remember { mutableStateOf(false) }
    var archivo by remember { mutableStateOf<File?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    val hayBiometria = remember { actividad?.let { Biometria.disponible(it) } == true }

    fun procesar(operacion: suspend () -> Unit) {
        if (procesando) return
        alcance.launch {
            procesando = true
            try {
                intentar { operacion() }.onFailure { error = it.mensaje }
            } finally {
                procesando = false
            }
        }
    }

    // En el alcance del ViewModel: esta pantalla desaparece al salir de la cuenta.
    fun salir() = auth.viewModelScope.launch {
        auth.cerrarSesion()
        Preferencias.onboardingCompletado = false
    }

    Desplazable(horizontal = 20.dp, arriba = 8.dp) {
        Titulo("Más")
        ListaModulos(Modulo.generales) { abrir(Ruta.modulo(it, null)) }

        // RNF-01: bloqueo local con biometría o PIN del teléfono.
        if (hayBiometria) {
            FilaInterruptor(
                Preferencias.bloqueoBiometrico, { Preferencias.bloqueoBiometrico = it },
                Modifier.tarjeta(16.dp).padding(horizontal = 16.dp, vertical = 4.dp),
            ) { Etiqueta("Bloqueo con biometría o PIN", Iconos.Escudo) }
        }

        Row(
            Modifier
                .fillMaxWidth()
                .tarjeta(16.dp)
                .boton { cambiarRol = true }
                .heightIn(min = 52.dp)
                .padding(horizontal = 16.dp, vertical = 6.dp),
            Arrangement.spacedBy(8.dp),
            Alignment.CenterVertically,
        ) {
            Etiqueta("Tipo de cuenta", Iconos.PersonaCirculo, modifier = Modifier.weight(1f))
            TextoSuave(Preferencias.rol.titulo, Tipo.subtitulo)
            Icono(Iconos.Adelante, 20.dp, Tema.colores.textoSuave)
        }

        Column(Modifier.fillMaxWidth().tarjeta(16.dp).padding(bottom = 8.dp)) {
            TextoSuave(
                "Tus datos (ARCO)", Tipo.pie, Modifier.padding(start = 16.dp, end = 16.dp, top = 16.dp),
                peso = FontWeight.Bold,
            )
            Row(
                Modifier
                    .fillMaxWidth()
                    .boton(!procesando) {
                        procesar {
                            val datos = CuentaService.descargarDatos()
                            archivo = enDisco {
                                ArchivosTemporales.nuevo("compartidos", "mis-datos-cruzcontigo.json")
                                    .apply { writeText(datos) }
                            }
                        }
                    }
                    .heightIn(min = 52.dp)
                    .padding(horizontal = 16.dp),
                Arrangement.spacedBy(8.dp),
                Alignment.CenterVertically,
            ) {
                Etiqueta("Descargar mis datos", Iconos.Descargar, modifier = Modifier.weight(1f))
                val listo = archivo
                if (listo != null) {
                    BotonTexto("Compartir", icono = Iconos.Compartir) {
                        val uri = ArchivosTemporales.uri(contexto, listo)
                        val enviar = Intent(Intent.ACTION_SEND).setType("application/json")
                            .putExtra(Intent.EXTRA_STREAM, uri)
                            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                        enviar.clipData = ClipData.newRawUri(null, uri)
                        contexto.abrirExterna(Intent.createChooser(enviar, null), "No hay una app para compartir.")
                    }
                } else if (procesando) {
                    CircularProgressIndicator(Modifier.size(22.dp), strokeWidth = 2.dp)
                }
            }
            Separador(16.dp)
            Box(
                Modifier
                    .fillMaxWidth()
                    .boton(!procesando) { confirmarEliminacion = true }
                    .heightIn(min = 52.dp)
                    .padding(horizontal = 16.dp),
                Alignment.CenterStart,
            ) { Etiqueta("Eliminar mi cuenta y mis datos", Iconos.Eliminar, color = Tema.colores.marca) }
        }

        Box(
            Modifier.fillMaxWidth().tarjeta(16.dp).boton { confirmarCierre = true }.heightIn(min = 52.dp),
            Alignment.Center,
        ) { Etiqueta("Cerrar sesión", Iconos.Salir, color = Tema.colores.marca) }
        NotaProtegida()
    }

    if (cambiarRol) CambiarRolView { cambiarRol = false }
    if (confirmarCierre) {
        DialogoConfirmar(
            "¿Cerrar sesión?", "Tendrás que verificar tu número de nuevo para entrar.", "Cerrar sesión",
            cerrar = { confirmarCierre = false },
        ) { salir() }
    }
    if (confirmarEliminacion) {
        DialogoConfirmar(
            "¿Eliminar tu cuenta?",
            "Se eliminarán tus datos de forma definitiva y no podrás recuperarlos. Esta acción queda registrada.",
            "Eliminar definitivamente",
            cerrar = { confirmarEliminacion = false },
        ) {
            procesar {
                CuentaService.eliminarCuenta()
                salir()
            }
        }
    }
    DialogoAviso("No se pudo completar", error) { error = null }
}

@Composable
fun ModuloPendienteView(modulo: Modulo, regresar: () -> Unit) = PantallaConRegreso(regresar) {
    Column(
        Modifier.weight(1f).fillMaxWidth().padding(horizontal = 32.dp),
        Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
        Alignment.CenterHorizontally,
    ) {
        Icono(modulo.icono, 60.dp)
        Titulo(modulo.titulo, Tipo.titulo1, alinear = TextAlign.Center)
        TextoSuave(modulo.subtitulo, alinear = TextAlign.Center)
        InfoChip("Próximamente · Sprint ${modulo.sprint}", Iconos.Herramienta)
    }
}
