package com.bushbeck.cruzcontigo.model

import androidx.compose.ui.graphics.vector.ImageVector
import com.bushbeck.cruzcontigo.ui.componentes.Iconos
import java.time.DateTimeException
import java.time.Instant
import java.time.LocalDate
import java.util.UUID
import kotlinx.serialization.Serializable

@Serializable
enum class Parentesco(val titulo: String) {
    madre("Madre"), padre("Padre"), abuela("Abuela"), abuelo("Abuelo"), hijo("Hijo"), hija("Hija"),
    pareja("Pareja"), hermano("Hermano"), hermana("Hermana"), otro("Otro"),
}

@Serializable
enum class TipoCuidado(val titulo: String, val descripcion: String) {
    adultoMayor("Adulto mayor", "Necesita apoyo por su edad."),
    discapacidad("Discapacidad", "Motriz, visual, auditiva, intelectual u otra."),
    enfermedadCronica("Enfermedad crónica", "Diabetes, hipertensión u otra condición de largo plazo."),
    recuperacion("En recuperación", "Se recupera de una cirugía, accidente o enfermedad."),
    menorNecesidades("Menor con necesidades especiales", "Niña, niño o adolescente que requiere cuidados especiales."),
    otro("Otro", "Otra situación que no aparece aquí.");

    val icono: ImageVector
        get() = when (this) {
            adultoMayor -> Iconos.Caminar
            discapacidad -> Iconos.SillaDeRuedas
            enfermedadCronica -> Iconos.CorazonPulso
            recuperacion -> Iconos.Curita
            menorNecesidades -> Iconos.AdultoConMenor
            otro -> Iconos.Persona
        }
}

@Serializable
data class Familiar(
    val id: ID = UUID.randomUUID(),
    val nombre: String,
    val apellidos: String,
    val fechaNacimiento: Fecha,
    val parentesco: Parentesco,
    val tipoCuidado: TipoCuidado,
    val telefono: String? = null,
    val notas: String? = null,
    val fechaRegistro: Fecha = Instant.now(),
    val rol: String? = null,
    /** HU-17: un acceso temporal vence solo en esta fecha. */
    val accesoVenceEn: Fecha? = null,
    /** HU-26: si un acceso temporal incluye la ficha médica. */
    val permisoFicha: Boolean? = null,
) {
    val nombreCompleto: String get() = "$nombre $apellidos"

    val puedeEditar: Boolean get() = rol == null || rol in listOf("titular", "administrador", "cocuidador")

    /** Acceso institucional bajo convenio: solo consulta la ficha médica (HU-16). */
    val esProfesional: Boolean get() = rol == RolAcceso.profesional.valor

    val esTitular: Boolean get() = rol == RolAcceso.titular.valor

    /**
     * La persona titular o su responsable deciden quién accede (HU-08). El servidor
     * confirma el permiso; esto solo decide si se muestra la opción.
     */
    val puedeGestionarAccesos: Boolean get() = esTitular || rol == RolAcceso.administrador.valor

    /** Cuidador contratado o de apoyo con fecha de vencimiento (HU-26). */
    val esTemporal: Boolean get() = rol == RolAcceso.temporal.valor

    /** La red (quién más cuida) no se muestra a accesos temporales ni profesionales. */
    val veRedDeCuidado: Boolean get() = !esTemporal && !esProfesional

    val puedeEscribirDiario: Boolean
        get() = rol == null || rol in listOf("titular", "administrador", "cocuidador", "temporal")

    val accesoVigente: Boolean get() = accesoVenceEn?.isAfter(Instant.now()) ?: true

    /** El invitado solo ve lo que su rol permite (HU-17). El servidor aplica lo mismo. */
    val modulosVisibles: List<Modulo>
        get() = when {
            esProfesional -> listOf(Modulo.fichaMedica)
            esTemporal -> {
                val ficha = if (permisoFicha == true) listOf(Modulo.fichaMedica, Modulo.emergencia) else emptyList()
                ficha + listOf(Modulo.recordatorios, Modulo.citas, Modulo.diario)
            }
            else -> Modulo.delPerfil
        }

    val iniciales: String get() = (nombre.take(1) + apellidos.take(1)).uppercase(esMX)

    val indiceColor: Int get() = (id.mostSignificantBits ushr 56).toInt()

    val edad: Int get() = aniosDesde(fechaNacimiento.dia)
}

