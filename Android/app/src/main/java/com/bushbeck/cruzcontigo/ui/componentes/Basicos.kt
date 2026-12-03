package com.bushbeck.cruzcontigo.ui.componentes

import android.os.Build
import android.view.HapticFeedbackConstants
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.bushbeck.cruzcontigo.R
import com.bushbeck.cruzcontigo.ui.tema.Preferencias
import com.bushbeck.cruzcontigo.ui.tema.Tema
import com.bushbeck.cruzcontigo.ui.tema.Tipo
import kotlinx.coroutines.launch

@Composable
fun Texto(
    texto: String,
    tipo: Tipo = Tipo.cuerpo,
    modifier: Modifier = Modifier,
    peso: FontWeight? = null,
    color: Color = Color.Unspecified,
    alinear: TextAlign? = null,
    lineas: Int = Int.MAX_VALUE,
    minimoLineas: Int = 1,
    tachado: Boolean = false,
) = Text(
    text = texto,
    modifier = modifier,
    style = tipo.estilo(peso),
    color = color,
    textAlign = alinear,
    maxLines = lineas,
    minLines = minimoLineas,
    overflow = TextOverflow.Ellipsis,
    textDecoration = if (tachado) TextDecoration.LineThrough else null,
)

@Composable
fun TextoSuave(
    texto: String, tipo: Tipo = Tipo.cuerpo, modifier: Modifier = Modifier, alinear: TextAlign? = null,
    peso: FontWeight? = null,
) = Texto(texto, tipo, modifier, color = Tema.colores.textoSuave, alinear = alinear, peso = peso)

/** Título de una pantalla o sección; TalkBack lo anuncia como encabezado. */
@Composable
fun Titulo(
    texto: String, tipo: Tipo = Tipo.titulo0, modifier: Modifier = Modifier,
    alinear: TextAlign? = null, peso: FontWeight = FontWeight.Bold,
) = Texto(texto, tipo, modifier.semantics { heading() }, peso = peso, alinear = alinear)

/** Icono que crece con la letra, hasta 1.6 veces. Es decorativo si no tiene descripción. */
@Composable
fun Icono(
    icono: ImageVector,
    tamano: Dp = 24.dp,
    color: Color = Tema.colores.marca,
    descripcion: String? = null,
    modifier: Modifier = Modifier,
) {
    val escala = LocalDensity.current.fontScale.coerceIn(1f, 1.6f)
    Icon(icono, descripcion, modifier.size(tamano * escala), tint = color)
}

@Composable
fun Etiqueta(
    texto: String,
    icono: ImageVector,
    tipo: Tipo = Tipo.encabezado,
    modifier: Modifier = Modifier,
    peso: FontWeight? = null,
    color: Color = Tema.colores.texto,
    colorIcono: Color = color,
    alinear: Arrangement.Horizontal = Arrangement.Start,
) {
    Row(modifier, horizontalArrangement = alinear, verticalAlignment = Alignment.CenterVertically) {
        Icono(icono, if (tipo.ordinal >= Tipo.nota.ordinal) 16.dp else 21.dp, colorIcono)
        Spacer(Modifier.width(8.dp))
        Texto(texto, tipo, Modifier.weight(1f, fill = false), peso, color)
    }
}

@Composable
fun NombreMarca(tipo: Tipo, modifier: Modifier = Modifier) {
    val marca = Tema.colores.marca
    Text(
        text = buildAnnotatedString {
            append("Cruz")
            withStyle(SpanStyle(color = marca)) { append("Contigo") }
        },
        modifier = modifier,
        style = tipo.estilo(FontWeight.Bold),
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
    )
}

@Composable
fun BrandLogoView(modifier: Modifier = Modifier) {
    Column(
        modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Image(painterResource(R.drawable.logo_icono), null, Modifier.padding(bottom = 8.dp).size(88.dp))
        NombreMarca(Tipo.titulo1)
        TextoSuave("Cuidar es estar juntos", Tipo.subtitulo, peso = FontWeight.SemiBold)
    }
}

