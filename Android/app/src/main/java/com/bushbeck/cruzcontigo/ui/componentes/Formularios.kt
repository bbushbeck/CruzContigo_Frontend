package com.bushbeck.cruzcontigo.ui.componentes

import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.error
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.bushbeck.cruzcontigo.model.AvisoPrivacidad
import com.bushbeck.cruzcontigo.ui.tema.Tema
import com.bushbeck.cruzcontigo.ui.tema.Tipo

/** Campo de texto sin adornos de Material, para dibujarlo igual que en iOS. */
@Composable
fun CampoSimple(
    valor: String,
    cambiar: (String) -> Unit,
    marcador: String,
    modifier: Modifier = Modifier,
    tipo: Tipo = Tipo.cuerpo,
    peso: FontWeight? = null,
    etiqueta: String = marcador,
    error: String? = null,
    teclado: KeyboardType = KeyboardType.Text,
    mayusculas: KeyboardCapitalization =
        if (teclado == KeyboardType.Text) KeyboardCapitalization.Sentences else KeyboardCapitalization.None,
    corregir: Boolean = true,
    lineas: IntRange = 1..1,
    alinear: TextAlign = TextAlign.Start,
    habilitado: Boolean = true,
    accionTeclado: ImeAction = if (lineas.last == 1) ImeAction.Done else ImeAction.Default,
    alTerminar: (() -> Unit)? = null,
    interaccion: MutableInteractionSource = remember { MutableInteractionSource() },
) {
    val estilo = tipo.estilo(peso).copy(color = Tema.colores.texto, textAlign = alinear)
    BasicTextField(
        value = valor,
        onValueChange = cambiar,
        modifier = modifier.semantics {
            contentDescription = etiqueta
            if (error != null) error(error)
        },
        enabled = habilitado,
        textStyle = estilo,
        keyboardOptions = KeyboardOptions(mayusculas, corregir, teclado, accionTeclado),
        keyboardActions = if (alTerminar == null) KeyboardActions.Default else KeyboardActions { alTerminar() },
        singleLine = lineas.last == 1,
        minLines = lineas.first,
        maxLines = lineas.last,
        interactionSource = interaccion,
        cursorBrush = SolidColor(Tema.colores.marca),
        decorationBox = { campo ->
            Box(contentAlignment = if (alinear == TextAlign.Center) Alignment.Center else Alignment.TopStart) {
                if (valor.isEmpty()) {
                    Texto(
                        marcador, tipo, Modifier.fillMaxWidth(), peso, Tema.colores.marcador, alinear,
                        lineas = if (lineas.last == 1) 1 else Int.MAX_VALUE,
                    )
                }
                campo()
            }
        },
    )
}

/** Campo con borde redondeado. */
@Composable
fun CampoBorde(
    valor: String,
    cambiar: (String) -> Unit,
    marcador: String,
    modifier: Modifier = Modifier,
    tipo: Tipo = Tipo.cuerpo,
    peso: FontWeight? = null,
    etiqueta: String = marcador,
    error: String? = null,
    teclado: KeyboardType = KeyboardType.Text,
    mayusculas: KeyboardCapitalization =
        if (teclado == KeyboardType.Text) KeyboardCapitalization.Sentences else KeyboardCapitalization.None,
    corregir: Boolean = true,
    lineas: IntRange = 1..1,
    alinear: TextAlign = TextAlign.Start,
    alto: Dp = 52.dp,
    modifierCampo: Modifier = Modifier,
    accionTeclado: ImeAction = if (lineas.last == 1) ImeAction.Done else ImeAction.Default,
    alTerminar: (() -> Unit)? = null,
    resaltarFoco: Boolean = false,
) {
    val interaccion = remember { MutableInteractionSource() }
    val enfocado by interaccion.collectIsFocusedAsState()
    val activo = error != null || (resaltarFoco && enfocado)
    Box(
        modifier
            .fillMaxWidth()
            .tarjeta(14.dp, borde = if (activo) Tema.colores.marca else Tema.colores.borde, grosor = if (resaltarFoco) 2.dp else 1.dp)
            .heightIn(min = alto),
        contentAlignment = if (lineas.last == 1) Alignment.CenterStart else Alignment.TopStart,
    ) {
        // El relleno va dentro del campo para que todo el recuadro se pueda tocar.
        CampoSimple(
            valor, cambiar, marcador, modifierCampo.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp),
            tipo, peso, etiqueta, error, teclado, mayusculas, corregir, lineas, alinear, true,
            accionTeclado, alTerminar, interaccion,
        )
    }
}

