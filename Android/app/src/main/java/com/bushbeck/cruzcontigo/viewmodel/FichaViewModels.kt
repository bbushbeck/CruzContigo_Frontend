package com.bushbeck.cruzcontigo.viewmodel

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import com.bushbeck.cruzcontigo.model.*
import com.bushbeck.cruzcontigo.service.*
import java.time.Instant
import java.util.UUID

class FichaMedicaViewModel(private val familiarID: UUID) : ViewModel() {
    /** `null` con estado `Listo` significa que la persona aún no tiene ficha. */
    var ficha by mutableStateOf<FichaMedica?>(null)
        private set
    var estado by mutableStateOf<Estado>(Estado.Cargando)
        private set

    val borrador get() = ficha ?: FichaMedica(familiarID)

    suspend fun cargar() {
        estado = Estado.Cargando
        intentar { FichaMedicaRepository.obtener(familiarID) }
            .onSuccess {
                ficha = it
                estado = Estado.Listo
            }
            .onFailure { if (it is APIError.SinAcceso) perderAcceso(it.mensaje) else estado = Estado.Error(it.mensaje) }
    }

    /** Devuelve `null` si se guardó; si no, el mensaje de error. */
    suspend fun guardar(nueva: FichaMedica): String? {
        if (!nueva.esValida) return nueva.errores.joinToString("\n")
        return intentar { FichaMedicaRepository.guardar(nueva.copy(ultimaActualizacion = Instant.now())) }
            .onSuccess {
                ficha = it
                estado = Estado.Listo
            }
            .onFailure { if (it is APIError.SinAcceso) perderAcceso(it.mensaje) }
            .exceptionOrNull()?.mensaje
    }

    /** Sin permiso no se conservan en memoria los datos que ya se habían descargado. */
    private fun perderAcceso(mensaje: String) {
        ficha = null
        FichasEmergenciaGuardadas.eliminar(familiarID)
        estado = Estado.SinAcceso(mensaje)
    }
}

class FichaEmergenciaViewModel(private val familiarID: UUID) : ViewModel() {
    var ficha by mutableStateOf<FichaEmergencia?>(null)
        private set

    /** `Listo` sin ficha significa que no hay datos guardados. */
    var estado by mutableStateOf<Estado>(Estado.Cargando)
        private set

    /** La ficha que se muestra es la copia guardada, no la del servidor. */
    var sinConexion by mutableStateOf(false)
        private set
    var procesandoQR by mutableStateOf(false)
        private set
    var errorQR by mutableStateOf<String?>(null)

    /**
     * Primero muestra la copia guardada (abre al instante y en modo avión) y después
     * intenta actualizarla. Sin datos del familiar (la lista no cargó) solo usa la copia.
     */
    suspend fun cargar(familiar: Familiar?) {
        enDisco { FichasEmergenciaGuardadas.obtener(familiarID) }?.let {
            ficha = it
            estado = Estado.Listo
        }
        if (familiar == null) {
            sinConexion = true
            estado = Estado.Listo
            return
        }
        intentar { SincronizadorFichaEmergencia.sincronizar(familiar) }
            .onSuccess {
                ficha = it
                sinConexion = false
                estado = Estado.Listo
            }
            .onFailure {
                if (it is APIError.SinAcceso) {
                    ficha = null
                    estado = Estado.SinAcceso(it.mensaje)
                } else {
                    sinConexion = true
                    estado = Estado.Listo
                }
            }
    }

    suspend fun cambiarQR(consentido: Boolean, familiar: Familiar?): Boolean {
        procesandoQR = true
        try {
            val solicitud =
                if (consentido) SolicitudQR(true, AvisoPrivacidad.version, aceptaAviso = true) else SolicitudQR(false)
            return intentar {
                RemoteAccesosRepository.cambiarQR(solicitud, familiarID)
                cargar(familiar)
            }.onFailure { errorQR = it.mensaje }.isSuccess
        } finally {
            procesandoQR = false
        }
    }
}

