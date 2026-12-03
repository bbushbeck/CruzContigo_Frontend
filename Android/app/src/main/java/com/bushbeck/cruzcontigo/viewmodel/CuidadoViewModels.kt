package com.bushbeck.cruzcontigo.viewmodel

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import com.bushbeck.cruzcontigo.model.*
import com.bushbeck.cruzcontigo.service.*
import java.time.LocalDate
import java.util.UUID

class MedicationViewModel : ViewModel() {
    var medications by mutableStateOf<List<Medication>>(emptyList())
        private set
    var errorMessage by mutableStateOf<String?>(null)
    var isLoading by mutableStateOf(false)
        private set
    private var recipientID: UUID? = null
    private var solicitud = 0

    suspend fun load(recipientID: UUID) {
        // Si se cambia de persona a media carga, solo cuenta la última solicitud.
        val propia = ++solicitud
        if (this.recipientID != recipientID) medications = emptyList()
        this.recipientID = recipientID
        errorMessage = null
        isLoading = true
        try {
            val resultado = intentar { MedicationService.listar(recipientID) }
            if (propia != solicitud) return
            resultado.onSuccess { medications = it }
                .onFailure { errorMessage = "No se pudieron cargar los medicamentos: ${it.mensaje}" }
        } finally {
            if (propia == solicitud) isLoading = false
        }
    }

    /** Devuelve `null` si se guardó; si no, el mensaje de error para mostrar. */
    suspend fun save(medication: Medication, updating: Boolean): String? = intentar {
        val saved = MedicationService.guardar(medication, updating)
        if (recipientID == saved.recipientID) {
            medications = medications.filter { it.id != saved.id } + saved
        }
    }.exceptionOrNull()?.let { "No se pudo guardar: ${it.mensaje}" }

    suspend fun delete(medication: Medication): String? = intentar {
        MedicationService.eliminar(medication)
        medications = medications.filter { it.id != medication.id }
    }.exceptionOrNull()?.let { "No se pudo eliminar: ${it.mensaje}" }

    /** Tratamientos de una persona con el estado indicado, ordenados por nombre. */
    fun medications(recipientID: UUID, status: MedicationStatus): List<Medication> =
        medications.filter { it.recipientID == recipientID && it.status == status }
            .sortedBy { Palabras.plegar(it.name) }
}

class RecordatoriosViewModel : ViewModel() {
    var recordatorios by mutableStateOf<List<Recordatorio>>(emptyList())
        private set
    var cargando by mutableStateOf(false)
        private set
    var guardando by mutableStateOf(false)
        private set
    var mensajeCarga by mutableStateOf<String?>(null)
        private set
    val ocupado get() = cargando || guardando

    suspend fun cargar() {
        if (ocupado) return
        cargando = true
        try {
            intentar { RecordatoriosService.listar() }
                .onSuccess {
                    recordatorios = it
                    mensajeCarga = null
                }
                .onFailure { mensajeCarga = it.mensaje }
        } finally {
            cargando = false
        }
    }

    /** Devuelve `null` si se guardó; si no, el mensaje de error. */
    suspend fun guardar(datos: DatosRecordatorio, id: UUID?, nombre: (UUID) -> String): String? = procesar {
        val guardado = RecordatoriosService.guardar(datos, id)
        recordatorios = recordatorios.filter { it.id != guardado.id } + guardado
        NotificationHandler.actualizar(guardado, nombre(guardado.familiarID))
    }

    suspend fun eliminar(recordatorio: Recordatorio): String? = procesar {
        RecordatoriosService.eliminar(recordatorio.id)
        recordatorios = recordatorios.filter { it.id != recordatorio.id }
        NotificationHandler.cancelar(recordatorio.id)
    }

    private suspend fun procesar(operacion: suspend () -> Unit): String? {
        if (ocupado) return "Espera a que termine la actualización."
        guardando = true
        try {
            return intentar { operacion() }.exceptionOrNull()?.mensaje
        } finally {
            guardando = false
        }
    }
}

class CitasViewModel(private val familiarID: UUID) : ViewModel() {
    var citas by mutableStateOf<List<Cita>>(emptyList())
        private set
    var errorMessage by mutableStateOf<String?>(null)
        private set
    var isLoading by mutableStateOf(false)
        private set
    var guardando by mutableStateOf(false)
        private set
    val ocupado get() = isLoading || guardando

