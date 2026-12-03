package com.bushbeck.cruzcontigo.ui.pantallas

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.bushbeck.cruzcontigo.model.*
import com.bushbeck.cruzcontigo.service.AppConfig
import com.bushbeck.cruzcontigo.service.SincronizadorFichaEmergencia
import com.bushbeck.cruzcontigo.service.intentar
import com.bushbeck.cruzcontigo.ui.componentes.*
import com.bushbeck.cruzcontigo.ui.tema.Tema
import com.bushbeck.cruzcontigo.ui.tema.Tipo
import com.bushbeck.cruzcontigo.viewmodel.Estado
import com.bushbeck.cruzcontigo.viewmodel.FichaMedicaViewModel
import java.util.UUID
import kotlinx.coroutines.launch

@Composable
fun FichaMedicaView(familiarID: UUID, regresar: () -> Unit) {
    val store = LocalFamiliares.current
    val alcance = rememberCoroutineScope()
    val modelo = viewModel { FichaMedicaViewModel(familiarID) }
    val familiar = store.buscar(familiarID)
    val puedeEditar = familiar?.puedeEditar == true
    val veDocumentos = familiar?.esProfesional != true
    var editando by remember { mutableStateOf(false) }
    var documentos by remember { mutableStateOf(false) }
    var accesos by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { modelo.cargar() }

    val estado = modelo.estado
    val ficha = modelo.ficha
    val nombre = familiar?.nombre.orEmpty()

    PantallaConRegreso(regresar, {
        if (estado == Estado.Listo) {
            if (familiar?.puedeGestionarAccesos == true && AppConfig.apiBaseURL != null) {
                BotonMenu(
                    Iconos.MasOpciones, "Más opciones",
                    listOf(OpcionMenu("Quién puede verla", Iconos.PersonaLlave) { accesos = true }),
                )
            }
            if (ficha != null && puedeEditar) {
                BotonTexto("Editar", Modifier.tenue(12.dp).padding(horizontal = 10.dp), icono = Iconos.Editar) {
                    editando = true
                }
            }
        }
    }) {
        when {
            estado is Estado.Error ->
                EstadoErrorView(estado.mensaje, Modifier.weight(1f)) { alcance.launch { modelo.cargar() } }
            estado is Estado.SinAcceso -> Column(
                Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 24.dp, vertical = 32.dp),
                Arrangement.spacedBy(24.dp, Alignment.CenterVertically),
            ) {
                Mensaje(Iconos.Candado, "Ya no tienes acceso a esta ficha", estado.mensaje)
                BotonPrincipal("Volver") {
                    alcance.launch {
                        store.cargar()
                        regresar()
                    }
                }
            }
            estado != Estado.Listo -> Cargando("Cargando ficha…", Modifier.weight(1f))
            ficha == null -> Desplazable(Modifier.weight(1f), espacio = 24.dp) {
                TituloFicha(familiar)
                Column(
                    Modifier.fillMaxWidth().padding(8.dp, 48.dp), Arrangement.spacedBy(14.dp),
                    Alignment.CenterHorizontally,
                ) {
                    Icono(Iconos.CorazonPulso, 60.dp)
                    Titulo("Aún no tiene ficha médica", Tipo.titulo3, alinear = TextAlign.Center)
                    TextoSuave(
                        "Son 3 preguntas: tipo de sangre, alergias y enfermedades. Sirven para que un médico le atienda rápido en una emergencia.",
                        alinear = TextAlign.Center,
                    )
                }
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (puedeEditar) BotonPrincipal("Empezar") { editando = true }
                    if (veDocumentos) {
                        BotonTexto("Ver documentos médicos", Modifier.fillMaxWidth(), Tipo.encabezado) {
                            documentos = true
                        }
                    }
                }
            }
            else -> Desplazable(Modifier.weight(1f)) {
                TituloFicha(familiar)
                if (familiar?.esProfesional == true) {
                    Etiqueta(
                        "Acceso profesional de solo lectura. Esta consulta queda registrada y la persona titular puede verla.",
                        Iconos.Medico, Tipo.nota, Modifier.fillMaxWidth().tenue().padding(14.dp),
                        color = Tema.colores.textoSuave,
                    )
                }
                TarjetaEmergencia(ficha.tipoSanguineo, ficha.alergias)
                if (puedeEditar && ficha.datosPendientes.isNotEmpty()) {
                    Row(
                        Modifier.fillMaxWidth().tenue().boton { editando = true }.padding(14.dp),
                        Arrangement.spacedBy(12.dp), Alignment.CenterVertically,
                    ) {
                        Icono(Iconos.Error)
                        Column(Modifier.weight(1f), Arrangement.spacedBy(2.dp)) {
                            Texto(
                                "Falta: ${ficha.datosPendientes.joinToString(", ")}", Tipo.subtitulo,
                                peso = FontWeight.SemiBold,
                            )
                            Texto("Completar", Tipo.subtitulo, peso = FontWeight.Bold, color = Tema.colores.marca)
                        }
                    }
                }
                if (ficha.enfermedades.isNotEmpty()) {
                    SeccionFicha("Enfermedades", Iconos.CorazonPulso) {
                        ficha.enfermedades.forEach { enfermedad ->
                            Column(Modifier.padding(vertical = 6.dp), Arrangement.spacedBy(2.dp)) {
                                Texto(enfermedad.nombre)
                                enfermedad.notas?.let { TextoSuave(it, Tipo.pie) }
                            }
                        }
                    }
                }
                if (ficha.tieneDetalles) MasDetalles(ficha)
                if (veDocumentos) BotonTenue("Recetas y estudios", icono = Iconos.Carpeta) { documentos = true }
                TextoSuave(
                    "Actualizada el ${ficha.ultimaActualizacion.fechaHoraLarga}", Tipo.nota,
                    Modifier.fillMaxWidth(), TextAlign.Center,
                )
            }
        }
    }

    if (editando) {
        EditFichaMedicaView(modelo.borrador, nombre, { editando = false }) { nueva ->
            val error = modelo.guardar(nueva)
            if (error == null && familiar != null && !familiar.esProfesional) {
                // La copia sin conexión (HU-19) refleja el cambio de inmediato.
                intentar { SincronizadorFichaEmergencia.sincronizar(familiar) }
            }
            error
        }
    }
    if (documentos) DocumentosMedicosView(familiarID, puedeEditar) { documentos = false }
    if (accesos) AccesosFichaView(familiarID, nombre) { accesos = false }
}