// Botones

/** Reacción al tocar sin cambiar el aspecto; opaca el contenido cuando está deshabilitado. */
fun Modifier.boton(
    habilitado: Boolean = true,
    etiqueta: String? = null,
    rol: Role = Role.Button,
    accion: () -> Unit,
): Modifier = clickable(enabled = habilitado, onClickLabel = etiqueta, role = rol, onClick = accion)

fun Modifier.opcion(elegida: Boolean, habilitada: Boolean = true, accion: () -> Unit): Modifier =
    clickable(enabled = habilitada, role = Role.RadioButton, onClick = accion).semantics { selected = elegida }

@Composable
fun BotonPrincipal(
    titulo: String,
    modifier: Modifier = Modifier,
    icono: ImageVector? = null,
    habilitado: Boolean = true,
    accion: () -> Unit,
) = BotonRelleno(titulo, Tema.colores.rojoSolido, Color.White, modifier.heightIn(min = 56.dp), icono, habilitado, accion = accion)

/** Botón secundario con fondo rojo tenue. */
@Composable
fun BotonTenue(
    titulo: String,
    modifier: Modifier = Modifier,
    icono: ImageVector? = null,
    habilitado: Boolean = true,
    accion: () -> Unit,
) = BotonRelleno(titulo, Tema.colores.tintaSuave, Tema.colores.marca, modifier.heightIn(min = 52.dp), icono, habilitado, accion = accion)

@Composable
fun BotonRelleno(
    titulo: String,
    fondo: Color,
    color: Color,
    modifier: Modifier = Modifier,
    icono: ImageVector? = null,
    habilitado: Boolean = true,
    radio: Dp = 16.dp,
    tipo: Tipo = Tipo.encabezado,
    accion: () -> Unit,
) {
    Box(
        modifier
            .fillMaxWidth()
            .alpha(if (habilitado) 1f else 0.5f)
            .clip(RoundedCornerShape(radio))
            .background(fondo)
            .boton(habilitado, accion = accion)
            .padding(horizontal = 14.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center,
    ) {
        if (icono != null) Etiqueta(titulo, icono, tipo, peso = FontWeight.SemiBold, color = color)
        else Texto(titulo, tipo, peso = FontWeight.SemiBold, color = color, alinear = TextAlign.Center)
    }
}

/** Botón de solo texto en rojo, con área táctil de al menos 48 dp. */
@Composable
fun BotonTexto(
    titulo: String,
    modifier: Modifier = Modifier,
    tipo: Tipo = Tipo.subtitulo,
    peso: FontWeight = FontWeight.Bold,
    color: Color = Tema.colores.marca,
    icono: ImageVector? = null,
    habilitado: Boolean = true,
    descripcion: String? = null,
    accion: () -> Unit,
) {
    Box(
        modifier
            .alpha(if (habilitado) 1f else 0.4f)
            .clip(RoundedCornerShape(10.dp))
            .boton(habilitado, accion = accion)
            .then(if (descripcion == null) Modifier else Modifier.clearAndSetSemantics {
                contentDescription = descripcion
                role = Role.Button
                onClick { accion(); true }
            })
            .defaultMinSize(48.dp, 48.dp)
            .padding(horizontal = 4.dp),
        contentAlignment = Alignment.Center,
    ) {
        if (icono != null) Etiqueta(titulo, icono, tipo, peso = peso, color = color)
        else Texto(titulo, tipo, peso = peso, color = color, alinear = TextAlign.Center)
    }
}

@Composable
fun BotonIcono(
    icono: ImageVector,
    descripcion: String,
    modifier: Modifier = Modifier,
    color: Color = Tema.colores.marca,
    tamano: Dp = 24.dp,
    fondo: Color = Color.Transparent,
    habilitado: Boolean = true,
    accion: () -> Unit,
) {
    Box(
        modifier
            .alpha(if (habilitado) 1f else 0.4f)
            .clip(CircleShape)
            .background(fondo)
            .boton(habilitado, accion = accion)
            .defaultMinSize(48.dp, 48.dp),
        contentAlignment = Alignment.Center,
    ) { Icono(icono, tamano, color, descripcion) }
}

@Composable
fun BotonAtras(modifier: Modifier = Modifier, accion: () -> Unit) =
    BotonIcono(Iconos.Atras, "Regresar", modifier, accion = accion)

@Composable
fun BotonCerrar(descripcion: String = "Cerrar", accion: () -> Unit) = BotonIcono(
    Iconos.Cerrar, descripcion, color = Tema.colores.textoSuave, fondo = Tema.colores.rellenoSuave, accion = accion,
)

// Tarjetas

@Composable
fun Modifier.tarjeta(
    radio: Dp = 20.dp,
    fondo: Color = Tema.colores.superficie,
    borde: Color = Tema.colores.borde,
    grosor: Dp = 1.dp,
): Modifier {
    val forma = RoundedCornerShape(radio)
    return clip(forma).background(fondo).border(BorderStroke(grosor, borde), forma)
}

@Composable
fun Modifier.tenue(radio: Dp = 14.dp): Modifier =
    clip(RoundedCornerShape(radio)).background(Tema.colores.tintaSuave)

@Composable
fun Modifier.bordePunteado(radio: Dp = 20.dp): Modifier {
    val color = Tema.colores.borde
    return drawBehind {
        drawRoundRect(
            color,
            cornerRadius = CornerRadius(radio.toPx()),
            style = Stroke(1.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(6.dp.toPx(), 5.dp.toPx()))),
        )
    }
}

