package com.bushbeck.cruzcontigo.service

import com.bushbeck.cruzcontigo.model.*
import java.time.Instant
import java.time.temporal.ChronoUnit
import java.util.UUID
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.builtins.MapSerializer

// Los repositorios que usan las pruebas son interfaces; lo demás llama directo a la API.

object AuthService {
    suspend fun solicitarCodigo(telefono: String): RespuestaSolicitud =
        APIClient.post("auth/phone/request-code", SolicitudCodigo(telefono))

    suspend fun verificarCodigo(challengeId: String, codigo: String): RespuestaAuth =
        APIClient.post("auth/phone/verify-code", VerificacionCodigo(challengeId, codigo))

    suspend fun actualizarRolPreferido(rol: RolUsuario) {
        APIClient.put<RolPreferido, RolPreferido>("auth/rol-preferido", RolPreferido(rol.valorAPI))
    }

    suspend fun cerrarSesion(token: String) = APIClient.delete("auth/logout", token)
}

object CuentaService {
    suspend fun descargarDatos(): String = APIClient.getTexto("cuenta/datos")
    suspend fun eliminarCuenta() = APIClient.delete("cuenta")
}

object FamiliarRepository {
    private val local = LocalJSONStore("familiares.json", ListSerializer(Familiar.serializer()))
    private val remoto get() = AppConfig.apiBaseURL != null

    suspend fun listar(): List<Familiar> =
        if (remoto) APIClient.get("familiares") else enDisco { local.cargar().orEmpty() }

    suspend fun crear(familiar: Familiar): Familiar =
        if (remoto) APIClient.post("familiares", familiar) else enDisco {
            local.guardar(local.cargar().orEmpty() + familiar)
            familiar
        }

    suspend fun actualizar(familiar: Familiar): Familiar =
        if (remoto) APIClient.put("familiares/${familiar.id}", familiar) else enDisco {
            local.guardar(local.cargar().orEmpty().map { if (it.id == familiar.id) familiar else it })
            familiar
        }

    suspend fun eliminar(id: UUID) {
        if (remoto) APIClient.delete("familiares/$id") else enDisco {
            local.guardar(local.cargar().orEmpty().filter { it.id != id })
            FichaMedicaRepository.eliminarLocal(id)
        }
    }
}

object FichaMedicaRepository {
    private val local =
        LocalJSONStore("fichas-medicas.json", MapSerializer(UUIDSerializer, FichaMedica.serializer()))

    suspend fun obtener(familiarID: UUID): FichaMedica? {
        if (AppConfig.apiBaseURL == null) return enDisco { local.cargar()?.get(familiarID) }
        return try {
            APIClient.get("familiares/$familiarID/ficha-medica")
        } catch (e: APIError.Http) {
            if (e.codigo == 404) null else throw e
        }
    }

    suspend fun guardar(ficha: FichaMedica): FichaMedica =
        if (AppConfig.apiBaseURL != null) {
            APIClient.put("familiares/${ficha.familiarID}/ficha-medica", ficha)
        } else enDisco {
            local.guardar(local.cargar().orEmpty() + (ficha.familiarID to ficha))
            ficha
        }

    fun eliminarLocal(familiarID: UUID) = local.guardar(local.cargar().orEmpty() - familiarID)
}

object MedicationService {
    private fun ruta(id: UUID) = "familiares/$id/medicamentos"

    suspend fun listar(recipientID: UUID): List<Medication> = APIClient.get(ruta(recipientID))

    suspend fun guardar(medication: Medication, actualizando: Boolean): Medication =
        if (actualizando) APIClient.put("${ruta(medication.recipientID)}/${medication.id}", medication)
        else APIClient.post(ruta(medication.recipientID), medication)

    suspend fun eliminar(medication: Medication) =
        APIClient.delete("${ruta(medication.recipientID)}/${medication.id}")
}

object TomaService {
    private fun ruta(familiarID: UUID, medicamentoID: UUID) =
        "familiares/$familiarID/medicamentos/$medicamentoID/tomas"

    suspend fun historial(familiarID: UUID, medicamentoID: UUID): List<Toma> =
        APIClient.get(ruta(familiarID, medicamentoID))

