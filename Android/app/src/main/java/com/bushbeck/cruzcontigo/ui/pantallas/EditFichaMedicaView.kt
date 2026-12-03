package com.bushbeck.cruzcontigo.ui.pantallas

import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.bushbeck.cruzcontigo.model.FichaMedica
import com.bushbeck.cruzcontigo.model.Severidad
import com.bushbeck.cruzcontigo.ui.componentes.*
import com.bushbeck.cruzcontigo.ui.tema.Tema
import com.bushbeck.cruzcontigo.ui.tema.Tipo
import com.bushbeck.cruzcontigo.viewmodel.EditFichaMedicaViewModel
import com.bushbeck.cruzcontigo.viewmodel.EditFichaMedicaViewModel.Paso
import androidx.compose.foundation.selection.toggleable
import kotlinx.coroutines.launch

@Composable
fun EditFichaMedicaView(
    ficha: FichaMedica, nombre: String, cerrar: () -> Unit, guardar: suspend (FichaMedica) -> String?,
) {
    val alcance = rememberCoroutineScope()
    val modelo = remember { EditFichaMedicaViewModel(ficha, guardar) }
    var confirmar by remember { mutableStateOf(false) }
    val persona = nombre.ifEmpty { "esta persona" }
    val tiene = if (nombre.isEmpty()) "Tiene" else "$nombre tiene"

    fun salir() {
        if (modelo.guardando) return
        if (modelo.hayCambios) confirmar = true else cerrar()
    }

    fun guardarFicha() {
        alcance.launch { if (modelo.guardar()) cerrar() }
    }

    HojaCompleta(::salir) {
        BarraHoja(
            "Paso ${modelo.numeroPaso} de ${Paso.entries.size}",
            // Al editar una ficha existente se puede guardar desde cualquier paso.
            confirmar = if (modelo.esNueva) null else "Guardar",
            puedeCancelar = !modelo.guardando, puedeConfirmar = !modelo.guardando,
            alCancelar = ::salir, alConfirmar = ::guardarFicha,
        )
        BarraProgreso(modelo.progreso, Modifier.padding(horizontal = 24.dp, vertical = 8.dp))

        key(modelo.paso) {
            Desplazable(Modifier.weight(1f), arriba = 12.dp) {
                when (modelo.paso) {
                    Paso.sangre -> {
                        Pregunta(
                            "¿Cuál es el tipo de sangre de $persona?",
                            "Viene en estudios de laboratorio o en la credencial de donador. Si no lo sabe, elija «No lo sé».",
                            Tipo.titulo2,
                        )
                        ChipSelector(
                            EditFichaMedicaViewModel.tiposSangre, modelo.ficha.tipoSanguineo, { it.titulo },
                        ) { modelo.ficha = modelo.ficha.copy(tipoSanguineo = it) }
                    }
                    Paso.alergias -> {
                        Pregunta("¿$tiene alguna alergia?", "A medicinas, alimentos u otras cosas.", Tipo.titulo2)
                        SiNo(modelo.tieneAlergias) { modelo.tieneAlergias = it }
                        if (modelo.tieneAlergias == true) {
                            Texto("Toque las que tenga:", Tipo.encabezado)
                            ChipsMultiples(modelo.opcionesAlergia, modelo::tieneAlergia, modelo::alternarAlergia)
                            CampoOtra(
                                "¿Otra alergia?", modelo.otraAlergia, { modelo.otraAlergia = it },
                                modelo::agregarOtraAlergia,
                            )
                            if (modelo.ficha.alergias.isNotEmpty()) {
                                Texto("¿Qué le pasa con cada una?", Tipo.encabezado)
                                modelo.ficha.alergias.forEach { alergia ->
                                    Column(Modifier.fillMaxWidth().tarjeta(14.dp).padding(vertical = 8.dp)) {
                                        Texto(
                                            alergia.nombre, modifier = Modifier.padding(horizontal = 16.dp),
                                            peso = FontWeight.SemiBold,
                                        )
                                        SelectorSeveridad(alergia.nombre, alergia.severidad) {
                                            modelo.cambiarSeveridad(alergia, it)
                                        }
                                    }
                                }
                            }
                        }
                    }
                    Paso.enfermedades -> {
                        Pregunta(
                            "¿$tiene alguna enfermedad?",
                            "Enfermedades que tiene ahora y requieren cuidado o medicinas.", Tipo.titulo2,
                        )
                        SiNo(modelo.tieneEnfermedades) { modelo.tieneEnfermedades = it }
                        if (modelo.tieneEnfermedades == true) {
                            Texto("Toque las que tenga:", Tipo.encabezado)
                            ChipsMultiples(
                                modelo.opcionesEnfermedad, modelo::tieneEnfermedad, modelo::alternarEnfermedad,
                            )
                            CampoOtra(
                                "¿Otra enfermedad?", modelo.otraEnfermedad, { modelo.otraEnfermedad = it },
                                modelo::agregarOtraEnfermedad,
                            )
                        }
                    }
                    Paso.detalles -> PasoDetalles(modelo)
                }
            }
        }

        Column(Modifier.padding(horizontal = 24.dp, vertical = 12.dp), Arrangement.spacedBy(10.dp)) {
            if (modelo.mostrarError) MensajeError(modelo.errorPaso)
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                if (modelo.paso != Paso.sangre) {
                    BotonTenue("Atrás", Modifier.weight(0.5f).heightIn(min = 56.dp), accion = modelo::atras)
                }
                if (modelo.esUltimoPaso) {
                    BotonPrincipal(
                        if (modelo.guardando) "Guardando…" else "Guardar ficha", Modifier.weight(1f),
                        habilitado = !modelo.guardando, accion = ::guardarFicha,
                    )
                } else {
                    BotonPrincipal("Siguiente", Modifier.weight(1f)) { modelo.siguiente() }
                }
            }
        }

        if (confirmar) {
            DialogoConfirmar(
                "¿Salir sin guardar?", "Se perderán los cambios que hizo.", "Salir sin guardar", "Seguir editando",
                { confirmar = false }, cerrar,
            )
        }
        DialogoAviso("No se pudo guardar", modelo.errorGuardado) { modelo.errorGuardado = null }
    }
}

