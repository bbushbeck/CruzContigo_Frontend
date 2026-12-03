package com.bushbeck.cruzcontigo.ui.pantallas

import android.content.Intent
import android.provider.Settings
import android.view.accessibility.AccessibilityManager
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.bushbeck.cruzcontigo.service.abrirExterna
import com.bushbeck.cruzcontigo.ui.componentes.*
import com.bushbeck.cruzcontigo.ui.tema.Apariencia
import com.bushbeck.cruzcontigo.ui.tema.Preferencias
import com.bushbeck.cruzcontigo.ui.tema.Tema
import com.bushbeck.cruzcontigo.ui.tema.Tipo
import kotlin.math.roundToInt

@Composable
fun AccesibilidadView(regresar: () -> Unit) {
    val contexto = LocalContext.current
    val talkBack = remember {
        contexto.getSystemService(AccessibilityManager::class.java)?.isTouchExplorationEnabled == true
    }
    var confirmar by remember { mutableStateOf(false) }
    val prefs = Preferencias

    PantallaConRegreso(regresar) {
        Desplazable(Modifier.weight(1f), horizontal = 20.dp, arriba = 12.dp, espacio = 28.dp) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Titulo("Accesibilidad")
                TextoSuave("Ajusta la app a tu manera. Los cambios se ven al instante.")
            }
            Column(
                Modifier
                    .fillMaxWidth()
                    .semantics(mergeDescendants = true) {}
                    .tarjeta(18.dp, Tema.colores.tintaSuave, Tema.colores.marca.copy(alpha = 0.3f))
                    .padding(16.dp),
                Arrangement.spacedBy(8.dp),
            ) {
                Texto("Vista previa", Tipo.pie, peso = FontWeight.Bold, color = Tema.colores.marca)
                Texto("Rosa toma su medicamento a las 8:00", Tipo.encabezado)
                TextoSuave("Paracetamol 500 mg · 1 tableta después del desayuno.")
            }

            Seccion("Lectura") {
                Ajuste(
                    Iconos.VistaSimple, "Vista simplificada",
                    "Muestra solo las acciones esenciales y usa listas verticales.", prefs.lecturaFacil,
                ) { prefs.lecturaFacil = it }
                Separador(60.dp)
                Ajuste(
                    Iconos.Letra, "Letra para dislexia",
                    "Usa la tipografía OpenDyslexic, con letras de base más pesada que evitan confusiones como b/d o p/q.",
                    prefs.dislexia,
                ) { prefs.dislexia = it }
                Separador(60.dp)
                Ajuste(
                    Iconos.Negritas, "Texto en negritas",
                    "Hace todas las letras más gruesas y fáciles de distinguir.", prefs.textoEnNegritas,
                ) { prefs.textoEnNegritas = it }
                Separador(60.dp)
                Ajuste(
                    Iconos.Letra, "Usar tamaño de mi teléfono",
                    "Desactívalo para elegir un tamaño solo para esta app.", prefs.tamanoDelSistema,
                ) { prefs.tamanoDelSistema = it }
                if (!prefs.tamanoDelSistema) TamanoTexto()
            }

            Seccion("Apariencia") {
                Column(Modifier.padding(16.dp), Arrangement.spacedBy(12.dp)) {
                    EtiquetaAjuste(Iconos.Contraste, "Modo de color", "«Automática» sigue el ajuste de tu teléfono.")
                    SelectorApariencia()
                }
                Separador(60.dp)
                Ajuste(
                    Iconos.Contraste, "Más contraste", "Bordes y textos más marcados para ver mejor.",
                    prefs.masContraste,
                ) { prefs.masContraste = it }
            }

            Seccion("Movimiento y sensaciones") {
                Ajuste(
                    Iconos.Movimiento, "Reducir movimiento",
                    if (Tema.sinMovimiento && !prefs.reducirMovimiento) "Ya está activo desde los ajustes de tu teléfono."
                    else "Quita animaciones y deslizamientos entre pantallas.",
                    prefs.reducirMovimiento,
                ) { prefs.reducirMovimiento = it }
                Separador(60.dp)
                Ajuste(
                    Iconos.Vibracion, "Vibraciones",
                    "Una vibración suave confirma cuando eliges, guardas o hay un error.", prefs.vibraciones,
                ) { prefs.vibraciones = it }
            }

            Seccion("Lector de pantalla") {
                Column(Modifier.padding(16.dp), Arrangement.spacedBy(12.dp)) {
                    EtiquetaAjuste(
                        Iconos.Altavoz, if (talkBack) "TalkBack está activo" else "TalkBack",
                        "La app tiene etiquetas para que TalkBack lea botones, opciones y avisos. Se activa en Ajustes › Accesibilidad › TalkBack.",
                    )
                    BotonTenue("Abrir Ajustes", icono = Iconos.Ajustes) {
                        contexto.abrirExterna(
                            Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS), "No se pudieron abrir los ajustes.",
                        )
                    }
                }
            }
            BotonTexto("Restablecer ajustes", Modifier.fillMaxWidth(), Tipo.encabezado) { confirmar = true }
        }
    }
    if (confirmar) {
        DialogoConfirmar(
            "¿Restablecer los ajustes de accesibilidad?", confirmar = "Restablecer",
            cerrar = { confirmar = false }, accion = prefs::restablecer,
        )
    }
}