@Composable
fun Separador(sangria: Dp = 0.dp) =
    Box(Modifier.fillMaxWidth().padding(start = sangria).height(0.5.dp).background(Tema.colores.separador))

@Composable
fun InfoChip(texto: String, icono: ImageVector? = null) {
    Row(
        Modifier.clip(CircleShape).background(Tema.colores.tintaSuave).padding(horizontal = 10.dp, vertical = 5.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icono != null) Icono(icono, 15.dp)
        Texto(texto, Tipo.pie, peso = FontWeight.SemiBold, color = Tema.colores.marca)
    }
}

@Composable
fun BarraProgreso(progreso: Float, modifier: Modifier = Modifier) {
    val avance by androidx.compose.animation.core.animateFloatAsState(
        progreso,
        if (Tema.sinMovimiento) androidx.compose.animation.core.snap() else androidx.compose.animation.core.tween(300),
        label = "progreso",
    )
    Box(modifier.fillMaxWidth().height(4.dp).clip(CircleShape).background(Tema.colores.rellenoSuave)) {
        Box(Modifier.fillMaxWidth(avance).fillMaxHeight().clip(CircleShape).background(Tema.colores.marca))
    }
}

/** Sección con encabezado, icono y contenido dentro de un borde. */
@Composable
fun SeccionFicha(titulo: String, icono: ImageVector, vacio: String? = null, contenido: @Composable ColumnScope.() -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Etiqueta(titulo, icono, modifier = Modifier.semantics { heading() })
        Column(
            Modifier.fillMaxWidth().tarjeta(18.dp, Color.Transparent).padding(horizontal = 16.dp, vertical = 10.dp),
        ) {
            if (vacio != null) TextoSuave(vacio, Tipo.subtitulo, Modifier.padding(vertical = 6.dp)) else contenido()
        }
    }
}

// Estados

@Composable
fun Cargando(texto: String, modifier: Modifier = Modifier) {
    Column(
        modifier.fillMaxWidth().padding(vertical = 32.dp).semantics(mergeDescendants = true) {},
        verticalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        CircularProgressIndicator(Modifier.size(26.dp), color = Tema.colores.iconoSuave, strokeWidth = 2.5.dp)
        TextoSuave(texto, Tipo.subtitulo)
    }
}