data class FamiliarDraft(
    val nombre: String = "",
    val apellidos: String = "",
    val dia: String = "",
    val mes: Int? = null,
    val anio: String = "",
    val parentesco: Parentesco? = null,
    val tipoCuidado: TipoCuidado? = null,
    val telefono: String = "",
    val notas: String = "",
) {
    enum class Campo { nombre, apellidos, dia, mes, anio, parentesco, tipoCuidado, telefono, notas }

    enum class Paso(val campos: List<Campo>) {
        nombre(listOf(Campo.nombre, Campo.apellidos)),
        relacion(listOf(Campo.parentesco)),
        nacimiento(listOf(Campo.dia, Campo.mes, Campo.anio)),
        cuidado(listOf(Campo.tipoCuidado)),
        contacto(listOf(Campo.telefono, Campo.notas)),
        revision(emptyList());

        companion object {
            val preguntas = entries - revision
        }
    }

    val nombreCorto: String get() = nombre.trim().split(" ").first()

    val telefonoDigitos: String
        get() = telefono.digitos().let { if (it.length == 12 && it.startsWith("52")) it.drop(2) else it }

    val fechaNacimiento: LocalDate?
        get() {
            val d = dia.toIntOrNull() ?: return null
            val m = mes ?: return null
            val a = anio.toIntOrNull() ?: return null
            return try {
                LocalDate.of(a, m, d)
            } catch (_: DateTimeException) {
                null
            }
        }

    val edad: Int? get() = fechaNacimiento?.takeIf { it <= LocalDate.now() }?.let { aniosDesde(it) }

    val tieneDatos: Boolean get() = this != FamiliarDraft()

    val errores: Map<Campo, String>
        get() = buildMap {
            val nombreLimpio = nombre.trim()
            if (nombreLimpio.isEmpty()) put(Campo.nombre, "Escribe su nombre.")
            else if (nombreLimpio.length < 2) put(Campo.nombre, "El nombre debe tener al menos 2 letras.")
            if (apellidos.isBlank()) put(Campo.apellidos, "Escribe al menos un apellido.")

            val hoy = LocalDate.now()
            if (dia.isEmpty()) put(Campo.dia, "Falta el día.")
            else if (dia.toIntOrNull()?.let { it !in 1..31 } == true) put(Campo.dia, "El día debe estar entre 1 y 31.")
            if (mes == null) put(Campo.mes, "Elige el mes.")
            if (anio.isEmpty()) put(Campo.anio, "Falta el año.")
            else if (anio.length != 4) put(Campo.anio, "Escribe el año con 4 cifras, por ejemplo 1955.")
            else if (anio.toIntOrNull()?.let { it < hoy.year - 120 } == true) {
                put(Campo.anio, "Revisa el año: parece demasiado antiguo.")
            }
            if (Campo.dia !in this && Campo.mes !in this && Campo.anio !in this) {
                val fecha = fechaNacimiento
                if (fecha == null) put(Campo.dia, "Esa fecha no existe. Revisa el día y el mes.")
                else if (fecha > hoy) put(Campo.anio, "La fecha no puede ser futura.")
            }

            if (parentesco == null) put(Campo.parentesco, "Elige una opción para continuar.")
            if (tipoCuidado == null) put(Campo.tipoCuidado, "Elige una opción para continuar.")

            if (telefono.isNotEmpty() && telefonoDigitos.length != 10) {
                put(Campo.telefono, "El teléfono debe tener 10 dígitos, por ejemplo 81 1234 5678.")
            }
        }

    fun errores(paso: Paso): Map<Campo, String> = errores.filterKeys { it in paso.campos }

    val esValido: Boolean get() = errores.isEmpty()

    fun construir(): Familiar? {
        if (!esValido) return null
        val fecha = fechaNacimiento ?: return null
        // Mediodía local, pero nunca en el futuro: alguien puede nacer hoy por la mañana.
        val nacimiento = minOf(fecha.alMediodia(), Instant.now())
        return Familiar(
            nombre = nombre.trim(),
            apellidos = apellidos.trim(),
            fechaNacimiento = nacimiento,
            parentesco = parentesco ?: return null,
            tipoCuidado = tipoCuidado ?: return null,
            telefono = if (telefono.isEmpty()) null else telefonoDigitos,
            notas = notas.oNulo(),
        )
    }

    companion object {
        val meses = listOf(
            "enero", "febrero", "marzo", "abril", "mayo", "junio", "julio", "agosto",
            "septiembre", "octubre", "noviembre", "diciembre",
        )
    }
}
