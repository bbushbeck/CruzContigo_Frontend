package com.bushbeck.cruzcontigo.model

import java.math.BigDecimal
import java.time.LocalDate
import java.util.UUID
import kotlinx.serialization.Serializable

enum class MedicationStatus(val titulo: String) { active("Actual"), discontinued("Anterior") }

@Serializable
data class Medication(
    val id: ID = UUID.randomUUID(),
    val recipientID: ID,
    val name: String,
    val presentation: String? = null,
    val dose: String,
    val unit: String? = null,
    val frequency: String? = null,
    val startDate: String,
    val endDate: String? = null,
    val indication: String? = null,
    val stock: String? = null,
    val refillThresholdDays: Int = 5,
) {
    val status: MedicationStatus
        get() = if (endDate != null && endDate < MedicationDay.hoy()) MedicationStatus.discontinued
        else MedicationStatus.active

    val doseLabel: String get() = listOfNotNull(sinCerosFinales(dose), unit).filter { it.isNotEmpty() }.joinToString(" ")
}

private fun sinCerosFinales(texto: String): String {
    if ('.' !in texto || texto.toDoubleOrNull() == null) return texto
    return texto.trimEnd('0').trimEnd('.')
}

data class MedicationDraft(
    val name: String = "",
    val presentation: String = "",
    val dose: String = "",
    val unit: String = "",
    val frequency: String = "",
    val startDate: LocalDate = LocalDate.now(),
    val hasEndDate: Boolean = false,
    val endDate: LocalDate = LocalDate.now(),
    val indication: String = "",
    val stock: String = "",
    val refillThresholdDays: Int = 5,
) {
    val isValid: Boolean
        get() = name.isNotBlank() && name.length <= 120 &&
            validDecimal(dose, positive = true) && presentation.length <= 60 &&
            unit.length <= 10 && frequency.length <= 60 && indication.toByteArray().size <= 65535 &&
            (stock.isBlank() || validDecimal(stock, positive = false)) &&
            (!hasEndDate || endDate >= startDate)

    /** Construye el tratamiento. Solo debe llamarse cuando `isValid` es verdadero. */
    fun medication(id: UUID, recipientID: UUID) = Medication(
        id = id,
        recipientID = recipientID,
        name = name.trim(),
        presentation = presentation.oNulo(),
        dose = decimalText(dose),
        unit = unit.oNulo(),
        frequency = frequency.oNulo(),
        startDate = MedicationDay.string(startDate),
        endDate = if (hasEndDate) MedicationDay.string(endDate) else null,
        indication = indication.oNulo(),
        stock = if (stock.isBlank()) null else decimalText(stock),
        refillThresholdDays = refillThresholdDays,
    )

    /**
     * Llena el formulario con lo que se leyó de la receta. Los campos que la receta
     * no trae quedan vacíos para no mezclar datos de dos medicamentos.
     */
    fun aplicar(medicamento: MedicamentoTranscrito): MedicationDraft {
        val dias = medicamento.duracionDias?.takeIf { it > 0 }
        return copy(
            name = recortar(medicamento.nombre, 120),
            dose = dosisNumerica(medicamento.dosis),
            unit = recortar(medicamento.unidad, 10),
            presentation = recortar(medicamento.presentacion, 60),
            frequency = recortar(medicamento.frecuencia, 60),
            indication = recortar(medicamento.indicacion, 2000),
            hasEndDate = dias != null,
            // "Por 7 días" empezando hoy termina el sexto día después de hoy (la fecha de fin es inclusiva).
            endDate = if (dias != null) startDate.plusDays(dias - 1L) else startDate,
        )
    }

    companion object {
        fun de(medication: Medication): MedicationDraft {
            val inicio = MedicationDay.date(medication.startDate) ?: LocalDate.now()
            return MedicationDraft(
                name = medication.name,
                presentation = medication.presentation.orEmpty(),
                dose = medication.dose,
                unit = medication.unit.orEmpty(),
                frequency = medication.frequency.orEmpty(),
                startDate = inicio,
                hasEndDate = medication.endDate != null,
                endDate = medication.endDate?.let(MedicationDay::date) ?: inicio,
                indication = medication.indication.orEmpty(),
                stock = medication.stock.orEmpty(),
                refillThresholdDays = medication.refillThresholdDays,
            )
        }

        private val decimal = Regex("^[0-9]{1,8}(\\.[0-9]{1,2})?$")
        private val numero = Regex("[0-9]+([.,][0-9]+)?")

        private fun decimalText(valor: String) = valor.trim().replace(',', '.')

        private fun validDecimal(valor: String, positive: Boolean): Boolean {
            val normalizado = decimalText(valor)
            if (!decimal.matches(normalizado)) return false
            return !positive || BigDecimal(normalizado).signum() > 0
        }

        private fun recortar(texto: String?, maximo: Int) = texto.orEmpty().trim().take(maximo)

        /** El formulario solo acepta números; si la receta dice "500 mg", toma el número. */
        private fun dosisNumerica(texto: String?): String {
            val limpio = texto.orEmpty().trim()
            return numero.find(limpio)?.value ?: limpio
        }
    }
}

data class MedicamentoTranscrito(
    val nombre: String,
    val dosis: String? = null,
    val unidad: String? = null,
    val presentacion: String? = null,
    val frecuencia: String? = null,
    val duracionDias: Int? = null,
    val indicacion: String? = null,
)

@Serializable
enum class EstadoToma(val titulo: String) { tomada("Tomada"), omitida("Omitida"), pospuesta("Pospuesta") }

@Serializable
data class Toma(
    val id: ID,
    val medicamentoID: ID? = null,
    val estado: EstadoToma,
    val programadaPara: Fecha,
    val registradaEn: Fecha,
    val autor: String? = null,
)

@Serializable
data class DatosToma(val estado: EstadoToma, val programadaPara: Fecha? = null)