/** Icono grande, título, texto y, si hace falta, un botón. */
@Composable
fun Mensaje(
    icono: ImageVector, titulo: String, texto: String? = null, modifier: Modifier = Modifier,
    color: Color = Tema.colores.marca, accion: (@Composable () -> Unit)? = null,
) {
    Column(
        modifier.fillMaxWidth().padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icono(icono, 52.dp, color)
        Titulo(titulo, Tipo.encabezado, alinear = TextAlign.Center, peso = FontWeight.SemiBold)
        if (texto != null) TextoSuave(texto, Tipo.subtitulo, alinear = TextAlign.Center)
        accion?.invoke()
    }
}

@Composable
fun EstadoErrorView(mensaje: String, modifier: Modifier = Modifier, reintentar: () -> Unit) =
    Mensaje(Iconos.SinRed, "No pudimos cargar la información", mensaje, modifier) {
        BotonTexto("Reintentar", accion = reintentar)
    }

@Composable
fun MensajeError(texto: String?, tipo: Tipo = Tipo.subtitulo) {
    if (texto != null) {
        Etiqueta(
            texto, Iconos.Error, tipo, Modifier.semantics { liveRegion = LiveRegionMode.Polite },
            FontWeight.SemiBold, Tema.colores.marca,
        )
    }
}

// Estructura de pantallas

/** Contenido desplazable que se actualiza al deslizar hacia abajo. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun Desplazable(
    modifier: Modifier = Modifier,
    horizontal: Dp = 24.dp,
    arriba: Dp = 16.dp,
    espacio: Dp = 20.dp,
    actualizar: (suspend () -> Unit)? = null,
    contenido: @Composable ColumnScope.() -> Unit,
) {
    val columna = @Composable {
        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(start = horizontal, end = horizontal, top = arriba, bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(espacio),
            content = contenido,
        )
    }
    if (actualizar == null) {
        Box(modifier) { columna() }
    } else {
        val alcance = rememberCoroutineScope()
        var actualizando by remember { mutableStateOf(false) }
        PullToRefreshBox(
            isRefreshing = actualizando,
            onRefresh = {
                alcance.launch {
                    actualizando = true
                    try {
                        actualizar()
                    } finally {
                        actualizando = false
                    }
                }
            },
            modifier = modifier,
        ) { columna() }
    }
}

/** Pantalla con botón de regreso, como las de iOS sin barra de navegación. */
@Composable
fun PantallaConRegreso(
    regresar: () -> Unit,
    acciones: @Composable RowScope.() -> Unit = {},
    contenido: @Composable ColumnScope.() -> Unit,
) {
    Column(Modifier.fillMaxSize().background(Tema.colores.fondo).safeDrawingPadding()) {
        Row(
            Modifier.fillMaxWidth().padding(start = 12.dp, end = 24.dp, top = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            BotonAtras(accion = regresar)
            Spacer(Modifier.weight(1f))
            acciones()
        }
        contenido()
    }
}

/** Vibra al cambiar `clave` (no al aparecer), si la persona no apagó las vibraciones. */
@Composable
fun VibrarAlCambiar(clave: Any?, error: Boolean = false) {
    val vista = LocalView.current
    var anterior by remember { mutableStateOf(clave) }
    LaunchedEffect(clave) {
        if (clave == anterior) return@LaunchedEffect
        anterior = clave
        if (!Preferencias.vibraciones) return@LaunchedEffect
        val tipo = when {
            !error -> HapticFeedbackConstants.CONTEXT_CLICK
            Build.VERSION.SDK_INT >= 30 -> HapticFeedbackConstants.REJECT
            else -> HapticFeedbackConstants.LONG_PRESS
        }
        vista.performHapticFeedback(tipo)
    }
}
