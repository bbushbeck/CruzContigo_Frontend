package com.bushbeck.cruzcontigo.ui.pantallas

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.bushbeck.cruzcontigo.model.Familiar
import com.bushbeck.cruzcontigo.model.Modulo
import com.bushbeck.cruzcontigo.ui.componentes.*
import com.bushbeck.cruzcontigo.ui.tema.Tema
import com.bushbeck.cruzcontigo.ui.tema.Tipo

@Composable
fun FamiliarAvatar(familiar: Familiar, tamano: Dp = 56.dp) {
    val color = Tema.colores.avatares[familiar.indiceColor % Tema.colores.avatares.size]
    val letra = with(LocalDensity.current) { (tamano * 0.36f).toSp() }
    Box(
        Modifier.size(tamano).clip(CircleShape).background(color.copy(alpha = 0.16f)).clearAndSetSemantics {},
        Alignment.Center,
    ) {
        Text(familiar.iniciales, color = color, style = TextStyle(fontSize = letra, fontWeight = FontWeight.Bold))
    }
}

@Composable
fun SeccionHeader(titulo: String, accion: @Composable () -> Unit = {}) {
    if (Tema.letraMuyGrande) {
        Column { Titulo(titulo, Tipo.titulo3); accion() }
    } else {
        Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(8.dp), Alignment.CenterVertically) {
            Titulo(titulo, Tipo.titulo3, Modifier.weight(1f))
            accion()
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun PersonaTile(
    familiar: Familiar, seleccionada: Boolean, opciones: List<OpcionMenu>, modifier: Modifier = Modifier, elegir: () -> Unit,
) {
    var menu by remember { mutableStateOf(false) }
    Box(modifier) {
        Column(
            Modifier
                .width(156.dp)
                .tarjeta(
                    fondo = if (seleccionada) Tema.colores.tintaSuave else Tema.colores.superficie,
                    borde = if (seleccionada) Tema.colores.marca else Tema.colores.borde,
                    grosor = if (seleccionada) 2.dp else 1.5.dp,
                )
                .combinedClickable(
                    role = Role.Button, onClick = elegir,
                    onLongClickLabel = "Ver opciones de ${familiar.nombre}", onLongClick = { menu = true },
                )
                .semantics { selected = seleccionada }
                .padding(14.dp),
            Arrangement.spacedBy(10.dp),
        ) {
            Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) {
                FamiliarAvatar(familiar, 48.dp)
                Icono(
                    if (seleccionada) Iconos.Listo else Iconos.Circulo, 24.dp,
                    if (seleccionada) Tema.colores.marca else Tema.colores.iconoSuave,
                )
            }
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Texto(familiar.nombre, Tipo.encabezado, lineas = 1)
                Texto(
                    "${familiar.edad} años · ${familiar.parentesco.titulo}", Tipo.nota,
                    color = Tema.colores.textoSuave, lineas = 1,
                )
            }
        }
        MenuOpciones(menu, { menu = false }, opciones)
    }
}

@Composable
fun AgregarPersonaTile(modifier: Modifier = Modifier, accion: () -> Unit) {
    Column(
        modifier
            .width(104.dp)
            .bordePunteado()
            .clip(RoundedCornerShape(20.dp))
            .boton(etiqueta = "agregar una persona a tu cuidado", accion = accion)
            .padding(8.dp),
        Arrangement.spacedBy(10.dp, Alignment.CenterVertically),
        Alignment.CenterHorizontally,
    ) {
        Icono(Iconos.Mas, 34.dp)
        Texto("Agregar", Tipo.subtitulo, peso = FontWeight.Bold, color = Tema.colores.marca)
    }
}

@Composable
fun FamiliarCard(familiar: Familiar, seleccionada: Boolean = false, accion: () -> Unit) {
    val base = Modifier
        .fillMaxWidth()
        .tarjeta(
            borde = if (seleccionada) Tema.colores.marca else Tema.colores.borde,
            grosor = if (seleccionada) 2.dp else 1.dp,
        )
        .boton(accion = accion)
        .semantics { if (seleccionada) selected = true }
        .padding(16.dp)
    val datos = @Composable { modificador: Modifier ->
        Column(modificador, Arrangement.spacedBy(6.dp)) {
            Texto(familiar.nombreCompleto, Tipo.encabezado)
            TextoSuave("${familiar.parentesco.titulo} · ${familiar.edad} años", Tipo.subtitulo)
            InfoChip(familiar.tipoCuidado.titulo, familiar.tipoCuidado.icono)
        }
    }
    if (Tema.letraMuyGrande) {
        Column(base, Arrangement.spacedBy(12.dp)) { FamiliarAvatar(familiar); datos(Modifier) }
    } else {
        Row(base, Arrangement.spacedBy(16.dp), Alignment.CenterVertically) {
            FamiliarAvatar(familiar)
            datos(Modifier.weight(1f))
            Icono(Iconos.Adelante, 22.dp, Tema.colores.iconoSuave)
        }
    }
}

