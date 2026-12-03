package com.bushbeck.cruzcontigo.ui.pantallas

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.autofill.ContentType
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.contentType
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewModelScope
import com.bushbeck.cruzcontigo.model.RolUsuario
import com.bushbeck.cruzcontigo.model.digitos
import com.bushbeck.cruzcontigo.service.AuthService
import com.bushbeck.cruzcontigo.service.intentar
import com.bushbeck.cruzcontigo.ui.componentes.*
import com.bushbeck.cruzcontigo.ui.tema.Preferencias
import com.bushbeck.cruzcontigo.ui.tema.Tema
import com.bushbeck.cruzcontigo.ui.tema.Tipo
import com.bushbeck.cruzcontigo.viewmodel.AuthViewModel
import kotlinx.coroutines.launch

/** Paso 1: verificar el teléfono. Paso 2: elegir cómo se usará la app. */
@Composable
fun AccesoView(auth: AuthViewModel) {
    Box(Modifier.fillMaxSize().background(Tema.colores.fondo).safeDrawingPadding()) {
        if (auth.estaAutenticado) ElegirRolView(auth) else VerificarTelefonoView(auth)
    }
}

@Composable
private fun VerificarTelefonoView(auth: AuthViewModel) {
    // La verificación sigue aunque la pantalla cambie al paso 2.
    fun lanzar(accion: suspend () -> Unit) = auth.viewModelScope.launch { accion() }

    Desplazable(arriba = 24.dp, espacio = 28.dp) {
        BrandLogoView()
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Texto("PASO 1 DE 2", Tipo.pie, peso = FontWeight.Bold, color = Tema.colores.marca)
            Titulo(if (auth.esperandoCodigo) "Verifica tu número" else "Ingresa tu número")
            if (auth.esperandoCodigo) {
                val fuerte = Tema.colores.texto
                Text(
                    buildAnnotatedString {
                        append("Te enviamos un código de 6 dígitos al ")
                        withStyle(SpanStyle(color = fuerte, fontWeight = FontWeight.Bold)) { append(auth.telefono) }
                    },
                    color = Tema.colores.textoSuave,
                    style = Tipo.cuerpo.estilo(),
                )
            } else {
                TextoSuave("Te enviaremos un código para confirmar tu identidad.")
            }
        }
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            if (auth.esperandoCodigo) {
                TextoSuave("Ingresa el código para continuar.", Tipo.subtitulo)
                CampoCodigo(auth.codigo, 6) { auth.codigo = it }
            } else {
                TextoSuave("Número telefónico", Tipo.subtitulo)
                CampoBorde(
                    auth.telefono, { auth.telefono = it }, "+52 81 1234 5678", etiqueta = "Número telefónico",
                    teclado = KeyboardType.Phone, alto = 56.dp, resaltarFoco = true,
                    modifierCampo = Modifier.semantics { contentType = ContentType.PhoneNumber },
                )
            }
        }
        if (auth.esperandoCodigo) {
            Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                TextoSuave("¿No recibiste el código?", Tipo.subtitulo)
                BotonTexto(
                    if (auth.cargando) "Reenviando…" else "Reenviar código", habilitado = !auth.cargando,
                ) { lanzar(auth::solicitarCodigo) }
            }
        }
        auth.mensajeError?.let {
            Texto(
                it, Tipo.nota, Modifier.fillMaxWidth(), color = Tema.colores.marca, alinear = TextAlign.Center,
            )
        }
        Column(
            Modifier.fillMaxWidth(), Arrangement.spacedBy(12.dp), Alignment.CenterHorizontally,
        ) {
            BotonPrincipal(
                when {
                    auth.cargando -> "Un momento…"
                    auth.esperandoCodigo -> "Verificar y continuar"
                    else -> "Enviar código"
                },
                habilitado = if (auth.esperandoCodigo) auth.puedeVerificar else auth.puedeSolicitarCodigo,
            ) { lanzar(if (auth.esperandoCodigo) auth::verificarCodigo else auth::solicitarCodigo) }
            if (auth.esperandoCodigo) {
                BotonTexto("Cambiar número telefónico", habilitado = !auth.cargando, accion = auth::cambiarNumero)
            }
            NotaProtegida()
        }
    }
}

@Composable
fun NotaProtegida(texto: String = "Tu información se mantiene protegida.") = Etiqueta(
    texto, Iconos.Candado, Tipo.nota, Modifier.fillMaxWidth().padding(top = 8.dp),
    color = Tema.colores.textoSuave, alinear = Arrangement.Center,
)