    suspend fun registrar(familiarID: UUID, medicamentoID: UUID, estado: EstadoToma): Toma =
        APIClient.post(ruta(familiarID, medicamentoID), DatosToma(estado))
}

object RecordatoriosService {
    suspend fun listar(): List<Recordatorio> = APIClient.get("recordatorios")

    suspend fun guardar(datos: DatosRecordatorio, id: UUID?): Recordatorio =
        if (id != null) APIClient.put("recordatorios/$id", datos) else APIClient.post("recordatorios", datos)

    suspend fun eliminar(id: UUID) = APIClient.delete("recordatorios/$id")
}

object CitasService {
    suspend fun listar(familiarID: UUID): List<Cita> = APIClient.get("familiares/$familiarID/citas")

    suspend fun guardar(datos: DatosCita, familiarID: UUID, id: UUID?): Cita =
        if (id != null) APIClient.put("familiares/$familiarID/citas/$id", datos)
        else APIClient.post("familiares/$familiarID/citas", datos)
}

interface AccesosRepository {
    suspend fun listar(familiarID: UUID): RespuestaAccesos
    suspend fun autorizar(solicitud: SolicitudAcceso, familiarID: UUID): MiembroAcceso
    suspend fun revocar(miembroID: UUID, familiarID: UUID)
    suspend fun consentimientos(familiarID: UUID): List<RegistroConsentimiento>
    suspend fun estadoQR(familiarID: UUID): EstadoQR
    suspend fun cambiarQR(solicitud: SolicitudQR, familiarID: UUID): EstadoQR
}

object RemoteAccesosRepository : AccesosRepository {
    private fun ruta(id: UUID) = "familiares/$id/accesos"

    override suspend fun listar(familiarID: UUID): RespuestaAccesos = APIClient.get(ruta(familiarID))
    override suspend fun autorizar(solicitud: SolicitudAcceso, familiarID: UUID): MiembroAcceso =
        APIClient.post(ruta(familiarID), solicitud)
    override suspend fun revocar(miembroID: UUID, familiarID: UUID) =
        APIClient.delete("${ruta(familiarID)}/$miembroID")
    override suspend fun consentimientos(familiarID: UUID): List<RegistroConsentimiento> =
        APIClient.get("${ruta(familiarID)}/consentimientos")
    override suspend fun estadoQR(familiarID: UUID): EstadoQR = APIClient.get("${ruta(familiarID)}/qr")
    override suspend fun cambiarQR(solicitud: SolicitudQR, familiarID: UUID): EstadoQR =
        APIClient.put("${ruta(familiarID)}/qr", solicitud)
}

object RedCuidadoRepository {
    @Serializable
    private data class CuerpoCodigo(val codigo: String)

    @Serializable
    private data class CuerpoInvitacion(val invitacionId: ID)

    suspend fun red(familiarID: UUID): RespuestaRed = APIClient.get("familiares/$familiarID/red")

    suspend fun invitar(solicitud: SolicitudInvitacion, familiarID: UUID): InvitacionCreada =
        APIClient.post("familiares/$familiarID/invitaciones", solicitud)

    suspend fun cancelar(invitacionID: UUID, familiarID: UUID) =
        APIClient.delete("familiares/$familiarID/invitaciones/$invitacionID")

    suspend fun recibidas(): List<InvitacionRecibida> = APIClient.get("invitaciones")

    suspend fun consultar(codigo: String): InvitacionRecibida =
        APIClient.post("invitaciones/consultar", CuerpoCodigo(CodigoInvitacion.normalizar(codigo)))

    suspend fun aceptar(codigo: String): ResultadoAceptacion =
        APIClient.post("invitaciones/aceptar", CuerpoCodigo(CodigoInvitacion.normalizar(codigo)))

    suspend fun aceptar(invitacionID: UUID): ResultadoAceptacion =
        APIClient.post("invitaciones/aceptar", CuerpoInvitacion(invitacionID))

    suspend fun rechazar(invitacionID: UUID) = APIClient.delete("invitaciones/$invitacionID")
}

