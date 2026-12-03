package com.bushbeck.cruzcontigo.ui.componentes

import android.text.format.DateFormat
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import androidx.core.view.WindowCompat
import com.bushbeck.cruzcontigo.model.MedicationDay
import com.bushbeck.cruzcontigo.model.dia
import com.bushbeck.cruzcontigo.model.hora
import com.bushbeck.cruzcontigo.ui.tema.EnVentana
import com.bushbeck.cruzcontigo.ui.tema.Tema
import com.bushbeck.cruzcontigo.ui.tema.Tipo
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset

/**
 * Hoja a pantalla completa para formularios. No se cierra al deslizar, así no se pierde
 * lo escrito; el botón Atrás llama a `cerrar`.
 */
@Composable
fun HojaCompleta(
    cerrar: () -> Unit,
    agrupada: Boolean = false,
    contenido: @Composable ColumnScope.() -> Unit,
) {
    Dialog(cerrar, DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        val ventana = (LocalView.current.parent as? DialogWindowProvider)?.window
        val claro = !Tema.colores.oscuro
        SideEffect {
            ventana?.let {
                it.setDimAmount(0f)
                WindowCompat.getInsetsController(it, it.decorView).apply {
                    isAppearanceLightStatusBars = claro
                    isAppearanceLightNavigationBars = claro
                }
            }
        }
        EnVentana {
            val fondo = if (agrupada) Tema.colores.fondoAgrupado else Tema.colores.fondo
            Column(Modifier.fillMaxSize().background(fondo).safeDrawingPadding(), content = contenido)
        }
    }
}

/** Barra de una hoja: cancelar, título centrado y acción principal. */
@Composable
fun BarraHoja(
    titulo: String,
    cancelar: String = "Cancelar",
    confirmar: String? = null,
    puedeCancelar: Boolean = true,
    puedeConfirmar: Boolean = true,
    alCancelar: () -> Unit,
    alConfirmar: () -> Unit = {},
) {
    // Los lados miden lo mismo para que el título quede centrado.
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.weight(1f), Alignment.CenterStart) {
            BotonTexto(
                cancelar, tipo = Tipo.cuerpo, peso = FontWeight.Normal, habilitado = puedeCancelar,
                accion = alCancelar,
            )
        }
        Titulo(
            titulo, Tipo.encabezado, Modifier.weight(1.8f).padding(horizontal = 6.dp),
            TextAlign.Center, FontWeight.SemiBold,
        )
        Box(Modifier.weight(1f), Alignment.CenterEnd) {
            if (confirmar != null) {
                BotonTexto(
                    confirmar, tipo = Tipo.cuerpo, peso = FontWeight.SemiBold, habilitado = puedeConfirmar,
                    accion = alConfirmar,
                )
            }
        }
    }
}

/** Hoja parcial que sube desde abajo. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HojaInferior(cerrar: () -> Unit, contenido: @Composable ColumnScope.() -> Unit) {
    ModalBottomSheet(
        onDismissRequest = cerrar,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        containerColor = if (Tema.colores.oscuro) Tema.colores.celda else Tema.colores.fondo,
    ) { EnVentana { Column(content = contenido) } }
}

/** Pide confirmar una acción antes de hacerla. */
@Composable
fun DialogoConfirmar(
    titulo: String,
    mensaje: String? = null,
    confirmar: String,
    cancelar: String = "Cancelar",
    cerrar: () -> Unit,
    accion: () -> Unit,
) = AlertDialog(
    onDismissRequest = cerrar,
    confirmButton = {
        EnVentana {
            BotonTexto(confirmar, Modifier.padding(horizontal = 8.dp), Tipo.cuerpo) {
                cerrar()
                accion()
            }
        }
    },
    dismissButton = {
        EnVentana { BotonTexto(cancelar, Modifier.padding(horizontal = 8.dp), Tipo.cuerpo, FontWeight.Normal, accion = cerrar) }
    },
    title = { EnVentana { Titulo(titulo, Tipo.titulo3) } },
    text = mensaje?.let { { EnVentana { TextoSuave(it, Tipo.subtitulo, Modifier.verticalScroll(rememberScrollState())) } } },
    shape = RoundedCornerShape(20.dp),
)

/** Aviso con un solo botón; se muestra mientras `mensaje` no sea `null`. */
@Composable
fun DialogoAviso(titulo: String, mensaje: String?, cerrar: () -> Unit) {
    if (mensaje != null) {
        AlertDialog(
            onDismissRequest = cerrar,
            confirmButton = {
                EnVentana { BotonTexto("Aceptar", Modifier.padding(horizontal = 8.dp), Tipo.cuerpo, accion = cerrar) }
            },
            title = { EnVentana { Titulo(titulo, Tipo.titulo3) } },
            text = { EnVentana { TextoSuave(mensaje, Tipo.subtitulo, Modifier.verticalScroll(rememberScrollState())) } },
            shape = RoundedCornerShape(20.dp),
        )
    }
}

class OpcionMenu(
    val titulo: String, val icono: ImageVector? = null, val destacada: Boolean = false, val accion: () -> Unit,
)

@Composable
fun MenuOpciones(abierto: Boolean, cerrar: () -> Unit, opciones: List<OpcionMenu>) {
    DropdownMenu(abierto, cerrar, shape = RoundedCornerShape(14.dp), containerColor = Tema.colores.celda) {
        EnVentana {
            Column {
                opciones.forEach { opcion ->
                    val color = if (opcion.destacada) Tema.colores.marca else Tema.colores.texto
                    DropdownMenuItem(
                        text = { Texto(opcion.titulo, color = color) },
                        leadingIcon = opcion.icono?.let { { Icono(it, 20.dp, color) } },
                        onClick = {
                            cerrar()
                            opcion.accion()
                        },
                    )
                }
            }
        }
    }
}