/** Casillas del código. Un solo campo recibe el teclado, el pegado y el autocompletado del SMS. */
@Composable
private fun CampoCodigo(codigo: String, largo: Int, cambiar: (String) -> Unit) {
    var enfocado by remember { mutableStateOf(false) }
    BasicTextField(
        // El cursor siempre va al final.
        value = TextFieldValue(codigo, TextRange(codigo.length)),
        onValueChange = { cambiar(it.text.digitos().take(largo)) },
        modifier = Modifier
            .fillMaxWidth()
            .onFocusChanged { enfocado = it.isFocused }
            .semantics {
                contentDescription = "Código de $largo dígitos"
                contentType = ContentType.SmsOtpCode
            },
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
        singleLine = true,
        decorationBox = {
            Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(8.dp)) {
                repeat(largo) { indice ->
                    val activa = enfocado && indice == codigo.length
                    Box(
                        Modifier
                            .weight(1f)
                            .heightIn(min = 60.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(Tema.colores.superficie)
                            .border(
                                2.dp, if (activa) Tema.colores.marca else Tema.colores.borde, RoundedCornerShape(14.dp),
                            ),
                        Alignment.Center,
                    ) {
                        if (activa) Box(Modifier.size(2.dp, 28.dp).background(Tema.colores.marca))
                        else Texto(codigo.getOrNull(indice)?.toString().orEmpty(), Tipo.titulo2, peso = FontWeight.SemiBold)
                    }
                }
            }
        },
    )
}

@Composable
private fun ElegirRolView(auth: AuthViewModel) {
    var rol by remember { mutableStateOf(RolUsuario.cuidador) }
    Column(Modifier.fillMaxSize().padding(horizontal = 24.dp)) {
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(top = 12.dp, bottom = 16.dp),
            Arrangement.spacedBy(24.dp),
        ) {
            Column(Modifier.fillMaxWidth(), Arrangement.spacedBy(2.dp), Alignment.CenterHorizontally) {
                NombreMarca(Tipo.titulo2)
                TextoSuave("Cuidar es estar juntos", Tipo.nota)
            }
            BarraProgreso(0.5f)
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Texto("PASO 2 DE 2", Tipo.pie, peso = FontWeight.Bold, color = Tema.colores.marca)
                Titulo("¿Cómo usarás\nCruzContigo?")
                TextoSuave("Elige la opción que mejor te describa.")
            }
            TarjetasRol(rol) { rol = it }
        }
        BotonPrincipal("Continuar") { guardarRol(auth, rol, terminar = true) }
        TextoSuave(
            "Podrás cambiar tu perfil más adelante.", Tipo.nota,
            Modifier.fillMaxWidth().padding(top = 14.dp, bottom = 24.dp), TextAlign.Center,
        )
    }
}

/** Guarda el rol en el teléfono y lo envía a la API sin hacer esperar a la persona. */
private fun guardarRol(auth: AuthViewModel, rol: RolUsuario, terminar: Boolean = false) {
    Preferencias.rol = rol
    auth.viewModelScope.launch { intentar { AuthService.actualizarRolPreferido(rol) } }
    if (terminar) Preferencias.onboardingCompletado = true
}

@Composable
private fun TarjetasRol(rol: RolUsuario, elegir: (RolUsuario) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        RolUsuario.entries.forEach { opcion ->
            val cuidador = opcion == RolUsuario.cuidador
            val elegida = opcion == rol
            Row(
                Modifier
                    .fillMaxWidth()
                    .tarjeta(
                        fondo = if (elegida) Tema.colores.tintaSuave else Tema.colores.superficie,
                        borde = if (elegida) Tema.colores.marca else Tema.colores.borde,
                        grosor = 2.dp,
                    )
                    .opcion(elegida) { elegir(opcion) }
                    .padding(start = 20.dp, top = 20.dp, bottom = 20.dp, end = 14.dp),
                Arrangement.spacedBy(16.dp),
                Alignment.CenterVertically,
            ) {
                Box(Modifier.size(56.dp), Alignment.Center) {
                    Icono(if (cuidador) Iconos.PersonasContorno else Iconos.CorazonContorno, 34.dp)
                }
                Column(Modifier.weight(1f), Arrangement.spacedBy(4.dp)) {
                    Texto(opcion.titulo, Tipo.encabezado)
                    TextoSuave(
                        if (cuidador) "Quiero cuidar a un familiar\no a otra persona."
                        else "Quiero consultar mi salud\ny recibir apoyo.",
                        Tipo.subtitulo,
                    )
                }
                Icono(
                    if (elegida) Iconos.Listo else Iconos.Circulo, 24.dp,
                    if (elegida) Tema.colores.marca else Tema.colores.iconoSuave,
                    modifier = Modifier.align(Alignment.Top),
                )
            }
        }
    }
}

@Composable
fun CambiarRolView(cerrar: () -> Unit) {
    val auth = LocalAuth.current
    var rol by remember { mutableStateOf(Preferencias.rol) }
    HojaInferior(cerrar) {
        Column(
            Modifier.verticalScroll(rememberScrollState()).padding(start = 24.dp, end = 24.dp, bottom = 32.dp),
            Arrangement.spacedBy(24.dp),
        ) {
            Titulo("¿Cómo usas CruzContigo?", Tipo.titulo2)
            TarjetasRol(rol) { rol = it }
            BotonPrincipal("Guardar") {
                guardarRol(auth, rol)
                cerrar()
            }
        }
    }
}
