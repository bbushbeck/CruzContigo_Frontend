package com.bushbeck.cruzcontigo

import com.bushbeck.cruzcontigo.model.*
import com.bushbeck.cruzcontigo.service.Almacen
import com.bushbeck.cruzcontigo.service.Cifrador
import com.bushbeck.cruzcontigo.service.DocumentosMedicosRepository
import com.bushbeck.cruzcontigo.viewmodel.AuthViewModel
import com.bushbeck.cruzcontigo.viewmodel.SolicitudesDeFrida
import java.time.Instant
import java.time.LocalDate
import java.util.UUID
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

fun familiar(
    nombre: String = "Rosa", apellidos: String = "López", parentesco: Parentesco = Parentesco.madre,
    rol: String? = null, telefono: String? = null, permisoFicha: Boolean? = null,
) = Familiar(
    nombre = nombre, apellidos = apellidos, fechaNacimiento = Instant.now(), parentesco = parentesco,
    tipoCuidado = TipoCuidado.adultoMayor, telefono = telefono, rol = rol, permisoFicha = permisoFicha,
)

class ModelosTest {
    @get:Rule
    val carpeta = TemporaryFolder()

    @Test fun nombreInicialesYTelefono() {
        assertEquals("Ana López", familiar("Ana").nombreCompleto)
        assertEquals("AL", familiar("ana", "lópez").iniciales)
        assertEquals("María", FamiliarDraft(nombre = "  María José ").nombreCorto)
        assertEquals("8112345678", FamiliarDraft(telefono = "+52 81 1234 5678").telefonoDigitos)
        assertEquals("81 1234 5678", formatearTelefono("8112345678"))
        assertEquals("+528112345678", AuthViewModel.telefonoParaEnvio("81 1234 5678"))
        assertEquals("+1 555 123 4567", AuthViewModel.telefonoParaEnvio("+1 555 123 4567"))
    }

    @Test fun fechaInvalidaRegresaNull() {
        assertNull(FamiliarDraft(dia = "31", mes = 2, anio = "1950").fechaNacimiento)
        assertEquals(LocalDate.of(1952, 3, 15), FamiliarDraft(dia = "15", mes = 3, anio = "1952").fechaNacimiento)
    }

    @Test fun unaPersonaNacidaHoyNoQuedaEnElFuturo() {
        val hoy = LocalDate.now()
        val draft = FamiliarDraft(
            "Ana", "López", "${hoy.dayOfMonth}", hoy.monthValue, "${hoy.year}", Parentesco.hija, TipoCuidado.otro,
        )
        assertTrue(draft.construir()!!.fechaNacimiento <= Instant.now())
    }

    @Test fun fichaConservaCamposYValidaLongitud() {
        val ficha = FichaMedica(
            UUID.randomUUID(), TipoSanguineo.oPositivo, medicoTratante = "Dra. López",
            institucionSalud = "IMSS", antecedentes = "Padre con diabetes",
        )
        assertTrue(ficha.esValida)
        assertFalse(ficha.copy(antecedentes = "a".repeat(4001)).esValida)
        val pendiente = FichaMedica(UUID.randomUUID(), TipoSanguineo.desconocido)
        assertTrue("tipo de sangre" in pendiente.datosPendientes)
        assertFalse(pendiente.tieneDetalles)
    }

