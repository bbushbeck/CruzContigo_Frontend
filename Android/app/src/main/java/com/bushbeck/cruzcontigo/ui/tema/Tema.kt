package com.bushbeck.cruzcontigo.ui.tema

import android.animation.ValueAnimator
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.sp
import com.bushbeck.cruzcontigo.R

/** Mismos colores que la app de iOS, con su variante oscura y de más contraste. */
@Immutable
data class Colores(
    val oscuro: Boolean,
    val marca: Color,
    val rojoSolido: Color,
    val fondo: Color,
    val superficie: Color,
    val fondoAgrupado: Color,
    val celda: Color,
    val borde: Color,
    val separador: Color,
    val texto: Color,
    val textoSuave: Color,
    val marcador: Color,
    val iconoSuave: Color,
    val rellenoSuave: Color,
    val tintaSuave: Color,
    val verde: Color,
    val naranja: Color,
    val avatares: List<Color>,
)

private fun coloresClaros(contraste: Boolean): Colores {
    val marca = if (contraste) Color(0.62f, 0.05f, 0.09f) else Color(0.86f, 0.11f, 0.14f)
    val secundario = Color(0x993C3C43)
    return Colores(
        oscuro = false,
        marca = marca,
        rojoSolido = marca,
        fondo = Color.White,
        superficie = Color.White,
        fondoAgrupado = Color(0xFFF2F2F7),
        celda = Color.White,
        borde = if (contraste) Color(0.45f, 0.45f, 0.45f) else Color(0.90f, 0.90f, 0.90f),
        separador = if (contraste) Color(0.45f, 0.45f, 0.45f) else Color(0x4A3C3C43),
        texto = Color.Black,
        textoSuave = if (contraste) Color.Black else secundario,
        marcador = if (contraste) secundario else Color(0x4D3C3C43),
        iconoSuave = if (contraste) secundario else Color(0.58f, 0.58f, 0.58f),
        rellenoSuave = Color(0x1F767680),
        tintaSuave = Color(0.86f, 0.11f, 0.14f, 0.07f),
        verde = if (contraste) Color(0xFF248A3D) else Color(0xFF34C759),
        naranja = if (contraste) Color(0xFFC93400) else Color(0xFFFF9500),
        avatares = listOf(
            marca, Color(0.11f, 0.40f, 0.70f), Color(0.05f, 0.47f, 0.40f),
            Color(0.70f, 0.36f, 0.04f), Color(0.42f, 0.27f, 0.66f),
        ),
    )
}

private fun coloresOscuros(contraste: Boolean): Colores {
    val marca = if (contraste) Color(1f, 0.62f, 0.62f) else Color(0.94f, 0.48f, 0.48f)
    val secundario = Color(0x99EBEBF5)
    return Colores(
        oscuro = true,
        marca = marca,
        rojoSolido = if (contraste) Color(0.62f, 0.12f, 0.14f) else Color(0.74f, 0.20f, 0.22f),
        fondo = Color.Black,
        superficie = Color(0.11f, 0.11f, 0.12f),
        fondoAgrupado = Color.Black,
        celda = Color(0xFF1C1C1E),
        borde = if (contraste) Color(0.62f, 0.62f, 0.62f) else Color(0.30f, 0.30f, 0.30f),
        separador = if (contraste) Color(0.62f, 0.62f, 0.62f) else Color(0x99545458),
        texto = Color.White,
        textoSuave = if (contraste) Color.White else secundario,
        marcador = if (contraste) secundario else Color(0x4DEBEBF5),
        iconoSuave = if (contraste) secundario else Color(0.56f, 0.56f, 0.56f),
        rellenoSuave = Color.White.copy(alpha = 0.13f),
        tintaSuave = Color(0.94f, 0.48f, 0.48f, 0.16f),
        verde = Color(0xFF30D158),
        naranja = Color(0xFFFF9F0A),
        avatares = listOf(
            marca, Color(0.45f, 0.66f, 0.95f), Color(0.35f, 0.78f, 0.66f),
            Color(0.97f, 0.65f, 0.33f), Color(0.74f, 0.62f, 0.96f),
        ),
    )
}

/** Escala tipográfica de iOS, en puntos. */
enum class Tipo(private val puntos: Float, private val interlineado: Float, private val peso: FontWeight) {
    titulo0(34f, 41f, FontWeight.Normal),
    titulo1(28f, 34f, FontWeight.Normal),
    titulo2(22f, 28f, FontWeight.Normal),
    titulo3(20f, 25f, FontWeight.Normal),
    encabezado(17f, 22f, FontWeight.SemiBold),
    cuerpo(17f, 22f, FontWeight.Normal),
    subtitulo(15f, 20f, FontWeight.Normal),
    nota(13f, 18f, FontWeight.Normal),
    pie(12f, 16f, FontWeight.Normal),
    pie2(11f, 13f, FontWeight.Normal);

