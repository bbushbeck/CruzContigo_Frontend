package com.bushbeck.cruzcontigo

import com.bushbeck.cruzcontigo.model.*
import com.bushbeck.cruzcontigo.service.AccesosRepository
import com.bushbeck.cruzcontigo.service.DiarioRepository
import com.bushbeck.cruzcontigo.viewmodel.AccesosFichaViewModel
import com.bushbeck.cruzcontigo.viewmodel.DiarioViewModel
import com.bushbeck.cruzcontigo.viewmodel.EditFichaMedicaViewModel
import com.bushbeck.cruzcontigo.viewmodel.EditFichaMedicaViewModel.Paso
import java.time.Duration
import java.time.Instant
import java.time.ZoneId
import java.util.UUID
import kotlinx.coroutines.test.runTest
import org.junit.Assert.*
import org.junit.Test

class CuidadoTest {
    private class AccesosFalso(var miembros: List<MiembroAcceso> = emptyList()) : AccesosRepository {
        val enviadas = mutableListOf<SolicitudAcceso>()
        val revocados = mutableListOf<UUID>()
        override suspend fun listar(familiarID: UUID) = RespuestaAccesos(AvisoPrivacidad.version, miembros)
        override suspend fun autorizar(solicitud: SolicitudAcceso, familiarID: UUID): MiembroAcceso {
            enviadas += solicitud
            return miembro(solicitud.rol)
        }
        override suspend fun revocar(miembroID: UUID, familiarID: UUID) {
            revocados += miembroID
        }
        override suspend fun consentimientos(familiarID: UUID) = emptyList<RegistroConsentimiento>()
        override suspend fun estadoQR(familiarID: UUID) = EstadoQR(false, null, AvisoPrivacidad.version)
        override suspend fun cambiarQR(solicitud: SolicitudQR, familiarID: UUID) =
            EstadoQR(solicitud.consentido, Instant.now(), AvisoPrivacidad.version)
    }

    private fun formulario(ficha: FichaMedica = FichaMedica(UUID.randomUUID())) =
        EditFichaMedicaViewModel(ficha) { null }

    // Accesos (HU-08, HU-16)

    @Test fun autorizarExigeTelefonoAvisoYVigencia() {
        val solicitud = SolicitudAcceso("81 1234 5678")
        assertFalse(solicitud.esValida)
        assertTrue(solicitud.copy(aceptaAviso = true).esValida)
        assertFalse(solicitud.copy(aceptaAviso = true, telefono = "811234").esValida)

        val profesional = solicitud.copy(rol = RolAcceso.profesional, aceptaAviso = true)
        assertFalse(profesional.esValida)
        assertFalse(profesional.copy(diasVigencia = 31).esValida)
        assertTrue(profesional.copy(diasVigencia = 7).esValida)
    }

    @Test fun noSeRetiraALaPersonaTitularNiLaPropiaCuenta() {
        assertTrue(miembro(RolAcceso.cocuidador).revocable)
        assertFalse(miembro(RolAcceso.titular).revocable)
        assertFalse(miembro(RolAcceso.administrador, esTuCuenta = true).revocable)
    }

    @Test fun decodificaAccesosYConsentimientos() {
        val respuesta = json.decodeFromString<RespuestaAccesos>(
            """{"versionAviso":"2026-11","miembros":[{"id":"6f1c2b8e-1d2a-4c3b-9e8f-0a1b2c3d4e5f","nombre":"",
            "telefono":"•••• 5678","rol":"solo_lectura","relacion":null,"estado":"activo",
            "venceEn":"2026-12-01T18:00:00Z","esTuCuenta":false}]}""",
        )
        assertEquals(RolAcceso.soloLectura, respuesta.miembros.single().rol)
        assertEquals("•••• 5678", respuesta.miembros.single().nombreVisible)
        assertNotNull(respuesta.miembros.single().venceEn)

        val registro = json.decodeFromString<RegistroConsentimiento>(
            """{"id":"6f1c2b8e-1d2a-4c3b-9e8f-0a1b2c3d4e5f","accion":"compartir_qr","rol":"administrador",
            "versionAviso":"2026-11","fecha":"2026-11-17T18:00:00Z","otorgadoPor":{"nombre":"Ana","telefono":null},
            "usuario":{"nombre":"Ana","telefono":null}}""",
        )
        assertEquals(RegistroConsentimiento.Accion.compartirQR, registro.accion)
        assertTrue("código QR" in registro.descripcion)
    }