@Composable
private fun Seccion(titulo: String, contenido: @Composable ColumnScope.() -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Titulo(titulo, Tipo.titulo3)
        Column(Modifier.fillMaxWidth().tarjeta(), content = contenido)
    }
}

@Composable
private fun EtiquetaAjuste(icono: ImageVector, titulo: String, detalle: String) {
    Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
        Icono(icono, 28.dp)
        Column(Modifier.weight(1f), Arrangement.spacedBy(3.dp)) {
            Texto(titulo, Tipo.encabezado)
            TextoSuave(detalle, Tipo.subtitulo)
        }
    }
}

@Composable
private fun Ajuste(
    icono: ImageVector, titulo: String, detalle: String, valor: Boolean, cambiar: (Boolean) -> Unit,
) = FilaInterruptor(valor, cambiar, Modifier.padding(16.dp)) { EtiquetaAjuste(icono, titulo, detalle) }

@Composable
private fun TamanoTexto() {
    val nombre = Preferencias.nombresTamano[Preferencias.indiceTamano.coerceIn(Preferencias.tamanos.indices)]
    // El tamaño se aplica al soltar: si cambiara al arrastrar, la barra se movería bajo el dedo.
    var valor by remember(Preferencias.indiceTamano) { mutableFloatStateOf(Preferencias.indiceTamano.toFloat()) }
    Column(Modifier.padding(start = 16.dp, end = 16.dp, bottom = 16.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("A", fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
            Slider(
                value = valor,
                onValueChange = { valor = it },
                onValueChangeFinished = { Preferencias.indiceTamano = valor.roundToInt() },
                valueRange = 0f..Preferencias.tamanos.lastIndex.toFloat(),
                steps = Preferencias.tamanos.size - 2,
                modifier = Modifier.weight(1f).semantics {
                    contentDescription = "Tamaño del texto"
                    stateDescription = nombre
                },
            )
            Text("A", fontSize = 28.sp, fontWeight = FontWeight.SemiBold)
        }
        TextoSuave(nombre, Tipo.nota)
    }
}

@Composable
private fun SelectorApariencia() {
    VibrarAlCambiar(Preferencias.apariencia)
    Cuadricula(Apariencia.entries, if (Tema.letraMuyGrande) 220.dp else 84.dp, 10.dp) { opcion, modificador ->
        val activa = Preferencias.apariencia == opcion
        val color = if (activa) Color.White else Tema.colores.texto
        Column(
            modificador
                .coloreado(activa, 14.dp)
                .opcion(activa) { Preferencias.apariencia = opcion }
                .heightIn(min = 72.dp)
                .padding(6.dp),
            Arrangement.spacedBy(6.dp, Alignment.CenterVertically),
            Alignment.CenterHorizontally,
        ) {
            Icono(opcion.icono, 30.dp, color)
            Texto(opcion.titulo, Tipo.nota, peso = FontWeight.SemiBold, color = color, alinear = TextAlign.Center)
        }
    }
}