@Composable
fun AccesoRapidoTile(modulo: Modulo, modifier: Modifier = Modifier, accion: () -> Unit) {
    Column(
        modifier
            .tarjeta(18.dp)
            .boton(accion = accion)
            .padding(horizontal = 6.dp, vertical = 14.dp),
        Arrangement.spacedBy(10.dp),
        Alignment.CenterHorizontally,
    ) {
        Box(Modifier.heightIn(min = 48.dp), Alignment.Center) { Icono(modulo.icono, 34.dp) }
        Texto(
            modulo.titulo, Tipo.nota, peso = FontWeight.SemiBold, alinear = TextAlign.Center,
            lineas = 2, minimoLineas = 2,
        )
    }
}

/** Fila con icono, título, detalle y flecha. */
@Composable
fun FilaOpcion(
    icono: ImageVector, titulo: String, subtitulo: String, modifier: Modifier = Modifier,
    tipoSubtitulo: Tipo = Tipo.subtitulo, etiqueta: String? = null, accion: () -> Unit,
) {
    Row(
        modifier.fillMaxWidth().boton(accion = accion).padding(14.dp),
        Arrangement.spacedBy(14.dp),
        Alignment.CenterVertically,
    ) {
        Box(Modifier.widthIn(min = 44.dp).heightIn(min = 44.dp), Alignment.Center) { Icono(icono, 28.dp) }
        Column(Modifier.weight(1f), Arrangement.spacedBy(2.dp)) {
            Texto(titulo, Tipo.encabezado)
            TextoSuave(subtitulo, tipoSubtitulo)
        }
        if (etiqueta != null) {
            TextoSuave(
                etiqueta, Tipo.pie2,
                Modifier.clip(CircleShape).background(Tema.colores.rellenoSuave).padding(8.dp, 3.dp),
                peso = FontWeight.Bold,
            )
        }
        Icono(Iconos.Adelante, 22.dp, Tema.colores.iconoSuave)
    }
}

@Composable
fun ModuloFila(modulo: Modulo, modifier: Modifier = Modifier, accion: () -> Unit) = FilaOpcion(
    modulo.icono, modulo.titulo, modulo.subtitulo, modifier, Tipo.pie,
    if (modulo.disponible) null else "Pronto", accion,
)

@Composable
fun ListaModulos(modulos: List<Modulo>, abrir: (Modulo) -> Unit) {
    Column(Modifier.tarjeta()) {
        modulos.forEachIndexed { indice, modulo ->
            if (indice > 0) Separador(72.dp)
            ModuloFila(modulo) { abrir(modulo) }
        }
    }
}

@Composable
fun FilaDato(icono: ImageVector, titulo: String, valor: String) {
    Row(
        Modifier.fillMaxWidth().semantics(mergeDescendants = true) {}.padding(horizontal = 14.dp, vertical = 12.dp),
        Arrangement.spacedBy(14.dp),
    ) {
        Icono(icono, 26.dp)
        Column(Modifier.weight(1f), Arrangement.spacedBy(2.dp)) {
            TextoSuave(titulo, Tipo.pie)
            Texto(valor)
        }
    }
}

@Composable
fun EstadoVacioFamiliares(agregar: () -> Unit) {
    Column(
        Modifier.fillMaxWidth().bordePunteado().padding(20.dp),
        Arrangement.spacedBy(14.dp),
        Alignment.CenterHorizontally,
    ) {
        Icono(Iconos.ContactoNuevo, 64.dp)
        Texto("Aún no agregas a nadie", Tipo.encabezado, Modifier.semantics { heading() })
        TextoSuave(
            "Registra a la persona que cuidas para tener su información médica, medicamentos y citas en un solo lugar.",
            Tipo.subtitulo, alinear = TextAlign.Center,
        )
        BotonPrincipal("Agregar persona", accion = agregar)
        TextoSuave("Toma menos de un minuto.", Tipo.nota)
    }
}