    @Test fun autorizarEnviaDatosLimpiosYRechazaLosInvalidos() = runTest {
        val repositorio = AccesosFalso()
        val modelo = AccesosFichaViewModel(UUID.randomUUID(), repositorio)
        assertNotNull(modelo.autorizar(SolicitudAcceso("8112345678")))
        assertTrue(repositorio.enviadas.isEmpty())

        assertNull(
            modelo.autorizar(SolicitudAcceso("(81) 1234-5678", relacion = "  ", diasVigencia = 7, aceptaAviso = true)),
        )
        val enviada = repositorio.enviadas.single()
        assertEquals("8112345678", enviada.telefono)
        assertNull(enviada.relacion)
        assertNull(enviada.diasVigencia)
        assertEquals(AvisoPrivacidad.version, enviada.versionAviso)
    }

    @Test fun revocarQuitaElAccesoDeLaLista() = runTest {
        val cuidador = miembro(RolAcceso.cocuidador)
        val repositorio = AccesosFalso(listOf(miembro(RolAcceso.administrador, esTuCuenta = true), cuidador))
        val modelo = AccesosFichaViewModel(UUID.randomUUID(), repositorio)
        modelo.cargar()
        modelo.revocar(cuidador)
        assertEquals(listOf(cuidador.id), repositorio.revocados)
        assertFalse(cuidador in modelo.miembros)
    }

    // Formulario de la ficha médica

    @Test fun unaFichaNuevaEmpiezaSinRespuestasNiCambios() {
        val modelo = formulario()
        assertTrue(modelo.esNueva)
        assertNull(modelo.tieneAlergias)
        assertFalse(modelo.hayCambios)
        assertEquals(Paso.sangre, modelo.paso)
        assertEquals(TipoSanguineo.desconocido, modelo.fichaFinal.tipoSanguineo)
        assertTrue(modelo.fichaFinal.esValida)
    }

    @Test fun noSeAvanzaSinContestar() {
        val modelo = formulario().apply { paso = Paso.alergias }
        assertFalse(modelo.siguiente())
        assertTrue(modelo.mostrarError)
        modelo.tieneAlergias = false
        assertTrue(modelo.siguiente())
        assertEquals(Paso.enfermedades, modelo.paso)
    }

    @Test fun lasSugerenciasSeAlternanYLoPendienteSeAgrega() {
        val modelo = formulario().apply { tieneAlergias = true }
        modelo.alternarAlergia("Penicilina")
        assertTrue(modelo.tieneAlergia("penicilina"))
        modelo.alternarAlergia("PENICILINA")
        assertTrue(modelo.ficha.alergias.isEmpty())

        val otro = formulario().apply {
            paso = Paso.alergias
            otraAlergia = "Nuez"
        }
        assertTrue(otro.siguiente())
        assertEquals(true, otro.tieneAlergias)
        assertTrue(otro.tieneAlergia("Nuez"))
        assertTrue(otro.otraAlergia.isEmpty())
    }

    @Test fun contestarNoDejaLaListaVacia() {
        val latex = Alergia(nombre = "Látex", severidad = Severidad.grave)
        val modelo = formulario(FichaMedica(UUID.randomUUID(), TipoSanguineo.oPositivo, listOf(latex)))
        assertEquals(true, modelo.tieneAlergias)
        modelo.tieneAlergias = false
        assertTrue(modelo.fichaFinal.alergias.isEmpty())
        assertTrue(modelo.hayCambios)
    }

    // Ficha de emergencia (HU-19, RF-15)

    @Test fun elResumenSoloIncluyeMedicamentosActivos() {
        val persona = familiar(telefono = "8112345678")
        val medicamentos = listOf(
            Medication(
                recipientID = persona.id, name = "Metformina", dose = "850", unit = "mg",
                frequency = "Cada 12 horas", startDate = "2026-01-01",
            ),
            Medication(
                recipientID = persona.id, name = "Amoxicilina", dose = "500", startDate = "2025-01-01",
                endDate = "2025-01-10",
            ),
        )
        val ficha = FichaMedica(persona.id, TipoSanguineo.aPositivo)
        val resumen = FichaEmergencia.generar(persona, ficha, medicamentos, qrConsentido = false)
        assertEquals(listOf("Metformina"), resumen.medicamentos.map { it.nombre })
        assertEquals("8112345678", resumen.contactos.first().telefono)
        assertFalse(resumen.qrConsentido)
        val sinFicha = FichaEmergencia.generar(persona, null, emptyList(), qrConsentido = false)
        assertTrue("Ninguna conocida" in sinFicha.textoQR)
    }