@Composable
fun BotonMenu(
    icono: ImageVector, descripcion: String, opciones: List<OpcionMenu>, habilitado: Boolean = true,
) {
    var abierto by remember { mutableStateOf(false) }
    Box {
        BotonIcono(icono, descripcion, habilitado = habilitado) { abierto = true }
        MenuOpciones(abierto, { abierto = false }, opciones)
    }
}

// Fechas

private val utc = ZoneOffset.UTC

private fun LocalDate.enMilisegundosUTC() = atStartOfDay(utc).toInstant().toEpochMilli()

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DialogoFecha(
    fecha: LocalDate, desde: LocalDate? = null, hasta: LocalDate? = null,
    cerrar: () -> Unit, elegir: (LocalDate) -> Unit,
) {
    val anios = (desde?.year ?: minOf(1900, fecha.year))..(hasta?.year ?: maxOf(2100, fecha.year))
    val estado = rememberDatePickerState(
        initialSelectedDateMillis = fecha.enMilisegundosUTC(),
        yearRange = anios,
        selectableDates = remember(desde, hasta) {
            object : SelectableDates {
                override fun isSelectableDate(utcTimeMillis: Long): Boolean {
                    val dia = Instant.ofEpochMilli(utcTimeMillis).atZone(utc).toLocalDate()
                    return (desde == null || dia >= desde) && (hasta == null || dia <= hasta)
                }
                override fun isSelectableYear(year: Int) = year in anios
            }
        },
    )
    // El calendario de Material tiene un ancho fijo: usa la letra del sistema para no cortarse.
    DatePickerDialog(
        onDismissRequest = cerrar,
        confirmButton = {
            TextButton(
                onClick = {
                    estado.selectedDateMillis?.let { elegir(Instant.ofEpochMilli(it).atZone(utc).toLocalDate()) }
                    cerrar()
                },
                enabled = estado.selectedDateMillis != null,
            ) { Text("Aceptar") }
        },
        dismissButton = { TextButton(cerrar) { Text("Cancelar") } },
    ) { DatePicker(estado, Modifier.verticalScroll(rememberScrollState())) }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DialogoHora(momento: Instant, cerrar: () -> Unit, elegir: (hora: Int, minuto: Int) -> Unit) {
    val inicial = momento.atZone(ZoneId.systemDefault())
    val estado = rememberTimePickerState(
        inicial.hour, inicial.minute, DateFormat.is24HourFormat(LocalContext.current),
    )
    AlertDialog(
        onDismissRequest = cerrar,
        confirmButton = {
            TextButton({
                elegir(estado.hour, estado.minute)
                cerrar()
            }) { Text("Aceptar") }
        },
        dismissButton = { TextButton(cerrar) { Text("Cancelar") } },
        text = { Box(Modifier.fillMaxWidth(), Alignment.Center) { TimeInput(estado) } },
    )
}

/** Fila con la fecha (y la hora) en cápsulas que abren su selector, como `DatePicker` de iOS. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SelectorFecha(
    titulo: String,
    fecha: LocalDate,
    desde: LocalDate? = null,
    hasta: LocalDate? = null,
    habilitado: Boolean = true,
    modifier: Modifier = Modifier,
    momento: Instant? = null,
    cambiarHora: ((Int, Int) -> Unit)? = null,
    cambiar: (LocalDate) -> Unit,
) {
    var abierto by remember { mutableStateOf(false) }
    var horaAbierta by remember { mutableStateOf(false) }
    FlowRow(
        modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        itemVerticalAlignment = Alignment.CenterVertically,
    ) {
        Texto(titulo, modifier = Modifier.padding(vertical = 8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
            Capsula(MedicationDay.label(fecha.toString()), titulo, habilitado) {
                abierto = true
            }
            if (momento != null && cambiarHora != null) {
                Capsula(momento.hora, "$titulo, hora", habilitado) { horaAbierta = true }
            }
        }
    }
    if (abierto) DialogoFecha(fecha, desde, hasta, { abierto = false }, cambiar)
    if (horaAbierta && momento != null && cambiarHora != null) {
        DialogoHora(momento, { horaAbierta = false }, cambiarHora)
    }
}

@Composable
private fun Capsula(texto: String, etiqueta: String, habilitado: Boolean, accion: () -> Unit) {
    Box(
        Modifier
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(8.dp))
            .boton(habilitado, "cambiar $etiqueta", accion = accion),
        Alignment.Center,
    ) {
        Texto(
            texto,
            modifier = Modifier
                .clip(RoundedCornerShape(8.dp))
                .background(Tema.colores.rellenoSuave)
                .padding(horizontal = 10.dp, vertical = 6.dp),
        )
    }
}

/** Fecha y hora juntas, limitadas a un rango. */
@Composable
fun SelectorFechaHora(
    titulo: String,
    momento: Instant,
    minimo: Instant? = null,
    maximo: Instant? = null,
    habilitado: Boolean = true,
    modifier: Modifier = Modifier,
    cambiar: (Instant) -> Unit,
) {
    val zona = ZoneId.systemDefault()
    val local = momento.atZone(zona)
    fun aplicar(nuevo: Instant) {
        var limitado = nuevo
        if (minimo != null && limitado < minimo) limitado = minimo
        if (maximo != null && limitado > maximo) limitado = maximo
        cambiar(limitado)
    }
    SelectorFecha(
        titulo, local.toLocalDate(), minimo?.dia, maximo?.dia, habilitado, modifier, momento,
        cambiarHora = { hora, minuto -> aplicar(local.withHour(hora).withMinute(minuto).withSecond(0).toInstant()) },
    ) { dia -> aplicar(local.with(dia).toInstant()) }
}