@Composable
fun GrupoCampo(
    titulo: String, obligatorio: Boolean = false, error: String? = null, contenido: @Composable ColumnScope.() -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            Modifier.semantics(mergeDescendants = true) {},
            horizontalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Texto(titulo, Tipo.subtitulo, Modifier.weight(1f, fill = false), FontWeight.SemiBold)
            if (obligatorio) {
                Texto(
                    "*", Tipo.subtitulo, Modifier.semantics { contentDescription = "obligatorio" },
                    FontWeight.SemiBold, Tema.colores.marca,
                )
            }
        }
        contenido()
        MensajeError(error, Tipo.pie)
    }
}

@Composable
fun CampoMarca(
    titulo: String,
    marcador: String,
    valor: String,
    obligatorio: Boolean = false,
    error: String? = null,
    teclado: KeyboardType = KeyboardType.Text,
    cambiar: (String) -> Unit,
) = GrupoCampo(titulo, obligatorio, error) {
    CampoBorde(valor, cambiar, marcador, etiqueta = titulo, error = error, teclado = teclado)
}

/** Reparte los elementos en columnas iguales de al menos `minimo`, como `LazyVGrid` adaptable. */
@Composable
fun <T> Cuadricula(
    elementos: List<T>, minimo: Dp, espacio: Dp = 8.dp, contenido: @Composable (T, Modifier) -> Unit,
) {
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val columnas = ((maxWidth + espacio) / (minimo + espacio)).toInt().coerceAtLeast(1)
        Column(verticalArrangement = Arrangement.spacedBy(espacio)) {
            elementos.chunked(columnas).forEach { fila ->
                Row(Modifier.height(IntrinsicSize.Min), Arrangement.spacedBy(espacio)) {
                    fila.forEach { contenido(it, Modifier.weight(1f).fillMaxHeight()) }
                    repeat(columnas - fila.size) { Spacer(Modifier.weight(1f)) }
                }
            }
        }
    }
}

@Composable
fun <T> ChipSelector(
    opciones: List<T>,
    seleccion: T?,
    titulo: (T) -> String,
    icono: ((T) -> ImageVector)? = null,
    elegir: (T) -> Unit,
) {
    VibrarAlCambiar(seleccion)
    Cuadricula(opciones, if (Tema.letraMuyGrande) 220.dp else 100.dp) { opcion, modificador ->
        val activo = seleccion == opcion
        val color = if (activo) Color.White else Tema.colores.texto
        Row(
            modificador
                .coloreado(activo, 12.dp)
                .opcion(activo) { elegir(opcion) }
                .heightIn(min = 48.dp)
                .padding(horizontal = 8.dp, vertical = 6.dp),
            Arrangement.Center,
            Alignment.CenterVertically,
        ) {
            if (icono != null) {
                Icono(icono(opcion), 18.dp, color)
                Spacer(Modifier.width(6.dp))
            }
            Texto(
                titulo(opcion), Tipo.subtitulo, Modifier.weight(1f, fill = false), FontWeight.SemiBold, color,
                TextAlign.Center,
            )
        }
    }
}

/** Rojo sólido si está activo; superficie con borde si no. */
@Composable
fun Modifier.coloreado(activo: Boolean, radio: Dp): Modifier = tarjeta(
    radio,
    fondo = if (activo) Tema.colores.rojoSolido else Tema.colores.superficie,
    borde = if (activo) Tema.colores.rojoSolido else Tema.colores.borde,
)