    @Test fun elQRMarcaAlergiasPeligrosasYLimitaSuTexto() {
        val persona = familiar()
        val ficha = FichaMedica(
            persona.id, TipoSanguineo.oNegativo,
            listOf(
                Alergia(nombre = "Penicilina", severidad = Severidad.grave),
                Alergia(nombre = "Polen", severidad = Severidad.leve),
            ),
            observaciones = "x".repeat(2000),
        )
        val resumen = FichaEmergencia.generar(persona, ficha, emptyList(), qrConsentido = true)
        assertTrue("Penicilina (PELIGROSA)" in resumen.textoQR)
        assertTrue("Sangre: O-" in resumen.textoQR)
        assertTrue(resumen.textoQR.length <= 1200)
        assertTrue(resumen.contactos.isEmpty())
    }

    @Test fun losContactosVanPorPrioridadYAlFinalElPropio() {
        val registrados = listOf(
            ContactoRegistrado(UUID.randomUUID(), "Pedro", "8122222222", null, 2),
            ContactoRegistrado(UUID.randomUUID(), "Laura", "8111111111", "Hija", 1),
        )
        val contactos = FichaEmergencia
            .generar(familiar(telefono = "8100000000"), null, emptyList(), false, registrados).contactos
        assertEquals(listOf("Laura", "Pedro", "Rosa"), contactos.map { it.nombre })
        assertEquals(listOf("Hija", "Contacto 2"), contactos.take(2).map { it.detalle })
        assertTrue(contactos.last().esPropio)
    }

    @Test fun unContactoSeValidaYSeLimpia() {
        assertFalse(SolicitudContacto("L", "8111111111").esValida)
        assertFalse(SolicitudContacto("Laura", "123").esValida)
        assertEquals(
            SolicitudContacto("Laura", "8111111111", null), SolicitudContacto(" Laura ", "(81) 1111-1111", " ").limpia,
        )
    }

    // Invitaciones (HU-17, HU-26)

    @Test fun codigoYEnlaceDeInvitacion() {
        assertEquals("ABCDE-FGHJK", CodigoInvitacion.formatear("abcde fghjk"))
        assertEquals("ABCDEFGHJK", CodigoInvitacion.normalizar("ABCDE-FGHJK"))
        assertTrue(CodigoInvitacion.esCompleto("abcde-fghjk"))
        assertFalse(CodigoInvitacion.esCompleto("ABCDE"))
        assertEquals("ABCDEFGHJK", CodigoInvitacion.desdeEnlace("cruzcontigo://invitacion/ABCDEFGHJK"))
        listOf(
            "cruzcontigo://otra/ABCDEFGHJK", "https://invitacion/ABCDEFGHJK", "cruzcontigo://invitacion/ABC",
            "cruzcontigo://invitacion", "esto no es un enlace",
        ).forEach { assertNull(it, CodigoInvitacion.desdeEnlace(it)) }
    }

    @Test fun laInvitacionSeValidaYSeLimpia() {
        val ahora = Instant.now()
        val temporal = SolicitudInvitacion(rol = RolAcceso.temporal, aceptaAviso = true)
        assertFalse(temporal.esValida)
        assertFalse(temporal.copy(accesoHasta = ahora.minusSeconds(60)).esValida)
        assertFalse(temporal.copy(accesoHasta = ahora + Duration.ofDays(400)).esValida)
        assertTrue(temporal.copy(accesoHasta = ahora + Duration.ofDays(3)).esValida)

        assertFalse(SolicitudInvitacion().esValida)
        assertFalse(SolicitudInvitacion("81123", aceptaAviso = true).esValida)
        assertTrue(SolicitudInvitacion("81 1234 5678", aceptaAviso = true).esValida)
        assertTrue(SolicitudInvitacion(aceptaAviso = true).esValida)

        val limpia = SolicitudInvitacion(
            "(81) 1234-5678", relacion = "  ", accesoHasta = ahora, permisoFicha = true, aceptaAviso = true,
        ).limpia
        assertEquals("8112345678", limpia.telefono)
        assertNull(limpia.relacion)
        assertNull(limpia.accesoHasta)
        assertFalse(limpia.permisoFicha)
    }

