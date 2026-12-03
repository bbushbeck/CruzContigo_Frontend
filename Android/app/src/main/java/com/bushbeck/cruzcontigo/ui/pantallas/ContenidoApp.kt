package com.bushbeck.cruzcontigo.ui.pantallas

import androidx.activity.compose.BackHandler
import androidx.activity.compose.LocalActivity
import androidx.compose.animation.Crossfade
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.currentStateAsState
import androidx.lifecycle.repeatOnLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import com.bushbeck.cruzcontigo.model.Modulo
import com.bushbeck.cruzcontigo.service.ArchivosTemporales
import com.bushbeck.cruzcontigo.service.Biometria
import com.bushbeck.cruzcontigo.service.Bloqueo
import com.bushbeck.cruzcontigo.service.Sesion
import com.bushbeck.cruzcontigo.service.SincronizadorFichaEmergencia
import com.bushbeck.cruzcontigo.ui.componentes.*
import com.bushbeck.cruzcontigo.ui.tema.LetraLimitada
import com.bushbeck.cruzcontigo.ui.tema.Preferencias
import com.bushbeck.cruzcontigo.ui.tema.Tema
import com.bushbeck.cruzcontigo.ui.tema.Tipo
import com.bushbeck.cruzcontigo.viewmodel.AuthViewModel
import com.bushbeck.cruzcontigo.viewmodel.Estado
import com.bushbeck.cruzcontigo.viewmodel.FamiliaresStore
import com.bushbeck.cruzcontigo.viewmodel.SolicitudesDeFrida
import java.util.UUID
import kotlinx.coroutines.flow.first
import kotlinx.serialization.Serializable

/** Pantallas que se abren encima de las pestañas. */
@Serializable
sealed interface Ruta {
    @Serializable
    data object Pestanas : Ruta

    @Serializable
    data object AgregarFamiliar : Ruta

    @Serializable
    data class Perfil(val id: String) : Ruta

    @Serializable
    data class DeModulo(val modulo: String, val familiarID: String? = null) : Ruta

    companion object {
        fun perfil(id: UUID): Ruta = Perfil(id.toString())
        fun modulo(modulo: Modulo, familiarID: UUID?): Ruta = DeModulo(modulo.name, familiarID?.toString())
    }
}

val LocalFamiliares = staticCompositionLocalOf<FamiliaresStore> { error("Falta FamiliaresStore") }
val LocalAuth = staticCompositionLocalOf<AuthViewModel> { error("Falta AuthViewModel") }

private enum class Fase { acceso, bloqueada, abierta }

@Composable
fun ContenidoApp(codigoInvitacion: String?, alCerrarInvitacion: () -> Unit) {
    val auth = viewModel<AuthViewModel>()
    val familiares = viewModel<FamiliaresStore>()
    val ciclo = LocalLifecycleOwner.current.lifecycle
    val actividad = LocalActivity.current

    // RNF-01: si la API responde 401 en cualquier módulo, se vuelve a la pantalla de acceso.
    LaunchedEffect(Unit) { Sesion.expirada.collect { auth.sesionExpiro() } }

    // Tras un código reciente no se repide biometría; el bloqueo se arma al salir de la app.
    var autenticadoAntes by remember { mutableStateOf(auth.estaAutenticado) }
    LaunchedEffect(auth.estaAutenticado) {
        if (auth.estaAutenticado && !autenticadoAntes) Bloqueo.desbloquear()
        if (!auth.estaAutenticado) {
            familiares.vaciar()
            ArchivosTemporales.limpiar()
        }
        autenticadoAntes = auth.estaAutenticado
    }

    var hayBiometria by remember { mutableStateOf(actividad?.let { Biometria.disponible(it) } == true) }
    LaunchedEffect(ciclo) {
        ciclo.repeatOnLifecycle(Lifecycle.State.STARTED) {
            hayBiometria = actividad?.let { Biometria.disponible(it) } == true
        }
    }

    val dentro = auth.estaAutenticado && Preferencias.onboardingCompletado
    val fase = when {
        !dentro -> Fase.acceso
        Preferencias.bloqueoBiometrico && hayBiometria && !Bloqueo.desbloqueado -> Fase.bloqueada
        else -> Fase.abierta
    }

    CompositionLocalProvider(LocalAuth provides auth, LocalFamiliares provides familiares) {
        Box(Modifier.fillMaxSize().background(Tema.colores.fondo)) {
            // Al bloquear no hay transición: el contenido no debe quedar visible.
            Crossfade(
                fase, animationSpec = if (Tema.sinMovimiento || fase == Fase.bloqueada) snap() else tween(250),
                label = "fase",
            ) {
                when (it) {
                    Fase.acceso -> AccesoView(auth)
                    Fase.bloqueada -> BloqueoView()
                    Fase.abierta -> Navegacion()
                }
            }
        }
        if (fase == Fase.abierta && codigoInvitacion != null) {
            key(codigoInvitacion) { AceptarInvitacionView(codigoInvitacion, alCerrarInvitacion) }
        }
    }
}