    /** Estilo con las preferencias de lectura aplicadas. */
    fun estilo(peso: FontWeight? = null): TextStyle {
        val negritas = Preferencias.textoEnNegritas
        if (Preferencias.dislexia) {
            val enfatico = ordinal <= encabezado.ordinal || negritas || (peso ?: this.peso) >= FontWeight.SemiBold
            return TextStyle(
                fontFamily = openDyslexic,
                fontWeight = if (enfatico) FontWeight.Bold else FontWeight.Normal,
                fontSize = (puntos * 0.92f).sp,
                lineHeight = (interlineado * 1.15f).sp,
                letterSpacing = (-1).sp,
            )
        }
        return TextStyle(
            fontFamily = FontFamily.Default,
            fontWeight = if (negritas) FontWeight.Bold else peso ?: this.peso,
            fontSize = puntos.sp,
            lineHeight = interlineado.sp,
        )
    }
}

private val openDyslexic = FontFamily(
    Font(R.font.opendyslexic_regular, FontWeight.Normal),
    Font(R.font.opendyslexic_bold, FontWeight.Bold),
)

private val LocalColores = staticCompositionLocalOf { coloresClaros(false) }

/** Densidad con el tamaño de letra elegido; los diálogos la pierden y hay que volver a darla. */
private val LocalDensidadApp = staticCompositionLocalOf<Density?> { null }

object Tema {
    val colores: Colores
        @Composable @ReadOnlyComposable get() = LocalColores.current

    val esOscuro: Boolean
        @Composable get() = when (Preferencias.apariencia) {
            Apariencia.sistema -> isSystemInDarkTheme()
            Apariencia.clara -> false
            Apariencia.oscura -> true
        }

    /** La letra es tan grande que conviene apilar el contenido. */
    val letraMuyGrande: Boolean
        @Composable @ReadOnlyComposable get() = LocalDensity.current.fontScale >= 1.6f

    /** Muestra listas verticales y solo lo esencial. */
    val simplificado: Boolean
        @Composable @ReadOnlyComposable get() = letraMuyGrande || Preferencias.lecturaFacil

    /** Considera el ajuste de la app y «Quitar animaciones» de Android. */
    val sinMovimiento: Boolean
        get() = Preferencias.reducirMovimiento || !ValueAnimator.areAnimatorsEnabled()
}

@Composable
fun TemaCruzContigo(contenido: @Composable () -> Unit) {
    val colores =
        if (Tema.esOscuro) coloresOscuros(Preferencias.masContraste) else coloresClaros(Preferencias.masContraste)
    val base = if (colores.oscuro) darkColorScheme() else lightColorScheme()
    // Los controles de Material (fechas, menús, interruptores) toman los colores de la marca.
    val esquema = base.copy(
        primary = colores.marca,
        onPrimary = if (colores.oscuro) Color.Black else Color.White,
        primaryContainer = colores.rojoSolido,
        onPrimaryContainer = Color.White,
        secondary = colores.marca,
        secondaryContainer = colores.rojoSolido,
        onSecondaryContainer = Color.White,
        tertiary = colores.marca,
        tertiaryContainer = colores.rojoSolido,
        onTertiaryContainer = Color.White,
        error = colores.marca,
        background = colores.fondo,
        onBackground = colores.texto,
        surface = colores.fondo,
        onSurface = colores.texto,
        onSurfaceVariant = colores.texto.copy(alpha = 0.75f),
        surfaceTint = Color.Transparent,
        surfaceContainerLowest = colores.celda,
        surfaceContainerLow = colores.celda,
        surfaceContainer = colores.celda,
        surfaceContainerHigh = colores.celda,
        surfaceContainerHighest = if (colores.oscuro) Color(0xFF2C2C2E) else Color(0xFFF2F2F7),
        outline = colores.borde,
        outlineVariant = colores.separador,
    )
    val sistema = LocalDensity.current
    val densidad = if (Preferencias.tamanoDelSistema) sistema else Density(
        sistema.density, Preferencias.tamanos[Preferencias.indiceTamano.coerceIn(Preferencias.tamanos.indices)],
    )
    MaterialTheme(colorScheme = esquema) {
        CompositionLocalProvider(
            LocalColores provides colores,
            LocalDensidadApp provides densidad,
            LocalDensity provides densidad,
            LocalContentColor provides colores.texto,
            LocalTextStyle provides Tipo.cuerpo.estilo(),
            content = contenido,
        )
    }
}

/** Dentro de una hoja o un diálogo, vuelve a aplicar el tamaño de letra y los estilos de la app. */
@Composable
fun EnVentana(contenido: @Composable () -> Unit) {
    CompositionLocalProvider(
        LocalDensity provides (LocalDensidadApp.current ?: LocalDensity.current),
        LocalContentColor provides Tema.colores.texto,
        LocalTextStyle provides Tipo.cuerpo.estilo(),
        content = contenido,
    )
}

/** Limita cuánto crece la letra donde no hay espacio, como las pestañas o el nombre de la app. */
@Composable
fun LetraLimitada(maximo: Float, contenido: @Composable () -> Unit) {
    val densidad = LocalDensity.current
    val limitada = Density(densidad.density, densidad.fontScale.coerceAtMost(maximo))
    CompositionLocalProvider(
        LocalDensity provides if (densidad.fontScale > maximo) limitada else densidad,
        content = contenido,
    )
}
