package com.bushbeck.cruzcontigo.model

import java.time.Instant
import java.time.LocalDate
import java.time.Period
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeParseException
import java.util.Locale

val esMX: Locale = Locale.forLanguageTag("es-MX")

private fun Instant.con(patron: String): String =
    DateTimeFormatter.ofPattern(patron, esMX).withZone(ZoneId.systemDefault()).format(this)

/** 19 nov, 8:30 a.m. */
val Instant.fechaCorta: String get() = con("d MMM, h:mm a")

/** 19 nov 2026 */
val Instant.fechaAbreviada: String get() = con("d MMM yyyy")

/** 19 nov 2026, 8:30 a.m. */
val Instant.fechaHoraAbreviada: String get() = con("d MMM yyyy, h:mm a")

/** 19 de noviembre de 2026 */
val Instant.fechaLarga: String get() = con("d 'de' MMMM 'de' yyyy")

/** 19 de noviembre de 2026, 8:30 a.m. */
val Instant.fechaHoraLarga: String get() = con("d 'de' MMMM 'de' yyyy, h:mm a")

/** 19/11/2026 */
val Instant.fechaNumerica: String get() = con("d/M/yyyy")

val Instant.hora: String get() = con("h:mm a")

val Instant.dia: LocalDate get() = atZone(ZoneId.systemDefault()).toLocalDate()

fun LocalDate.alMediodia(): Instant = atTime(12, 0).atZone(ZoneId.systemDefault()).toInstant()

fun aniosDesde(fecha: LocalDate, hoy: LocalDate = LocalDate.now()): Int = Period.between(fecha, hoy).years

/** Fechas de tratamiento: un día del calendario, sin hora ni zona (`yyyy-MM-dd`). */
object MedicationDay {
    fun string(fecha: LocalDate): String = fecha.toString()

    fun date(texto: String): LocalDate? = try {
        LocalDate.parse(texto)
    } catch (_: DateTimeParseException) {
        null
    }

    fun hoy(): String = string(LocalDate.now())

    fun label(texto: String): String =
        date(texto)?.format(DateTimeFormatter.ofPattern("d MMM yyyy", esMX)) ?: texto
}

/** Teléfonos de 10 dígitos como «81 1234 5678». */
fun formatearTelefono(t: String): String =
    if (t.length != 10) t else "${t.take(2)} ${t.substring(2, 6)} ${t.takeLast(4)}"

/** Solo los dígitos 0-9, para que el servidor siempre reciba ASCII. */
fun String.digitos(): String = filter { it in '0'..'9' }

fun String.oNulo(): String? = trim().ifEmpty { null }
