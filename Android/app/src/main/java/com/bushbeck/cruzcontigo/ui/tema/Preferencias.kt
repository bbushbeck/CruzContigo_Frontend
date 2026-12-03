package com.bushbeck.cruzcontigo.ui.tema

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.core.content.edit
import com.bushbeck.cruzcontigo.CruzContigoApp
import com.bushbeck.cruzcontigo.model.RolUsuario
import com.bushbeck.cruzcontigo.ui.componentes.Iconos
import kotlin.properties.ReadWriteProperty
import kotlin.reflect.KProperty

enum class Apariencia(val titulo: String) {
    sistema("Automática"), clara("Clara"), oscura("Oscura");

    val icono: ImageVector
        get() = when (this) {
            sistema -> Iconos.Contraste
            clara -> Iconos.Sol
            oscura -> Iconos.Luna
        }
}

/** Ajustes guardados en el teléfono. Al cambiar uno, la interfaz se actualiza al instante. */
object Preferencias {
    private val prefs: SharedPreferences by lazy {
        CruzContigoApp.contexto.getSharedPreferences("preferencias", Context.MODE_PRIVATE)
    }

    /** Factor de cada tamaño de letra; equivale a los tamaños de texto de iOS (de L a AX3). */
    val tamanos = listOf(1f, 1.12f, 1.24f, 1.35f, 1.65f, 1.94f, 2.35f)
    val nombresTamano = listOf("Normal", "Grande", "Más grande", "Muy grande", "Enorme", "Extra enorme", "Máximo")

    var dislexia by booleano("pref.dislexia", false)
    var tamanoDelSistema by booleano("pref.tamanoSistema", true)
    var masContraste by booleano("pref.contraste", false)
    var reducirMovimiento by booleano("pref.reducirMovimiento", false)
    var vibraciones by booleano("pref.vibraciones", true)
    var textoEnNegritas by booleano("pref.negritas", false)
    var lecturaFacil by booleano("pref.lecturaFacil", false)
    var indiceTamano by Guardada("pref.tamano", 1, SharedPreferences::getInt, SharedPreferences.Editor::putInt)
    private var nombreApariencia by texto("pref.apariencia", Apariencia.sistema.name)

    var apariencia: Apariencia
        get() = Apariencia.entries.find { it.name == nombreApariencia } ?: Apariencia.sistema
        set(valor) { nombreApariencia = valor.name }

    // Estado de la app
    var onboardingCompletado by booleano("onboardingCompletado", false)
    var bloqueoBiometrico by booleano("bloqueoBiometrico", true)
    var primerosPasosOcultos by booleano("primerosPasosOcultos", false)
    var personaSeleccionada by texto("personaSeleccionadaID", "")
    private var nombreRol by texto("rolUsuario", RolUsuario.cuidador.name)

    var rol: RolUsuario
        get() = RolUsuario.entries.find { it.name == nombreRol } ?: RolUsuario.cuidador
        set(valor) { nombreRol = valor.name }

    val recibeCuidados get() = rol == RolUsuario.recibeCuidados

    fun restablecer() {
        apariencia = Apariencia.sistema
        dislexia = false
        tamanoDelSistema = true
        indiceTamano = 1
        masContraste = false
        reducirMovimiento = false
        vibraciones = true
        textoEnNegritas = false
        lecturaFacil = false
    }

    private fun booleano(clave: String, inicial: Boolean) =
        Guardada(clave, inicial, SharedPreferences::getBoolean, SharedPreferences.Editor::putBoolean)

    private fun texto(clave: String, inicial: String) = Guardada(
        clave, inicial, { c, i -> getString(c, i) ?: i }, SharedPreferences.Editor::putString,
    )

    private class Guardada<T>(
        private val clave: String,
        private val inicial: T,
        private val leer: SharedPreferences.(String, T) -> T,
        private val escribir: SharedPreferences.Editor.(String, T) -> SharedPreferences.Editor,
    ) : ReadWriteProperty<Any?, T> {
        private val estado by lazy { mutableStateOf(prefs.leer(clave, inicial)) }

        override fun getValue(thisRef: Any?, property: KProperty<*>): T = estado.value

        override fun setValue(thisRef: Any?, property: KProperty<*>, value: T) {
            estado.value = value
            prefs.edit { escribir(clave, value) }
        }
    }
}