@Composable
fun OpcionGrande(
    titulo: String,
    elegida: Boolean,
    modifier: Modifier = Modifier,
    descripcion: String? = null,
    icono: ImageVector? = null,
    compacta: Boolean = false,
    accion: () -> Unit,
) {
    val color = if (elegida) Color.White else Tema.colores.texto
    Row(
        modifier
            .fillMaxWidth()
            .coloreado(elegida, 16.dp)
            .opcion(elegida, accion = accion)
            .heightIn(min = if (compacta) 60.dp else 76.dp)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        Arrangement.spacedBy(14.dp),
        Alignment.CenterVertically,
    ) {
        if (icono != null) Icono(icono, 30.dp, if (elegida) Color.White else Tema.colores.marca)
        Column(Modifier.weight(1f), Arrangement.spacedBy(4.dp)) {
            Texto(titulo, Tipo.encabezado, color = color)
            if (descripcion != null) Texto(descripcion, Tipo.subtitulo, color = color.copy(alpha = 0.85f))
        }
        Icono(
            if (elegida) Iconos.Listo else Iconos.Circulo, 24.dp,
            if (elegida) Color.White else Tema.colores.iconoSuave,
        )
    }
}

@Composable
fun <T> ControlSegmentado(opciones: List<Pair<T, String>>, seleccion: T, elegir: (T) -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .height(IntrinsicSize.Min)
            .clip(RoundedCornerShape(10.dp))
            .background(Tema.colores.rellenoSuave)
            .padding(2.dp),
    ) {
        opciones.forEach { (valor, titulo) ->
            val activo = valor == seleccion
            val fondo = when {
                !activo -> Color.Transparent
                Tema.colores.oscuro -> Color(0xFF636366)
                else -> Color.White
            }
            Box(
                Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .heightIn(min = 44.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(fondo)
                    .opcion(activo) { elegir(valor) }
                    .padding(6.dp),
                Alignment.Center,
            ) {
                Texto(
                    titulo, Tipo.subtitulo, alinear = TextAlign.Center,
                    peso = if (activo) FontWeight.SemiBold else FontWeight.Normal,
                )
            }
        }
    }
}

/** Fila completa que enciende o apaga un ajuste. */
@Composable
fun FilaInterruptor(
    valor: Boolean,
    cambiar: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    habilitado: Boolean = true,
    contenido: @Composable () -> Unit,
) {
    VibrarAlCambiar(valor)
    Row(
        modifier
            .fillMaxWidth()
            .toggleable(valor, habilitado, Role.Switch, onValueChange = cambiar)
            .heightIn(min = 48.dp),
        Arrangement.spacedBy(12.dp),
        Alignment.CenterVertically,
    ) {
        Box(Modifier.weight(1f)) { contenido() }
        Switch(
            checked = valor,
            onCheckedChange = null,
            enabled = habilitado,
            colors = SwitchDefaults.colors(
                checkedThumbColor = Color.White,
                checkedTrackColor = Tema.colores.marca,
                uncheckedThumbColor = Color.White,
                uncheckedTrackColor = Tema.colores.iconoSuave,
                uncheckedBorderColor = Color.Transparent,
            ),
        )
    }
}

// Formularios agrupados, como `Form` de iOS

@Composable
fun SeccionForm(
    titulo: String? = null, pie: String? = null, modifier: Modifier = Modifier,
    contenido: @Composable ColumnScope.() -> Unit,
) {
    Column(modifier.fillMaxWidth(), Arrangement.spacedBy(6.dp)) {
        if (titulo != null) {
            TextoSuave(titulo, Tipo.nota, Modifier.padding(horizontal = 16.dp).semantics { heading() }, peso = FontWeight.SemiBold)
        }
        Column(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(Tema.colores.celda),
            content = contenido,
        )
        if (pie != null) TextoSuave(pie, Tipo.nota, Modifier.padding(horizontal = 16.dp))
    }
}

/** Fila de formulario con su separador inferior. */
@Composable
fun FilaForm(ultima: Boolean = false, modifier: Modifier = Modifier, contenido: @Composable BoxScope.() -> Unit) {
    Box(
        modifier.fillMaxWidth().heightIn(min = 48.dp).padding(horizontal = 16.dp, vertical = 6.dp),
        Alignment.CenterStart, content = contenido,
    )
    if (!ultima) Separador(16.dp)
}