@Composable
private fun BloqueoView() {
    val actividad = LocalActivity.current as? FragmentActivity
    val ciclo = LocalLifecycleOwner.current.lifecycle
    var intento by remember { mutableIntStateOf(0) }
    var intentando by remember { mutableStateOf(false) }

    LaunchedEffect(intento) {
        if (actividad == null) return@LaunchedEffect
        // El aviso del sistema solo se puede mostrar con la app en primer plano.
        ciclo.currentStateFlow.first { it.isAtLeast(Lifecycle.State.RESUMED) }
        intentando = true
        try {
            if (Biometria.autenticar(actividad)) Bloqueo.desbloquear()
        } finally {
            intentando = false
        }
    }

    Column(
        Modifier.fillMaxSize().background(Tema.colores.fondo).safeDrawingPadding().padding(horizontal = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Spacer(Modifier.weight(1f))
        BrandLogoView()
        TextoSuave("Tu información está protegida", Tipo.subtitulo, Modifier.padding(top = 28.dp))
        Spacer(Modifier.weight(1f))
        BotonPrincipal(
            "Desbloquear", Modifier.padding(bottom = 40.dp), Iconos.Huella, habilitado = !intentando,
        ) { intento++ }
    }
}

@Composable
private fun Navegacion() {
    val nav = rememberNavController()
    val familiares = LocalFamiliares.current

    LaunchedEffect(Unit) { if (familiares.estado == Estado.Inicial) familiares.cargar() }
    // HU-19: deja lista la ficha de emergencia de cada familiar para usarla sin red.
    LaunchedEffect(familiares.estado) {
        if (familiares.estado == Estado.Listo) SincronizadorFichaEmergencia.sincronizarTodas(familiares.familiares)
    }

    fun abrir(ruta: Ruta) = nav.navigate(ruta) { launchSingleTop = true }
    val regresar: () -> Unit = { nav.regresar() }
    val quieto = Tema.sinMovimiento

    NavHost(
        nav, Ruta.Pestanas, Modifier.fillMaxSize().background(Tema.colores.fondo),
        enterTransition = { if (quieto) EnterTransition.None else slideInHorizontally(tween(300)) { it } },
        exitTransition = { if (quieto) ExitTransition.None else slideOutHorizontally(tween(300)) { -it / 3 } },
        popEnterTransition = { if (quieto) EnterTransition.None else slideInHorizontally(tween(300)) { -it / 3 } },
        popExitTransition = { if (quieto) ExitTransition.None else slideOutHorizontally(tween(300)) { it } },
    ) {
        composable<Ruta.Pestanas> { PestanasView(::abrir) }
        composable<Ruta.AgregarFamiliar> {
            AltaPersonaView(regresar) { persona ->
                nav.navigate(Ruta.modulo(Modulo.fichaMedica, persona.id)) { popUpTo<Ruta.Pestanas>() }
            }
        }
        composable<Ruta.Perfil> {
            FamiliarDetailView(UUID.fromString(it.toRoute<Ruta.Perfil>().id), ::abrir, regresar)
        }
        composable<Ruta.DeModulo> {
            val ruta = it.toRoute<Ruta.DeModulo>()
            ModuloDestino(Modulo.valueOf(ruta.modulo), ruta.familiarID?.let(UUID::fromString), regresar)
        }
    }
}

/** Un doble toque en «Regresar» no debe cerrar también las pestañas. */
private fun NavHostController.regresar() {
    if (previousBackStackEntry != null) popBackStack()
}

@Composable
private fun ModuloDestino(modulo: Modulo, familiarID: UUID?, regresar: () -> Unit) {
    when {
        modulo == Modulo.redCuidado -> RedCuidadoView(familiarID, regresar)
        modulo == Modulo.recordatorios -> RecordatoriosView(familiarID, regresar)
        modulo == Modulo.accesibilidad -> AccesibilidadView(regresar)
        modulo == Modulo.medicamentos -> MedicationsView(familiarID, regresar)
        familiarID == null || !modulo.disponible -> ModuloPendienteView(modulo, regresar)
        modulo == Modulo.fichaMedica -> FichaMedicaView(familiarID, regresar)
        modulo == Modulo.emergencia -> FichaEmergenciaView(familiarID, regresar)
        modulo == Modulo.diario -> DiarioView(familiarID, regresar)
        modulo == Modulo.citas -> CitasView(familiarID, regresar)
    }
}

enum class Pestana(val titulo: String) {
    inicio("Inicio"), personas("Personas"), recordatorios("Recordatorios"), mas("Más");

    val icono: ImageVector
        get() = when (this) {
            inicio -> Iconos.Casa
            personas -> Iconos.Personas
            recordatorios -> Iconos.Campana
            mas -> Iconos.Menu
        }
}

@Composable
private fun PestanasView(abrir: (Ruta) -> Unit) {
    val familiares = LocalFamiliares.current
    val visibles = Pestana.entries.filter {
        when (it) {
            Pestana.inicio, Pestana.mas -> true
            Pestana.personas -> !Preferencias.lecturaFacil && !Preferencias.recibeCuidados
            Pestana.recordatorios -> !Preferencias.lecturaFacil
        }
    }
    var elegida by rememberSaveable { mutableStateOf(Pestana.inicio) }
    val pestana = if (elegida in visibles) elegida else Pestana.inicio
    val guardado = rememberSaveableStateHolder()
    var mostrarFrida by rememberSaveable { mutableStateOf(false) }
    var solicitud by remember { mutableStateOf<SolicitudesDeFrida.Solicitud?>(null) }

    val estadoCiclo by LocalLifecycleOwner.current.lifecycle.currentStateAsState()
    val pendiente = SolicitudesDeFrida.pendiente
    LaunchedEffect(pendiente, estadoCiclo) {
        if (pendiente == null || !estadoCiclo.isAtLeast(Lifecycle.State.STARTED)) return@LaunchedEffect
        val nueva = SolicitudesDeFrida.tomar() ?: return@LaunchedEffect
        elegida = Pestana.inicio
        if (nueva.pregunta != null) solicitud = nueva
        mostrarFrida = true
    }

    BackHandler(pestana != Pestana.inicio) { elegida = Pestana.inicio }

    Column(Modifier.fillMaxSize().background(Tema.colores.fondo)) {
        val lados = WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal)
        Box(Modifier.weight(1f).windowInsetsPadding(lados)) {
            guardado.SaveableStateProvider(pestana.name) {
                when (pestana) {
                    Pestana.inicio -> DashboardView(abrir, { elegida = it }) { mostrarFrida = true }
                    Pestana.personas -> PersonasView(abrir)
                    Pestana.recordatorios -> RecordatoriosView(null, regresar = null)
                    Pestana.mas -> MasView(abrir)
                }
            }
        }
        LetraLimitada(1f) { BarraPestanas(visibles, pestana) { elegida = it } }
    }

    if (mostrarFrida) {
        FridaView(
            familiarSeleccionado = familiares.seleccionada(Preferencias.personaSeleccionada)?.id,
            solicitud = solicitud,
            alTomarSolicitud = { solicitud = null },
            cerrar = {
                solicitud = null
                mostrarFrida = false
            },
            abrir = {
                solicitud = null
                mostrarFrida = false
                abrir(it)
            },
        )
    }
}

@Composable
private fun BarraPestanas(visibles: List<Pestana>, actual: Pestana, elegir: (Pestana) -> Unit) {
    Column(Modifier.background(Tema.colores.fondo)) {
        Separador()
        Row(
            Modifier
                .fillMaxWidth()
                .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom + WindowInsetsSides.Horizontal))
                .selectableGroup(),
        ) {
            visibles.forEach { pestana ->
                val color = if (pestana == actual) Tema.colores.marca else Tema.colores.textoSuave
                Column(
                    Modifier
                        .weight(1f)
                        .opcion(pestana == actual) { elegir(pestana) }
                        .semantics { role = Role.Tab }
                        .heightIn(min = 56.dp)
                        .padding(horizontal = 2.dp, vertical = 6.dp),
                    Arrangement.spacedBy(2.dp, Alignment.CenterVertically),
                    Alignment.CenterHorizontally,
                ) {
                    Icono(pestana.icono, 25.dp, color)
                    Texto(pestana.titulo, Tipo.pie2, Modifier, FontWeight.Medium, color, TextAlign.Center, lineas = 1)
                }
            }
        }
    }
}
