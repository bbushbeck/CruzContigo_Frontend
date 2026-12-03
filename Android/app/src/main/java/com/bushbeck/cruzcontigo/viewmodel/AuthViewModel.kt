package com.bushbeck.cruzcontigo.viewmodel

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import com.bushbeck.cruzcontigo.model.digitos
import com.bushbeck.cruzcontigo.service.AuthService
import com.bushbeck.cruzcontigo.service.AuthTokenStore
import com.bushbeck.cruzcontigo.service.FichasEmergenciaGuardadas
import com.bushbeck.cruzcontigo.service.enDisco
import com.bushbeck.cruzcontigo.service.intentar
import com.bushbeck.cruzcontigo.service.mensaje

class AuthViewModel : ViewModel() {
    var telefono by mutableStateOf("")
    var codigo by mutableStateOf("")
    var mensajeError by mutableStateOf<String?>(null)
        private set
    var cargando by mutableStateOf(false)
        private set
    var estaAutenticado by mutableStateOf(AuthTokenStore.cargar() != null)
        private set
    private var challengeId by mutableStateOf<String?>(null)

    val esperandoCodigo get() = challengeId != null
    val puedeSolicitarCodigo get() = telefono.digitos().length >= 10 && !cargando
    val puedeVerificar get() = codigo.length == 6 && !cargando

    suspend fun solicitarCodigo() {
        if (!puedeSolicitarCodigo) return
        ejecutar {
            challengeId = AuthService.solicitarCodigo(telefonoParaEnvio(telefono)).challengeId
            codigo = ""
        }
    }

    suspend fun verificarCodigo() {
        val id = challengeId
        if (!puedeVerificar || id == null) return
        ejecutar {
            val respuesta = AuthService.verificarCodigo(id, codigo)
            enDisco { AuthTokenStore.guardar(respuesta.token) }
            estaAutenticado = true
            codigo = ""
        }
    }

    fun cambiarNumero() {
        challengeId = null
        codigo = ""
        mensajeError = null
    }

    suspend fun cerrarSesion() {
        AuthTokenStore.cargar()?.let { token -> intentar { AuthService.cerrarSesion(token) } }
        limpiar()
    }

    /** RNF-01: la API respondió 401; se limpia el estado local porque el servidor ya rechazó el token. */
    fun sesionExpiro() {
        limpiar()
        mensajeError = "La sesión expiró. Vuelve a iniciar sesión."
    }

    private fun limpiar() {
        AuthTokenStore.eliminar()
        FichasEmergenciaGuardadas.eliminarTodas()
        estaAutenticado = false
        cambiarNumero()
    }

    private suspend fun ejecutar(operacion: suspend () -> Unit) {
        cargando = true
        mensajeError = null
        try {
            intentar { operacion() }.onFailure { mensajeError = it.mensaje }
        } finally {
            cargando = false
        }
    }

    companion object {
        fun telefonoParaEnvio(telefono: String): String {
            val digitos = telefono.digitos()
            return if (!telefono.startsWith("+") && digitos.length == 10) "+52$digitos" else telefono
        }
    }
}