    suspend fun load() {
        if (ocupado) return
        isLoading = true
        errorMessage = null
        try {
            intentar { CitasService.listar(familiarID) }
                .onSuccess { citas = it }
                .onFailure { errorMessage = "No se pudieron cargar las citas: ${it.mensaje}" }
        } finally {
            isLoading = false
        }
    }

    suspend fun save(datos: DatosCita, id: UUID?, nombreFamiliar: String): String? {
        if (ocupado) return "Espera a que termine la actualización."
        guardando = true
        try {
            return intentar {
                val cita = CitasService.guardar(datos, familiarID, id)
                citas = (citas.filter { it.id != cita.id } + cita).sortedBy { it.fechaHora }
                NotificationHandler.actualizar(cita, nombreFamiliar)
            }.exceptionOrNull()?.let { "No se pudo guardar: ${it.mensaje}" }
        } finally {
            guardando = false
        }
    }
}

class DiarioViewModel(
    private val familiarID: UUID,
    private val repositorio: DiarioRepository = RemoteDiarioRepository,
) : ViewModel() {
    var notas by mutableStateOf<List<NotaDiario>>(emptyList())
        private set
    var estado by mutableStateOf<Estado>(Estado.Cargando)
        private set
    var hayMas by mutableStateOf(false)
        private set
    var filtro by mutableStateOf<CategoriaNota?>(null)
    var error by mutableStateOf<String?>(null)

    /** Notas agrupadas por día, del más reciente al más antiguo. */
    val porDia: List<Pair<LocalDate, List<NotaDiario>>>
        get() = notas.sortedByDescending { it.fecha }.groupBy { it.fecha.dia }.toList()

    suspend fun cargar() {
        if (notas.isEmpty()) estado = Estado.Cargando
        intentar { repositorio.listar(familiarID, filtro, null) }
            .onSuccess {
                notas = it
                hayMas = it.size >= porPagina
                estado = Estado.Listo
            }
            .onFailure { estado = Estado.Error(it.mensaje) }
    }

    suspend fun cargarMas() {
        val ultima = notas.lastOrNull() ?: return
        if (!hayMas) return
        intentar { repositorio.listar(familiarID, filtro, ultima.fecha) }
            .onSuccess { pagina ->
                val conocidas = notas.map { it.id }.toSet()
                notas = notas + pagina.filter { it.id !in conocidas }
                hayMas = pagina.size >= porPagina
            }
            .onFailure { error = it.mensaje }
    }

    /** Devuelve `null` si se guardó; si no, el mensaje de error. */
    suspend fun guardar(solicitud: SolicitudNota, id: UUID?): String? = intentar {
        val nota = repositorio.guardar(solicitud, id, familiarID)
        val resto = notas.filter { it.id != nota.id }
        val visible = filtro == null || filtro == nota.categoria
        notas = if (visible) (resto + nota).sortedByDescending { it.fecha } else resto
    }.exceptionOrNull()?.mensaje

    suspend fun eliminar(nota: NotaDiario) {
        intentar { repositorio.eliminar(nota.id, familiarID) }
            .onSuccess { notas = notas.filter { it.id != nota.id } }
            .onFailure { error = it.mensaje }
    }

    companion object {
        const val porPagina = 50
    }
}

class ContactosEmergenciaViewModel(private val familiarID: UUID) {
    var contactos by mutableStateOf<List<ContactoRegistrado>>(emptyList())
        private set
    var estado by mutableStateOf<Estado>(Estado.Cargando)
        private set
    var procesando by mutableStateOf(false)
        private set
    var error by mutableStateOf<String?>(null)

    val puedeAgregar get() = contactos.size < 10

    suspend fun cargar() {
        if (contactos.isEmpty()) estado = Estado.Cargando
        intentar { ContactosRepository.listar(familiarID) }
            .onSuccess {
                contactos = it
                estado = Estado.Listo
            }
            .onFailure { estado = Estado.Error(it.mensaje) }
    }