    @Test fun permisosPorRol() {
        assertFalse(familiar(rol = "solo_lectura").puedeEditar)
        assertTrue(familiar(rol = "cocuidador").puedeEditar)

        val profesional = familiar(rol = "profesional")
        assertFalse(profesional.puedeEditar)
        assertFalse(profesional.puedeGestionarAccesos)
        assertEquals(listOf(Modulo.fichaMedica), profesional.modulosVisibles)
        assertTrue(familiar(rol = "administrador").puedeGestionarAccesos)
        assertFalse(familiar(rol = "cocuidador").puedeGestionarAccesos)

        val temporal = familiar(rol = "temporal")
        assertFalse(Modulo.fichaMedica in temporal.modulosVisibles)
        assertFalse(Modulo.emergencia in temporal.modulosVisibles)
        assertTrue(Modulo.diario in temporal.modulosVisibles)
        assertFalse(temporal.veRedDeCuidado)
        assertTrue(temporal.puedeEscribirDiario)
        assertTrue(Modulo.fichaMedica in familiar(rol = "temporal", permisoFicha = true).modulosVisibles)

        val lectura = familiar(rol = "solo_lectura")
        assertEquals(Modulo.delPerfil, lectura.modulosVisibles)
        assertFalse(lectura.puedeEscribirDiario)
        assertTrue(lectura.veRedDeCuidado)
    }

    @Test fun documentosSeGuardanCifradosYSeEliminan() {
        val antesCarpeta = Almacen.carpeta
        val antesCifrador = Almacen.cifrador
        Almacen.carpeta = { carpeta.root }
        Almacen.cifrador = object : Cifrador {
            override fun cifrar(datos: ByteArray) = datos.reversedArray()
            override fun descifrar(datos: ByteArray) = datos.reversedArray()
        }
        try {
            val id = UUID.randomUUID()
            DocumentosMedicosRepository.guardar(byteArrayOf(0, 1, 2), "Receta", "jpg", TipoDocumento.receta, id)
            val documento = DocumentosMedicosRepository.listar(id).single()
            assertEquals(TipoDocumento.receta, documento.tipo)
            assertArrayEquals(byteArrayOf(0, 1, 2), DocumentosMedicosRepository.leer(documento))
            assertArrayEquals(
                byteArrayOf(2, 1, 0), carpeta.root.resolve("documentos-medicos/${documento.archivo}").readBytes(),
            )
            assertThrows(Exception::class.java) {
                DocumentosMedicosRepository.guardar(byteArrayOf(1), "x", "exe", TipoDocumento.receta, id)
            }
            DocumentosMedicosRepository.eliminar(documento)
            assertTrue(DocumentosMedicosRepository.listar(id).isEmpty())
            assertNull(DocumentosMedicosRepository.leer(documento))
        } finally {
            Almacen.carpeta = antesCarpeta
            Almacen.cifrador = antesCifrador
        }
    }

    @Test fun jsonComoLoEsperaLaApi() {
        val medicamento = Medication(
            recipientID = UUID.randomUUID(), name = "Metformina", dose = "850", startDate = "2026-01-01",
        )
        val texto = json.encodeToString(Medication.serializer(), medicamento)
        // El esquema del servidor es estricto: sin campos calculados. Los nulos se omiten.
        assertFalse("status" in texto || "doseLabel" in texto || "endDate" in texto)
        assertTrue("\"refillThresholdDays\":5" in texto)

        val nota = SolicitudNota(CategoriaNota.sueno, "Bien", Instant.parse("2026-11-17T08:00:00.123Z"))
        assertTrue("\"fecha\":\"2026-11-17T08:00:00Z\"" in json.encodeToString(SolicitudNota.serializer(), nota))

        val ficha = FichaMedica(UUID.randomUUID(), TipoSanguineo.abNegativo)
        assertTrue("\"AB-\"" in json.encodeToString(FichaMedica.serializer(), ficha))
    }

    @Test fun unaSolicitudDeFridaSeEntregaUnaVez() {
        SolicitudesDeFrida.abrir("  ¿Qué recordatorios tengo hoy?  ")
        val primera = SolicitudesDeFrida.tomar()
        assertEquals("¿Qué recordatorios tengo hoy?", primera?.pregunta)
        assertNull(SolicitudesDeFrida.tomar())
        SolicitudesDeFrida.abrir("¿Qué recordatorios tengo hoy?")
        assertNotSame(primera, SolicitudesDeFrida.tomar())
        SolicitudesDeFrida.abrir()
        assertNull(SolicitudesDeFrida.tomar()!!.pregunta)
    }
}
