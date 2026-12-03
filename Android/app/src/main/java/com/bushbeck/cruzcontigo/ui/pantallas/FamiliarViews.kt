package com.bushbeck.cruzcontigo.ui.pantallas

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.bushbeck.cruzcontigo.model.*
import com.bushbeck.cruzcontigo.service.marcar
import com.bushbeck.cruzcontigo.ui.componentes.*
import com.bushbeck.cruzcontigo.ui.tema.Tema
import com.bushbeck.cruzcontigo.ui.tema.Tipo
import java.time.LocalDate
import java.util.UUID
import kotlinx.coroutines.launch

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun FamiliarDetailView(id: UUID, abrir: (Ruta) -> Unit, regresar: () -> Unit) {
    val store = LocalFamiliares.current
    val contexto = LocalContext.current
    val alcance = rememberCoroutineScope()
    val familiar = store.buscar(id)
    var editando by remember { mutableStateOf(false) }
    var confirmar by remember { mutableStateOf(false) }
    var eliminando by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    PantallaConRegreso(regresar, {
        if (familiar?.puedeEditar == true) BotonTexto("Editar", tipo = Tipo.cuerpo) { editando = true }
    }) {
        if (familiar == null) {
            Mensaje(Iconos.Persona, "Este perfil ya no existe.", modifier = Modifier.weight(1f))
        } else {
            Desplazable(Modifier.weight(1f), espacio = 24.dp) {
                Column(Modifier.fillMaxWidth(), Arrangement.spacedBy(12.dp), Alignment.CenterHorizontally) {
                    FamiliarAvatar(familiar, 96.dp)
                    Titulo(familiar.nombreCompleto, Tipo.titulo1, alinear = TextAlign.Center)
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        InfoChip(familiar.parentesco.titulo, Iconos.Corazon)
                        InfoChip(familiar.tipoCuidado.titulo, familiar.tipoCuidado.icono)
                    }
                    familiar.telefono?.let { tel ->
                        BotonTexto(
                            "Llamar a ${familiar.nombre}", Modifier.tenue(24.dp).padding(horizontal = 14.dp),
                            icono = Iconos.Telefono,
                        ) { contexto.marcar(tel) }
                    }
                }
                Column(Modifier.tarjeta(fondo = Color.Transparent).padding(vertical = 4.dp)) {
                    FilaDato(
                        Iconos.Calendario, "Fecha de nacimiento",
                        "${familiar.fechaNacimiento.fechaLarga} · ${familiar.edad} años",
                    )
                    Separador(52.dp)
                    FilaDato(Iconos.Telefono, "Teléfono", familiar.telefono?.let(::formatearTelefono) ?: "Sin registrar")
                    familiar.notas?.let {
                        Separador(52.dp)
                        FilaDato(Iconos.Nota, "Notas", it)
                    }
                }
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    SeccionHeader("Su cuidado")
                    ListaModulos(familiar.modulosVisibles) { abrir(Ruta.modulo(it, familiar.id)) }
                }
                if (!familiar.esProfesional) {
                    BotonTexto(
                        "Eliminar perfil", Modifier.fillMaxWidth(), icono = Iconos.Eliminar, habilitado = !eliminando,
                    ) { confirmar = true }
                }
            }
        }
    }

    if (familiar != null && editando) EditFamiliarView(familiar) { editando = false }
    if (familiar != null && confirmar) {
        DialogoConfirmar(
            "¿Eliminar a ${familiar.nombre}?", "Se borrará su perfil y no se podrá recuperar.", "Eliminar perfil",
            cerrar = { confirmar = false },
        ) {
            alcance.launch {
                eliminando = true
                error = store.eliminar(familiar)
                eliminando = false
                if (error == null) regresar()
            }
        }
    }
    DialogoAviso("No se pudo eliminar", error) { error = null }
}

@Composable
private fun EditFamiliarView(familiar: Familiar, cerrar: () -> Unit) {
    val store = LocalFamiliares.current
    val alcance = rememberCoroutineScope()
    var draft by remember {
        mutableStateOf(
            FamiliarDraft(
                nombre = familiar.nombre, apellidos = familiar.apellidos,
                parentesco = familiar.parentesco, tipoCuidado = familiar.tipoCuidado,
                telefono = familiar.telefono.orEmpty(), notas = familiar.notas.orEmpty(),
            ),
        )
    }
    var fecha by remember { mutableStateOf(familiar.fechaNacimiento.dia) }
    var guardando by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    fun guardar() {
        val completo = draft.copy(dia = "${fecha.dayOfMonth}", mes = fecha.monthValue, anio = "${fecha.year}")
        val nuevo = completo.construir()
        if (nuevo == null) {
            error = completo.errores.values.joinToString("\n")
            return
        }
        alcance.launch {
            guardando = true
            error = store.actualizar(
                familiar.copy(
                    nombre = nuevo.nombre, apellidos = nuevo.apellidos, fechaNacimiento = nuevo.fechaNacimiento,
                    parentesco = nuevo.parentesco, tipoCuidado = nuevo.tipoCuidado,
                    telefono = nuevo.telefono, notas = nuevo.notas,
                ),
            )
            guardando = false
            if (error == null) cerrar()
        }
    }

    HojaCompleta({ if (!guardando) cerrar() }, agrupada = true) {
        BarraHoja(
            "Editar perfil", confirmar = "Guardar", puedeCancelar = !guardando, puedeConfirmar = !guardando,
            alCancelar = cerrar, alConfirmar = ::guardar,
        )
        Column(Modifier.verticalScroll(rememberScrollState()).padding(16.dp), Arrangement.spacedBy(24.dp)) {
            SeccionForm("Datos personales") {
                CampoForm("Nombre(s)", draft.nombre) { draft = draft.copy(nombre = it) }
                CampoForm("Apellidos", draft.apellidos) { draft = draft.copy(apellidos = it) }
                FilaForm(ultima = true) {
                    val hoy = LocalDate.now()
                    SelectorFecha("Fecha de nacimiento", fecha, hoy.minusYears(120), hoy) { fecha = it }
                }
            }
            SeccionForm("Cuidado") {
                SelectorForm("Parentesco", Parentesco.entries.map { it to it.titulo }, draft.parentesco) {
                    draft = draft.copy(parentesco = it)
                }
                SelectorForm("Tipo de cuidado", TipoCuidado.entries.map { it to it.titulo }, draft.tipoCuidado) {
                    draft = draft.copy(tipoCuidado = it)
                }
                CampoForm("Teléfono (10 dígitos)", draft.telefono, ultima = true, teclado = KeyboardType.Phone) {
                    draft = draft.copy(telefono = it)
                }
            }
        }
        DialogoAviso("No se pudo guardar", error) { error = null }
    }
}
