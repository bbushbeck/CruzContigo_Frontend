package com.bushbeck.cruzcontigo.ui.pantallas

import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.bushbeck.cruzcontigo.model.*
import com.bushbeck.cruzcontigo.ui.componentes.*
import com.bushbeck.cruzcontigo.ui.tema.Tema
import com.bushbeck.cruzcontigo.ui.tema.Tipo
import com.bushbeck.cruzcontigo.viewmodel.AccesosFichaViewModel
import com.bushbeck.cruzcontigo.viewmodel.Estado
import java.util.UUID
import kotlinx.coroutines.launch

@Composable
fun AccesosFichaView(familiarID: UUID, nombre: String, cerrar: () -> Unit) {
    val alcance = rememberCoroutineScope()
    val modelo = remember { AccesosFichaViewModel(familiarID) }
    var autorizando by remember { mutableStateOf(false) }
    var porRevocar by remember { mutableStateOf<MiembroAcceso?>(null) }
    LaunchedEffect(Unit) { modelo.cargar() }

    HojaCompleta(cerrar) {
        BarraHoja("Accesos", "Cerrar", alCancelar = cerrar)
        when (val estado = modelo.estado) {
            is Estado.Error ->
                EstadoErrorView(estado.mensaje, Modifier.weight(1f)) { alcance.launch { modelo.cargar() } }
            Estado.Listo -> Desplazable(Modifier.weight(1f), espacio = 24.dp, actualizar = modelo::cargar) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Titulo("¿Quién puede ver los datos médicos de $nombre?", Tipo.titulo2)
                    TextoSuave(
                        "Tú decides quién accede. Puedes retirar un acceso en cualquier momento y se aplica de inmediato.",
                        Tipo.subtitulo,
                    )
                }
                Miembros("Con acceso", modelo.activos, "Nadie más tiene acceso", !modelo.procesando) { porRevocar = it }
                if (modelo.vencidos.isNotEmpty()) {
                    Miembros("Vencidos", modelo.vencidos, "", !modelo.procesando) { porRevocar = it }
                }
                if (modelo.avisoDesactualizado) {
                    Etiqueta(
                        "El aviso de privacidad cambió. Actualiza la app para autorizar nuevos accesos.",
                        Iconos.Alerta, Tipo.nota, color = Tema.colores.marca,
                    )
                } else {
                    BotonPrincipal("Autorizar a alguien", habilitado = !modelo.procesando) { autorizando = true }
                }
                SeccionFicha(
                    "Historial de consentimientos", Iconos.Verificado,
                    if (modelo.historial.isEmpty()) "Aún no hay movimientos" else null,
                ) {
                    modelo.historial.forEachIndexed { indice, registro ->
                        if (indice > 0) Separador()
                        FilaConsentimiento(registro)
                    }
                }
            }
            else -> Cargando("Cargando accesos…", Modifier.weight(1f))
        }

        if (autorizando) AutorizarAccesoView(nombre, modelo::autorizar) { autorizando = false }
        porRevocar?.let { miembro ->
            DialogoConfirmar(
                "¿Retirar el acceso de ${miembro.nombreVisible}?",
                "Dejará de ver la información de $nombre desde su siguiente consulta. Quedará registrado.",
                "Retirar acceso", cerrar = { porRevocar = null },
            ) { alcance.launch { modelo.revocar(miembro) } }
        }
        DialogoAviso("No se pudo completar", modelo.error) { modelo.error = null }
    }
}

@Composable
private fun Miembros(
    titulo: String, miembros: List<MiembroAcceso>, vacio: String, habilitado: Boolean,
    revocar: (MiembroAcceso) -> Unit,
) = SeccionFicha(
    titulo, if (titulo == "Vencidos") Iconos.Reloj else Iconos.Personas, vacio.takeIf { miembros.isEmpty() },
) {
    miembros.forEachIndexed { indice, miembro ->
        if (indice > 0) Separador()
        val detalle = listOfNotNull(
            miembro.rol.titulo,
            miembro.relacion?.oNulo()?.replaceFirstChar { it.uppercase(esMX) },
            "Invitación pendiente".takeIf { miembro.estado == EstadoAcceso.invitado },
        ).joinToString(" · ")
        val vencido = miembro.estado == EstadoAcceso.vencido
        Row(
            Modifier.fillMaxWidth().padding(vertical = 8.dp), Arrangement.spacedBy(12.dp),
            Alignment.CenterVertically,
        ) {
            Column(
                Modifier.weight(1f).semantics(mergeDescendants = true) {}, Arrangement.spacedBy(2.dp),
            ) {
                Texto(
                    miembro.nombreVisible + if (miembro.esTuCuenta) " (tú)" else "", peso = FontWeight.SemiBold,
                )
                TextoSuave(detalle, Tipo.pie)
                miembro.venceEn?.let {
                    Texto(
                        if (vencido) "Venció el ${it.fechaAbreviada}" else "Vence el ${it.fechaHoraAbreviada}",
                        Tipo.pie, color = if (vencido) Tema.colores.marca else Tema.colores.textoSuave,
                    )
                }
            }
            if (miembro.revocable) {
                BotonTexto(
                    "Retirar", habilitado = habilitado, descripcion = "Retirar el acceso de ${miembro.nombreVisible}",
                ) { revocar(miembro) }
            }
        }
    }
}