class EditFichaMedicaViewModel(
    inicial: FichaMedica,
    private val onGuardar: suspend (FichaMedica) -> String?,
) {
    enum class Paso { sangre, alergias, enfermedades, detalles }

    var ficha by mutableStateOf(inicial)
    var paso by mutableStateOf(Paso.sangre)

    /** Una ficha guardada siempre tiene tipo sanguíneo (aunque sea «No lo sé»). */
    val esNueva = inicial.tipoSanguineo == null

    /** `null` mientras la pregunta no se ha contestado. */
    var tieneAlergias by mutableStateOf(respuestaInicial(inicial.alergias.isEmpty()))
    var tieneEnfermedades by mutableStateOf(respuestaInicial(inicial.enfermedades.isEmpty()))
    var otraAlergia by mutableStateOf("")
    var otraEnfermedad by mutableStateOf("")
    var medicoTratante by mutableStateOf(inicial.medicoTratante.orEmpty())
    var institucionSalud by mutableStateOf(inicial.institucionSalud.orEmpty())
    var antecedentes by mutableStateOf(inicial.antecedentes.orEmpty())
    var observaciones by mutableStateOf(inicial.observaciones.orEmpty())
    var mostrarError by mutableStateOf(false)
        private set
    var guardando by mutableStateOf(false)
        private set
    var errorGuardado by mutableStateOf<String?>(null)

    private val original = inicial.copy(tipoSanguineo = inicial.tipoSanguineo ?: TipoSanguineo.desconocido)

    private fun respuestaInicial(vacia: Boolean): Boolean? = if (!vacia) true else if (esNueva) null else false

    val fichaFinal: FichaMedica
        get() = ficha.copy(
            tipoSanguineo = ficha.tipoSanguineo ?: TipoSanguineo.desconocido,
            alergias = if (tieneAlergias == true) ficha.alergias else emptyList(),
            enfermedades = if (tieneEnfermedades == true) ficha.enfermedades else emptyList(),
            medicoTratante = medicoTratante.oNulo(),
            institucionSalud = institucionSalud.oNulo(),
            antecedentes = antecedentes.oNulo(),
            observaciones = observaciones.oNulo(),
        )

    val hayCambios get() = fichaFinal != original || otraAlergia.isNotBlank() || otraEnfermedad.isNotBlank()

    val esUltimoPaso get() = paso == Paso.detalles
    val numeroPaso get() = paso.ordinal + 1
    val progreso get() = numeroPaso.toFloat() / Paso.entries.size

    /** Error del paso actual; se muestra solo después de intentar avanzar. */
    val errorPaso: String?
        get() = when (paso) {
            Paso.sangre -> null
            Paso.alergias -> when {
                tieneAlergias == null -> "Elija Sí o No."
                tieneAlergias == true && ficha.alergias.isEmpty() -> "Toque al menos una alergia o elija No."
                else -> null
            }
            Paso.enfermedades -> when {
                tieneEnfermedades == null -> "Elija Sí o No."
                tieneEnfermedades == true && ficha.enfermedades.isEmpty() ->
                    "Toque al menos una enfermedad o elija No."
                else -> null
            }
            Paso.detalles -> errorMedico ?: errorInstitucion ?: errorAntecedentes ?: errorObservaciones
        }

    val errorMedico get() = limite(medicoTratante, 120)
    val errorInstitucion get() = limite(institucionSalud, 120)
    val errorAntecedentes get() = limite(antecedentes, 4000)
    val errorObservaciones get() = limite(observaciones, 1000)

    private fun limite(texto: String, maximo: Int) =
        if (texto.length > maximo) "Use $maximo letras como máximo." else null

    /** Avanza si el paso está completo. Devuelve `false` si hay algo que corregir. */
    fun siguiente(): Boolean {
        agregarPendientes()
        mostrarError = errorPaso != null
        if (mostrarError) return false
        Paso.entries.getOrNull(paso.ordinal + 1)?.let { paso = it }
        return true
    }

    fun atras() {
        mostrarError = false
        Paso.entries.getOrNull(paso.ordinal - 1)?.let { paso = it }
    }

    val opcionesAlergia get() = opciones(alergiasComunes, ficha.alergias.map { it.nombre })
    val opcionesEnfermedad get() = opciones(enfermedadesComunes, ficha.enfermedades.map { it.nombre })

    fun tieneAlergia(nombre: String) = ficha.alergias.any { igual(it.nombre, nombre) }
    fun tieneEnfermedad(nombre: String) = ficha.enfermedades.any { igual(it.nombre, nombre) }

    fun alternarAlergia(nombre: String) {
        ficha = ficha.copy(
            alergias = if (tieneAlergia(nombre)) ficha.alergias.filterNot { igual(it.nombre, nombre) }
            else ficha.alergias + Alergia(nombre = nombre, severidad = Severidad.leve),
        )
    }

    fun alternarEnfermedad(nombre: String) {
        ficha = ficha.copy(
            enfermedades = if (tieneEnfermedad(nombre)) ficha.enfermedades.filterNot { igual(it.nombre, nombre) }
            else ficha.enfermedades + Enfermedad(nombre = nombre),
        )
    }

    fun agregarOtraAlergia() {
        val nombre = otraAlergia.oNulo() ?: return
        if (!tieneAlergia(nombre)) alternarAlergia(nombre)
        otraAlergia = ""
    }

    fun agregarOtraEnfermedad() {
        val nombre = otraEnfermedad.oNulo() ?: return
        if (!tieneEnfermedad(nombre)) alternarEnfermedad(nombre)
        otraEnfermedad = ""
    }

    fun cambiarSeveridad(alergia: Alergia, severidad: Severidad) {
        ficha = ficha.copy(
            alergias = ficha.alergias.map { if (it.id == alergia.id) it.copy(severidad = severidad) else it },
        )
    }

    suspend fun guardar(): Boolean {
        agregarPendientes()
        val final = fichaFinal
        if (!final.esValida) {
            mostrarError = true
            errorGuardado = final.errores.first()
            return false
        }
        guardando = true
        try {
            errorGuardado = onGuardar(final)
        } finally {
            guardando = false
        }
        return errorGuardado == null
    }

    /** Si escribió una alergia o enfermedad y no tocó «Agregar», se agrega por él. */
    private fun agregarPendientes() {
        if (otraAlergia.isNotBlank()) {
            tieneAlergias = true
            agregarOtraAlergia()
        }
        if (otraEnfermedad.isNotBlank()) {
            tieneEnfermedades = true
            agregarOtraEnfermedad()
        }
    }

    companion object {
        val alergiasComunes = listOf(
            "Penicilina", "Aspirina", "Ibuprofeno", "Sulfas", "Látex", "Mariscos", "Huevo", "Picadura de abeja",
        )
        val enfermedadesComunes = listOf(
            "Diabetes", "Presión alta", "Problemas del corazón", "Colesterol alto", "Artritis",
            "Asma o EPOC", "Problemas de riñón", "Alzheimer o demencia",
        )
        val instituciones = listOf("IMSS", "ISSSTE", "IMSS-Bienestar", "Médico privado")
        val tiposSangre = listOf(TipoSanguineo.desconocido) + (TipoSanguineo.entries - TipoSanguineo.desconocido)

        private fun igual(a: String, b: String) = Palabras.plegar(a) == Palabras.plegar(b)

        private fun opciones(comunes: List<String>, registradas: List<String>) =
            comunes + registradas.filter { nombre -> comunes.none { igual(it, nombre) } }
    }
}