    /** Devuelve `null` si se guardó; si no, el mensaje de error. */
    suspend fun guardar(solicitud: SolicitudContacto, id: UUID?): String? = intentar {
        val guardado = ContactosRepository.guardar(solicitud, id, familiarID)
        contactos = if (id == null) contactos + guardado else contactos.map { if (it.id == id) guardado else it }
        actualizarCopiaSinConexion()
    }.exceptionOrNull()?.mensaje

    suspend fun eliminar(contacto: ContactoRegistrado) {
        intentar {
            ContactosRepository.eliminar(contacto.id, familiarID)
            contactos = ContactosRepository.listar(familiarID)
            actualizarCopiaSinConexion()
        }.onFailure { error = it.mensaje }
    }

    /** Mueve un contacto un lugar hacia arriba (-1) o hacia abajo (1). */
    suspend fun mover(contacto: ContactoRegistrado, pasos: Int) {
        val origen = contactos.indexOfFirst { it.id == contacto.id }
        val destino = origen + pasos
        if (procesando || origen < 0 || destino !in contactos.indices) return
        val anterior = contactos
        procesando = true
        try {
            contactos = contactos.toMutableList().apply { add(destino, removeAt(origen)) }
            intentar {
                contactos = ContactosRepository.ordenar(contactos.map { it.id }, familiarID)
                actualizarCopiaSinConexion()
            }.onFailure {
                contactos = anterior
                error = it.mensaje
            }
        } finally {
            procesando = false
        }
    }

    /** Los contactos también salen en la ficha de emergencia guardada (HU-19). */
    private suspend fun actualizarCopiaSinConexion() = enDisco {
        FichasEmergenciaGuardadas.obtener(familiarID)?.let { copia ->
            val propio = copia.contactos.firstOrNull { it.esPropio }
            FichasEmergenciaGuardadas.guardar(copia.copy(contactos = FichaEmergencia.contactos(contactos, propio)))
        }
        Unit
    }
}

class RedCuidadoViewModel : ViewModel() {
    var recibidas by mutableStateOf<List<InvitacionRecibida>>(emptyList())
        private set
    var red by mutableStateOf<RespuestaRed?>(null)
        private set
    var estadoRed by mutableStateOf<Estado>(Estado.Cargando)
        private set
    var procesando by mutableStateOf(false)
        private set
    var error by mutableStateOf<String?>(null)
    private var personaCargada: UUID? = null

    suspend fun cargarRecibidas() {
        intentar { RedCuidadoRepository.recibidas() }.onSuccess { recibidas = it }
    }

    suspend fun cargarRed(familiarID: UUID) {
        // No se muestra la red de una persona mientras carga la de otra.
        if (personaCargada != familiarID) red = null
        personaCargada = familiarID
        if (red == null) estadoRed = Estado.Cargando
        val resultado = intentar { RedCuidadoRepository.red(familiarID) }
        if (personaCargada != familiarID) return
        resultado
            .onSuccess {
                red = it
                estadoRed = Estado.Listo
            }
            .onFailure {
                red = null
                estadoRed = Estado.Error(it.mensaje)
            }
    }

    suspend fun invitar(solicitud: SolicitudInvitacion, familiarID: UUID): Result<InvitacionCreada> = intentar {
        solicitud.errores.firstOrNull()?.let { throw ErrorVisible(it) }
        RedCuidadoRepository.invitar(solicitud.limpia, familiarID).also { cargarRed(familiarID) }
    }

    suspend fun cancelar(invitacion: InvitacionEnviada, familiarID: UUID) {
        procesar {
            RedCuidadoRepository.cancelar(invitacion.id, familiarID)
            cargarRed(familiarID)
        }
    }

    suspend fun aceptar(invitacion: InvitacionRecibida): ResultadoAceptacion? = procesar {
        RedCuidadoRepository.aceptar(invitacion.id).also { quitar(invitacion) }
    }

    suspend fun rechazar(invitacion: InvitacionRecibida) {
        procesar {
            RedCuidadoRepository.rechazar(invitacion.id)
            quitar(invitacion)
        }
    }

    private fun quitar(invitacion: InvitacionRecibida) {
        recibidas = recibidas.filter { it.id != invitacion.id }
    }

    private suspend fun <T> procesar(operacion: suspend () -> T): T? {
        procesando = true
        try {
            return intentar { operacion() }.onFailure { error = it.mensaje }.getOrNull()
        } finally {
            procesando = false
        }
    }
}