object ContactosRepository {
    @Serializable
    private data class CuerpoOrden(val ids: List<ID>)

    private fun ruta(id: UUID) = "familiares/$id/contactos"

    suspend fun listar(familiarID: UUID): List<ContactoRegistrado> = APIClient.get(ruta(familiarID))

    suspend fun guardar(contacto: SolicitudContacto, id: UUID?, familiarID: UUID): ContactoRegistrado =
        if (id != null) APIClient.put("${ruta(familiarID)}/$id", contacto.limpia)
        else APIClient.post(ruta(familiarID), contacto.limpia)

    suspend fun eliminar(id: UUID, familiarID: UUID) = APIClient.delete("${ruta(familiarID)}/$id")

    suspend fun ordenar(ids: List<UUID>, familiarID: UUID): List<ContactoRegistrado> =
        APIClient.put("${ruta(familiarID)}/orden", CuerpoOrden(ids))
}

interface DiarioRepository {
    suspend fun listar(familiarID: UUID, categoria: CategoriaNota?, antes: Instant?): List<NotaDiario>
    suspend fun guardar(nota: SolicitudNota, id: UUID?, familiarID: UUID): NotaDiario
    suspend fun eliminar(id: UUID, familiarID: UUID)
}

object RemoteDiarioRepository : DiarioRepository {
    private fun ruta(id: UUID) = "familiares/$id/diario"

    override suspend fun listar(familiarID: UUID, categoria: CategoriaNota?, antes: Instant?): List<NotaDiario> =
        APIClient.get(ruta(familiarID), buildMap {
            categoria?.let { put("categoria", it.name) }
            antes?.let { put("antes", it.truncatedTo(ChronoUnit.SECONDS).toString()) }
        })

    override suspend fun guardar(nota: SolicitudNota, id: UUID?, familiarID: UUID): NotaDiario {
        val limpia = nota.copy(texto = nota.texto.trim())
        return if (id != null) APIClient.put("${ruta(familiarID)}/$id", limpia)
        else APIClient.post(ruta(familiarID), limpia)
    }

    override suspend fun eliminar(id: UUID, familiarID: UUID) = APIClient.delete("${ruta(familiarID)}/$id")
}

/** Copias de la ficha de emergencia que abren sin conexión (HU-19), cifradas en el teléfono. */
object FichasEmergenciaGuardadas {
    private val store =
        LocalJSONStore("fichas-emergencia.json", MapSerializer(UUIDSerializer, FichaEmergencia.serializer()))

    private fun porID(): Map<UUID, FichaEmergencia> = runCatching { store.cargar() }.getOrNull().orEmpty()

    private fun cambiar(cambio: (Map<UUID, FichaEmergencia>) -> Map<UUID, FichaEmergencia>) = synchronized(this) {
        val antes = porID()
        val despues = cambio(antes)
        if (antes != despues) runCatching { store.guardar(despues) }
        Unit
    }

    fun todas(): List<FichaEmergencia> = porID().values.sortedBy { Palabras.plegar(it.nombre) }
    fun obtener(familiarID: UUID): FichaEmergencia? = porID()[familiarID]
    fun guardar(ficha: FichaEmergencia) = cambiar { it + (ficha.familiarID to ficha) }
    fun eliminar(familiarID: UUID) = cambiar { it - familiarID }

    /** Quita las de personas a las que ya no se tiene acceso. */
    fun conservarSolo(ids: Set<UUID>) = cambiar { todas -> todas.filterKeys { it in ids } }

    /** Al cerrar sesión no deben quedar datos médicos en el teléfono. */
    fun eliminarTodas() = synchronized(this) { Almacen.borrar("fichas-emergencia.json") }
}