@Composable
private fun PasoDetalles(modelo: EditFichaMedicaViewModel) {
    Pregunta("Más detalles", "Todo es opcional. Puede dejarlo en blanco y completarlo después.", Tipo.titulo2)
    GrupoCampo("¿Quién es su doctor?", error = modelo.errorMedico) {
        CampoBorde(
            modelo.medicoTratante, { modelo.medicoTratante = it }, "Nombre del doctor o doctora",
            etiqueta = "¿Quién es su doctor?", error = modelo.errorMedico,
        )
    }
    GrupoCampo("¿Dónde se atiende?", error = modelo.errorInstitucion) {
        ChipsMultiples(EditFichaMedicaViewModel.instituciones, { it == modelo.institucionSalud }) {
            modelo.institucionSalud = if (modelo.institucionSalud == it) "" else it
        }
        CampoBorde(
            modelo.institucionSalud, { modelo.institucionSalud = it }, "U otro lugar",
            etiqueta = "Otro lugar donde se atiende", error = modelo.errorInstitucion,
        )
    }
    GrupoCampo("¿Le han operado o ha tenido enfermedades importantes?", error = modelo.errorAntecedentes) {
        CampoBorde(
            modelo.antecedentes, { modelo.antecedentes = it }, "Ej. Operación de cadera en 2020",
            etiqueta = "Operaciones o enfermedades importantes", error = modelo.errorAntecedentes, lineas = 3..6,
        )
    }
    GrupoCampo("¿Algo más que deba saber un médico?", error = modelo.errorObservaciones) {
        CampoBorde(
            modelo.observaciones, { modelo.observaciones = it }, "Ej. Usa marcapasos, lentes o una dieta especial",
            etiqueta = "Algo más que deba saber un médico", error = modelo.errorObservaciones, lineas = 3..6,
        )
    }
}

@Composable
private fun SiNo(respuesta: Boolean?, elegir: (Boolean) -> Unit) {
    VibrarAlCambiar(respuesta)
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        listOf("Sí" to true, "No" to false).forEach { (titulo, valor) ->
            val activo = respuesta == valor
            Box(
                Modifier
                    .weight(1f)
                    .coloreado(activo, 16.dp)
                    .opcion(activo) { elegir(valor) }
                    .heightIn(min = 64.dp),
                Alignment.Center,
            ) {
                Texto(
                    titulo, Tipo.titulo3, peso = FontWeight.Bold,
                    color = if (activo) Color.White else Tema.colores.texto,
                )
            }
        }
    }
}

@Composable
private fun ChipsMultiples(opciones: List<String>, elegida: (String) -> Boolean, alternar: (String) -> Unit) {
    Cuadricula(opciones, if (Tema.letraMuyGrande) 220.dp else 140.dp) { opcion, modificador ->
        val activo = elegida(opcion)
        val color = if (activo) Color.White else Tema.colores.texto
        Row(
            modificador
                .coloreado(activo, 12.dp)
                .toggleable(activo, role = Role.Checkbox) { alternar(opcion) }
                .heightIn(min = 48.dp)
                .padding(horizontal = 12.dp, vertical = 6.dp),
            Arrangement.spacedBy(6.dp),
            Alignment.CenterVertically,
        ) {
            Icono(if (activo) Iconos.Listo else Iconos.Circulo, 20.dp, color)
            Texto(opcion, Tipo.subtitulo, Modifier.weight(1f), FontWeight.SemiBold, color, TextAlign.Start)
        }
    }
}

@Composable
private fun CampoOtra(titulo: String, valor: String, cambiar: (String) -> Unit, agregar: () -> Unit) {
    GrupoCampo(titulo) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            CampoBorde(
                valor, cambiar, "Escriba el nombre", Modifier.weight(1.6f), etiqueta = titulo, alTerminar = agregar,
            )
            BotonRelleno(
                "Agregar", Tema.colores.rojoSolido, Color.White, Modifier.weight(1f).heightIn(min = 52.dp),
                habilitado = valor.isNotBlank(), radio = 14.dp, tipo = Tipo.subtitulo, accion = agregar,
            )
        }
    }
}

@Composable
private fun SelectorSeveridad(nombre: String, severidad: Severidad, elegir: (Severidad) -> Unit) {
    var abierto by remember { mutableStateOf(false) }
    Box {
        Row(
            Modifier
                .fillMaxWidth()
                .boton(etiqueta = "cambiar qué le pasa con $nombre", rol = Role.DropdownList) { abierto = true }
                .heightIn(min = 48.dp)
                .padding(horizontal = 16.dp),
            Arrangement.spacedBy(8.dp),
            Alignment.CenterVertically,
        ) {
            Texto(severidad.descripcion, modifier = Modifier.weight(1f), color = Tema.colores.marca)
            Icono(Iconos.Desplegar, 18.dp)
        }
        MenuOpciones(abierto, { abierto = false }, Severidad.entries.map { opcion ->
            OpcionMenu(opcion.descripcion, if (opcion == severidad) Iconos.Listo else Iconos.Circulo) { elegir(opcion) }
        })
    }
}