    @Test fun decodificaLaInvitacionCreada() {
        val creada = json.decodeFromString<InvitacionCreada>(
            """{"invitacion":{"id":"6f1c2b8e-1d2a-4c3b-9e8f-0a1b2c3d4e5f","telefono":"•••• 5678","rol":"temporal",
            "relacion":null,"accesoHasta":"2026-12-01T23:59:00Z","permisoFicha":false,
            "expiraEn":"2026-11-24T18:00:00Z"},"codigo":"ABCDE-FGHJK",
            "enlace":"cruzcontigo://invitacion/ABCDEFGHJK"}""",
        )
        assertEquals(RolAcceso.temporal, creada.invitacion.rol)
        assertTrue("ABCDE-FGHJK" in creada.mensaje("Rosa"))
        assertTrue(creada.enlace in creada.mensaje("Rosa"))
    }

    // Diario y recordatorios

    @Test fun unaNotaVaciaLargaOFuturaNoSeGuarda() {
        assertFalse(SolicitudNota(texto = "   ").esValida)
        assertFalse(SolicitudNota(texto = "Comió bien", fecha = Instant.now().plusSeconds(3600)).esValida)
        assertFalse(SolicitudNota(texto = "a".repeat(2001)).esValida)
        assertTrue(SolicitudNota(CategoriaNota.animo, "Contenta").esValida)
    }

    @Test fun elDiarioAgrupaPorDia() = runTest {
        val id = UUID.randomUUID()
        // Mediodía de hoy: restar un minuto no cambia de día.
        val hoy = Instant.now().atZone(ZoneId.systemDefault()).toLocalDate().alMediodia()
        val notas = listOf(hoy.minus(Duration.ofDays(1)), hoy, hoy.minusSeconds(60)).map {
            NotaDiario(
                UUID.randomUUID(), id, CategoriaNota.otro, "x", it, it, null, NotaDiario.Autor("Ana", true),
            )
        }
        val modelo = DiarioViewModel(id, object : DiarioRepository {
            override suspend fun listar(familiarID: UUID, categoria: CategoriaNota?, antes: Instant?) = notas
            override suspend fun guardar(nota: SolicitudNota, id: UUID?, familiarID: UUID) = notas.first()
            override suspend fun eliminar(id: UUID, familiarID: UUID) = Unit
        })
        modelo.cargar()
        assertEquals(listOf(2, 1), modelo.porDia.map { it.second.size })
        assertEquals(hoy, modelo.porDia.first().second.first().fecha)
    }

    @Test fun losRecordatoriosDeHoyUsanElDiaLocal() {
        val zona = ZoneId.of("America/Monterrey")
        val ahora = Instant.parse("2026-11-20T01:00:00Z")
        fun recordatorio(titulo: String, fecha: String, completado: Boolean = false) =
            Recordatorio(UUID.randomUUID(), titulo, UUID.randomUUID(), Instant.parse(fecha), completado)

        val temprano = recordatorio("Llamar a Ana", "2026-11-19T06:30:00Z", completado = true)
        val noche = recordatorio("Preparar la cena", "2026-11-20T03:00:00Z")
        val todos = listOf(
            recordatorio("De mañana", "2026-11-20T06:00:00Z"), noche,
            recordatorio("De ayer", "2026-11-19T05:59:59Z"), temprano,
        )
        val hoy = ConsultaFrida.Periodo.hoy
        assertEquals(
            listOf(noche, temprano), ResumenRecordatoriosFrida.filtrar(todos, hoy, ahora = ahora, zona = zona),
        )
        assertEquals(
            listOf(noche),
            ResumenRecordatoriosFrida.filtrar(todos, hoy, pendientes = true, ahora = ahora, zona = zona),
        )
    }
}

private fun miembro(rol: RolAcceso, esTuCuenta: Boolean = false) = MiembroAcceso(
    UUID.randomUUID(), "Ana", "•••• 1234", rol, null, EstadoAcceso.activo, null, esTuCuenta,
)