object SincronizadorFichaEmergencia {
    /**
     * Descarga la ficha, los medicamentos activos y el consentimiento del QR, y
     * guarda el resumen. Si la cuenta perdió el acceso, borra la copia local.
     */
    suspend fun sincronizar(familiar: Familiar): FichaEmergencia = withContext(Dispatchers.IO) {
        // El acceso profesional es acotado y registrado: no se guarda copia.
        if (familiar.esProfesional) {
            FichasEmergenciaGuardadas.eliminar(familiar.id)
            throw APIError.SinAcceso("El acceso profesional no guarda copias sin conexión.")
        }
        val sesion = AuthTokenStore.cargar()
        val anterior = FichasEmergenciaGuardadas.obtener(familiar.id)
        val ficha = try {
            FichaMedicaRepository.obtener(familiar.id)
        } catch (e: APIError.SinAcceso) {
            FichasEmergenciaGuardadas.eliminar(familiar.id)
            throw e
        }
        val medicamentos = intentar { MedicationService.listar(familiar.id) }.getOrNull()
        val qr = intentar { RemoteAccesosRepository.estadoQR(familiar.id) }.getOrNull()
        val registrados = intentar { ContactosRepository.listar(familiar.id) }.getOrNull()

        var resumen = FichaEmergencia.generar(
            familiar = familiar,
            ficha = ficha,
            medicamentos = medicamentos.orEmpty(),
            qrConsentido = qr?.consentido ?: anterior?.qrConsentido ?: false,
            contactos = registrados.orEmpty(),
        )
        // Lo que no cargó se conserva de la copia anterior (RF-15).
        if (registrados == null && anterior != null) {
            val ajenos = anterior.contactos.filterNot { it.esPropio }
            resumen = resumen.copy(contactos = ajenos + resumen.contactos.filter { it.esPropio })
        }
        if (medicamentos == null && anterior != null) {
            resumen = resumen.copy(medicamentos = anterior.medicamentos)
        }
        // Si la sesión terminó mientras se descargaba, no se vuelve a guardar nada.
        if (sesion == AuthTokenStore.cargar()) FichasEmergenciaGuardadas.guardar(resumen)
        resumen
    }

    /**
     * Se llama cuando la lista de familiares cargó bien: actualiza cada copia y
     * elimina las de personas que ya no están en la lista.
     */
    suspend fun sincronizarTodas(familiares: List<Familiar>) {
        val permitidos = familiares.filterNot { it.esProfesional }
        enDisco { FichasEmergenciaGuardadas.conservarSolo(permitidos.map { it.id }.toSet()) }
        permitidos.forEach { intentar { sincronizar(it) } }
    }
}

class DocumentoMedicoError(mensaje: String) : ErrorVisible(mensaje)

object DocumentosMedicosRepository {
    private const val carpeta = "documentos-medicos"
    const val tamanoMaximo = 15 * 1024 * 1024
    private val extensiones = setOf("jpg", "jpeg", "png", "heic", "pdf")
    private val store = LocalJSONStore("documentos-medicos.json", ListSerializer(DocumentoMedico.serializer()))

    fun listar(familiarID: UUID): List<DocumentoMedico> =
        store.cargar().orEmpty().filter { it.familiarID == familiarID }.sortedByDescending { it.fecha }

    @Synchronized
    fun guardar(datos: ByteArray, titulo: String, extension: String, tipo: TipoDocumento, familiarID: UUID) {
        val ext = extension.lowercase()
        if (ext !in extensiones) {
            throw DocumentoMedicoError("Solo se admiten fotos JPG, PNG o HEIC y archivos PDF.")
        }
        if (datos.isEmpty() || datos.size > tamanoMaximo) {
            throw DocumentoMedicoError("El archivo no puede superar 15 MB.")
        }
        val id = UUID.randomUUID()
        val documento = DocumentoMedico(id, familiarID, titulo, "$id.$ext", tipo)
        Almacen.escribir("$carpeta/${documento.archivo}", datos)
        store.guardar(store.cargar().orEmpty() + documento)
    }

    fun leer(documento: DocumentoMedico): ByteArray? = Almacen.leer("$carpeta/${documento.archivo}")

    @Synchronized
    fun eliminar(documento: DocumentoMedico) {
        Almacen.borrar("$carpeta/${documento.archivo}")
        store.guardar(store.cargar().orEmpty().filter { it.id != documento.id })
    }
}

suspend fun <T> enDisco(bloque: () -> T): T = withContext(Dispatchers.IO) { bloque() }
