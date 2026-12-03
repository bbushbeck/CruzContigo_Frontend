package com.bushbeck.cruzcontigo

import com.bushbeck.cruzcontigo.model.MedicamentoTranscrito
import com.bushbeck.cruzcontigo.model.MedicationDraft
import com.bushbeck.cruzcontigo.service.CategoriaRecordatorio
import com.bushbeck.cruzcontigo.service.ClasificadorRecordatorios
import com.bushbeck.cruzcontigo.service.RecetaTextoParser
import java.time.LocalDate
import org.junit.Assert.*
import org.junit.Test

class RecetaTest {
    private fun leer(vararg lineas: String) = RecetaTextoParser.medicamentos(lineas.toList())

    @Test fun extraeUnMedicamentoConSuIndicacion() {
        val medicamentos = leer(
            "Hospital General Cruz Roja", "Paciente: Juan Pérez López", "Fecha: 18/11/2026",
            "Paracetamol 500 mg tabletas", "Tomar 1 tableta cada 8 horas por 5 días",
            "Dra. Ana Ruiz  Cédula 1234567",
        )
        assertEquals(
            listOf(
                MedicamentoTranscrito(
                    "Paracetamol", "500", "mg", "tabletas", "cada 8 horas", 5,
                    "Tomar 1 tableta cada 8 horas por 5 días",
                ),
            ),
            medicamentos,
        )
    }

    @Test fun separaVariosMedicamentosNumerados() {
        val medicamentos = leer(
            "1. Amoxicilina 250 mg/5 ml suspensión", "Tomar 5 ml cada 12 horas durante 7 días",
            "2) Ibuprofeno 400 mg", "1 tableta cada 8 horas por 2 semanas",
        )
        assertEquals(listOf("Amoxicilina", "Ibuprofeno"), medicamentos.map { it.nombre })
        assertEquals("250", medicamentos[0].dosis)
        assertEquals("suspensión", medicamentos[0].presentacion)
        assertEquals("cada 12 horas", medicamentos[0].frecuencia)
        assertEquals(7, medicamentos[0].duracionDias)
        assertEquals("cada 8 horas", medicamentos[1].frecuencia)
        assertEquals(14, medicamentos[1].duracionDias)
    }

    @Test fun usaElNombreDeLaLineaAnterior() {
        val omeprazol = leer("Omeprazol", "20 mg cápsulas", "Una vez al día en ayunas").single()
        assertEquals("Omeprazol", omeprazol.nombre)
        assertEquals("20", omeprazol.dosis)
        assertEquals("cápsulas", omeprazol.presentacion)
    }

    @Test fun noConfundeEncabezadosConMedicamentos() {
        val nombres = leer("Tel: 55 1234 5678", "Telmisartán 40 mg", "Dramamine 50 mg tabletas").map { it.nombre }
        assertEquals(listOf("Telmisartán", "Dramamine"), nombres)
        assertTrue(leer("Paciente: Ana", "Diagnóstico: faringitis").isEmpty())
    }

    @Test fun aplicarLlenaElFormulario() {
        val draft = MedicationDraft().aplicar(
            MedicamentoTranscrito(
                "Paracetamol", "500 mg", "mg", "tabletas", "cada 8 horas", 5, "Tomar con alimentos",
            ),
        )
        assertEquals("500", draft.dose)
        assertEquals("cada 8 horas", draft.frequency)
        assertTrue(draft.hasEndDate)
        assertEquals(LocalDate.now().plusDays(4), draft.endDate)
        assertTrue(draft.isValid)

        val sinDuracion = draft.aplicar(MedicamentoTranscrito("Loratadina", "10", "mg"))
        assertFalse(sinDuracion.hasEndDate)
        assertTrue(sinDuracion.frequency.isEmpty())
    }

    @Test fun laDosisAceptaComaYRechazaCero() {
        val draft = MedicationDraft(name = "X", dose = "0,5")
        assertTrue(draft.isValid)
        listOf("0", "0.00", "1.234", "-1", "abc", "").forEach {
            assertFalse(it, draft.copy(dose = it).isValid)
        }
    }

    @Test fun sugiereCategoriasSoloSiHayParecido() {
        assertEquals(CategoriaRecordatorio.medicamento, ClasificadorRecordatorios.clasificar("Tomar pastilla"))
        assertEquals(CategoriaRecordatorio.citaMedica, ClasificadorRecordatorios.clasificar("Cita con el cardiólogo"))
        assertNull(ClasificadorRecordatorios.clasificar("xyz"))
    }
}