@Composable
fun CampoForm(
    marcador: String,
    valor: String,
    ultima: Boolean = false,
    teclado: KeyboardType = KeyboardType.Text,
    lineas: IntRange = 1..1,
    habilitado: Boolean = true,
    etiqueta: String = marcador,
    cambiar: (String) -> Unit,
) {
    CampoSimple(
        valor, cambiar, marcador,
        Modifier.fillMaxWidth().heightIn(min = 48.dp).padding(horizontal = 16.dp, vertical = 13.dp),
        teclado = teclado, lineas = lineas, habilitado = habilitado, etiqueta = etiqueta,
    )
    if (!ultima) Separador(16.dp)
}

/** Título a la izquierda y valor elegido a la derecha; abre un menú. */
@Composable
fun <T> SelectorForm(
    titulo: String,
    opciones: List<Pair<T, String>>,
    seleccion: T,
    ultima: Boolean = false,
    habilitado: Boolean = true,
    sinElegir: String = "Elegir",
    elegir: (T) -> Unit,
) {
    var abierto by remember { mutableStateOf(false) }
    Box {
        FilaForm(ultima = true, Modifier.boton(habilitado, rol = Role.DropdownList) { abierto = true }) {
            Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
                Texto(titulo, modifier = Modifier.weight(1f))
                TextoSuave(
                    opciones.firstOrNull { it.first == seleccion }?.second ?: sinElegir,
                    modifier = Modifier.weight(1f), alinear = TextAlign.End,
                )
                Icono(Iconos.Desplegar, 18.dp, Tema.colores.textoSuave)
            }
        }
        MenuOpciones(abierto, { abierto = false }, opciones.map { (valor, nombre) ->
            OpcionMenu(nombre, if (valor == seleccion) Iconos.Listo else Iconos.Circulo) { elegir(valor) }
        })
    }
    if (!ultima) Separador(16.dp)
}

@Composable
fun Contador(texto: String, valor: Int, rango: IntRange, modifier: Modifier = Modifier, cambiar: (Int) -> Unit) {
    Row(modifier.fillMaxWidth(), Arrangement.spacedBy(8.dp), Alignment.CenterVertically) {
        Texto(texto, modifier = Modifier.weight(1f))
        Row(Modifier.clip(RoundedCornerShape(10.dp)).background(Tema.colores.rellenoSuave)) {
            BotonIcono(
                Iconos.Menos, "Disminuir", color = Tema.colores.texto, habilitado = valor > rango.first,
            ) { cambiar(valor - 1) }
            BotonIcono(
                Iconos.Mas, "Aumentar", color = Tema.colores.texto, habilitado = valor < rango.last,
            ) { cambiar(valor + 1) }
        }
    }
}

@Composable
fun FilaDetalle(titulo: String, valor: String, ultima: Boolean = false) = FilaForm(ultima) {
    Row(
        Modifier.fillMaxWidth().semantics(mergeDescendants = true) {},
        Arrangement.spacedBy(12.dp), Alignment.CenterVertically,
    ) {
        Texto(titulo, modifier = Modifier.weight(1f))
        TextoSuave(valor, modifier = Modifier.weight(1f), alinear = TextAlign.End)
    }
}

@Composable
fun FilaAccion(
    titulo: String, icono: ImageVector? = null, ultima: Boolean = false, habilitado: Boolean = true, accion: () -> Unit,
) = FilaForm(ultima, Modifier.alpha(if (habilitado) 1f else 0.4f).boton(habilitado, accion = accion)) {
    if (icono != null) Etiqueta(titulo, icono, Tipo.cuerpo, color = Tema.colores.marca)
    else Texto(titulo, color = Tema.colores.marca)
}

/** Aviso de privacidad completo con su casilla de aceptación. */
@Composable
fun AvisoPrivacidadCard(textoAceptar: String, acepta: Boolean, error: String? = null, cambiar: (Boolean) -> Unit) {
    Column(Modifier.fillMaxWidth().tarjeta(18.dp).padding(16.dp), Arrangement.spacedBy(12.dp)) {
        Etiqueta("Aviso de privacidad", Iconos.Escudo, colorIcono = Tema.colores.marca)
        Texto(AvisoPrivacidad.texto, Tipo.nota)
        TextoSuave("Versión ${AvisoPrivacidad.version}", Tipo.pie)
        FilaInterruptor(acepta, cambiar) { Texto(textoAceptar, Tipo.subtitulo, peso = FontWeight.SemiBold) }
        MensajeError(error, Tipo.pie)
    }
}