class AccesosFichaViewModel(
    private val familiarID: UUID,
    private val repositorio: AccesosRepository = RemoteAccesosRepository,
) {
    var miembros by mutableStateOf<List<MiembroAcceso>>(emptyList())
        private set
    var historial by mutableStateOf<List<RegistroConsentimiento>>(emptyList())
        private set
    var estado by mutableStateOf<Estado>(Estado.Cargando)
        private set
    var procesando by mutableStateOf(false)
        private set
    var error by mutableStateOf<String?>(null)
    private var versionServidor by mutableStateOf<String?>(null)

    /**
     * El texto que ve la persona debe ser el mismo que acepta. Si el servidor ya usa otra
     * versión, la app está desactualizada y no debe pedir consentimiento.
     */
    val avisoDesactualizado get() = versionServidor?.let { it != AvisoPrivacidad.version } ?: false

    val activos get() = miembros.filter { it.estado != EstadoAcceso.vencido }
    val vencidos get() = miembros.filter { it.estado == EstadoAcceso.vencido }

    suspend fun cargar() {
        if (miembros.isEmpty()) estado = Estado.Cargando
        intentar {
            val respuesta = repositorio.listar(familiarID)
            miembros = respuesta.miembros
                .sortedWith(compareBy({ !it.esTuCuenta }, { Palabras.plegar(it.nombreVisible) }))
            versionServidor = respuesta.versionAviso
            historial = repositorio.consentimientos(familiarID)
        }.onSuccess { estado = Estado.Listo }.onFailure { estado = Estado.Error(it.mensaje) }
    }

    /** Devuelve `null` si se autorizó; si no, el mensaje de error. */
    suspend fun autorizar(solicitud: SolicitudAcceso): String? {
        if (!solicitud.esValida) return solicitud.errores.first()
        if (avisoDesactualizado) return "Actualiza la app para revisar el aviso de privacidad vigente."
        return procesar {
            repositorio.autorizar(limpia(solicitud), familiarID)
            cargar()
        }
    }

    suspend fun revocar(miembro: MiembroAcceso) {
        if (!miembro.revocable) return
        error = procesar {
            repositorio.revocar(miembro.id, familiarID)
            miembros = miembros.filter { it.id != miembro.id }
            intentar { repositorio.consentimientos(familiarID) }.onSuccess { historial = it }
        }
    }

    private suspend fun procesar(operacion: suspend () -> Unit): String? {
        procesando = true
        try {
            return intentar { operacion() }.exceptionOrNull()?.mensaje
        } finally {
            procesando = false
        }
    }

    private fun limpia(solicitud: SolicitudAcceso): SolicitudAcceso {
        val profesional = solicitud.rol == RolAcceso.profesional
        return solicitud.copy(
            telefono = solicitud.telefono.digitos(),
            relacion = if (profesional) null else solicitud.relacion?.oNulo(),
            diasVigencia = if (profesional) solicitud.diasVigencia else null,
            versionAviso = AvisoPrivacidad.version,
        )
    }
}