@Composable
private fun TituloFicha(familiar: Familiar?) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Texto("FICHA MÉDICA", Tipo.pie, peso = FontWeight.Bold, color = Tema.colores.marca)
        Titulo(familiar?.nombreCompleto ?: "Familiar", Tipo.titulo1)
    }
}

@Composable
private fun MasDetalles(ficha: FichaMedica) {
    var abierto by rememberSaveable { mutableStateOf(false) }
    Column(Modifier.fillMaxWidth().tarjeta(18.dp)) {
        Row(
            Modifier
                .fillMaxWidth()
                .boton { abierto = !abierto }
                .semantics { stateDescription = if (abierto) "Desplegado" else "Plegado" }
                .heightIn(min = 56.dp)
                .padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Etiqueta("Más detalles", Iconos.Detalles, modifier = Modifier.weight(1f))
            Icono(if (abierto) Iconos.Plegar else Iconos.Bajar, 22.dp)
        }
        if (abierto) {
            Column(Modifier.padding(start = 16.dp, end = 16.dp, bottom = 16.dp), Arrangement.spacedBy(14.dp)) {
                listOf(
                    "Su doctor" to ficha.medicoTratante,
                    "Dónde se atiende" to ficha.institucionSalud,
                    "Operaciones o enfermedades pasadas" to ficha.antecedentes,
                    "Algo más que deba saber un médico" to ficha.observaciones,
                ).forEach { (titulo, valor) ->
                    if (valor != null) {
                        Column(Modifier.semantics(mergeDescendants = true) {}, Arrangement.spacedBy(2.dp)) {
                            TextoSuave(titulo, Tipo.pie)
                            Texto(valor)
                        }
                    }
                }
            }
        }
    }
}

/** Lo primero que necesita un paramédico: sangre y alergias, con las peligrosas arriba. */
@Composable
fun TarjetaEmergencia(tipoSanguineo: TipoSanguineo?, alergias: List<Alergia>) {
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(Tema.colores.rojoSolido)
            .padding(18.dp),
        Arrangement.spacedBy(16.dp),
    ) {
        val blanco = Color.White
        Row(
            Modifier.semantics(mergeDescendants = true) {},
            Arrangement.spacedBy(14.dp), Alignment.CenterVertically,
        ) {
            Icono(Iconos.Gota, 34.dp, blanco)
            Column {
                Texto("Tipo de sangre", Tipo.subtitulo, peso = FontWeight.SemiBold, color = blanco)
                Texto(tipoSanguineo?.titulo ?: "No lo sé", Tipo.titulo0, peso = FontWeight.Bold, color = blanco)
            }
        }
        Box(Modifier.fillMaxWidth().height(1.dp).background(blanco.copy(alpha = 0.4f)))
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Texto("Alergias", Tipo.subtitulo, peso = FontWeight.SemiBold, color = blanco)
            if (alergias.isEmpty()) {
                Texto("Sin alergias conocidas", Tipo.titulo3, peso = FontWeight.Bold, color = blanco)
            }
            alergias.sortedByDescending { it.severidad == Severidad.grave }.forEach { alergia ->
                val grave = alergia.severidad == Severidad.grave
                Row(
                    Modifier.fillMaxWidth().semantics(mergeDescendants = true) {},
                    Arrangement.spacedBy(8.dp), Alignment.CenterVertically,
                ) {
                    if (grave) Icono(Iconos.Alerta, 22.dp, blanco)
                    Texto(alergia.nombre, Tipo.titulo3, Modifier.weight(1f), FontWeight.Bold, blanco)
                    Texto(
                        alergia.severidad.titulo, Tipo.pie,
                        Modifier
                            .clip(CircleShape)
                            .background(blanco.copy(alpha = if (grave) 0.35f else 0.2f))
                            .padding(horizontal = 10.dp, vertical = 4.dp),
                        FontWeight.Bold, blanco,
                    )
                }
            }
        }
    }
}