@Composable
private fun FilaConsentimiento(registro: RegistroConsentimiento) {
    val otorga = registro.accion == RegistroConsentimiento.Accion.autorizar ||
        registro.accion == RegistroConsentimiento.Accion.compartirQR
    Row(
        Modifier.fillMaxWidth().semantics(mergeDescendants = true) {}.padding(vertical = 8.dp),
        Arrangement.spacedBy(12.dp),
    ) {
        Icono(
            if (otorga) Iconos.Listo else Iconos.No, 20.dp,
            if (otorga) Tema.colores.verde else Tema.colores.marca,
        )
        Column(Modifier.weight(1f), Arrangement.spacedBy(2.dp)) {
            Texto(registro.descripcion, Tipo.subtitulo)
            TextoSuave("${registro.fecha.fechaHoraAbreviada} · Aviso ${registro.versionAviso}", Tipo.pie)
        }
    }
}

@Composable
private fun AutorizarAccesoView(nombre: String, autorizar: suspend (SolicitudAcceso) -> String?, cerrar: () -> Unit) {
    val alcance = rememberCoroutineScope()
    var solicitud by remember { mutableStateOf(SolicitudAcceso(relacion = "", diasVigencia = 7)) }
    var intento by remember { mutableStateOf(false) }
    var guardando by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    HojaCompleta({ if (!guardando) cerrar() }) {
        BarraHoja("Autorizar acceso", puedeCancelar = !guardando, alCancelar = cerrar)
        Desplazable(Modifier.weight(1f), espacio = 24.dp) {
            TextoSuave("La persona debe tener una cuenta de CruzContigo con este número.", Tipo.subtitulo)
            CampoMarca(
                "Teléfono", "10 dígitos", solicitud.telefono, obligatorio = true, teclado = KeyboardType.Phone,
                error = "Escribe un teléfono de 10 dígitos."
                    .takeIf { intento && solicitud.telefono.digitos().length != 10 },
            ) { solicitud = solicitud.copy(telefono = it) }
            GrupoCampo("Tipo de acceso", obligatorio = true) {
                ChipSelector(RolAcceso.autorizables, solicitud.rol, { it.titulo }) {
                    solicitud = solicitud.copy(rol = it)
                }
                TextoSuave(solicitud.rol.descripcion, Tipo.nota)
            }
            if (solicitud.rol == RolAcceso.profesional) {
                val dias = solicitud.diasVigencia ?: 7
                GrupoCampo("Duración del acceso", obligatorio = true) {
                    Contador(
                        if (dias == 1) "1 día" else "$dias días", dias, SolicitudAcceso.diasProfesional,
                        Modifier.tarjeta(14.dp).padding(start = 16.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                    ) { solicitud = solicitud.copy(diasVigencia = it) }
                }
            } else {
                CampoMarca(
                    "Relación con $nombre (opcional)", "Ej. Hija, vecino, enfermera", solicitud.relacion.orEmpty(),
                ) { solicitud = solicitud.copy(relacion = it) }
            }
            AvisoPrivacidadCard(
                "Leí el aviso y autorizo compartir los datos médicos de $nombre.", solicitud.aceptaAviso,
                "Debes aceptar el aviso para continuar.".takeIf { intento && !solicitud.aceptaAviso },
            ) { solicitud = solicitud.copy(aceptaAviso = it) }
        }
        Column(Modifier.padding(24.dp, 12.dp), Arrangement.spacedBy(10.dp)) {
            if (intento) MensajeError(solicitud.errores.firstOrNull(), Tipo.nota)
            BotonPrincipal(if (guardando) "Autorizando…" else "Autorizar acceso", habilitado = !guardando) {
                intento = true
                if (solicitud.esValida) {
                    alcance.launch {
                        guardando = true
                        error = autorizar(solicitud)
                        guardando = false
                        if (error == null) cerrar()
                    }
                }
            }
        }
        DialogoAviso("No se pudo autorizar", error) { error = null }
    }
}
