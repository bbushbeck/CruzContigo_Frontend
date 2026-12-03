package com.bushbeck.cruzcontigo.service

import android.content.Context
import android.os.SystemClock
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricManager.Authenticators.BIOMETRIC_WEAK
import androidx.biometric.BiometricManager.Authenticators.DEVICE_CREDENTIAL
import androidx.biometric.BiometricPrompt
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import kotlin.coroutines.resume
import kotlinx.coroutines.suspendCancellableCoroutine

object Biometria {
    private const val metodos = BIOMETRIC_WEAK or DEVICE_CREDENTIAL

    fun disponible(contexto: Context): Boolean =
        BiometricManager.from(contexto).canAuthenticate(metodos) == BiometricManager.BIOMETRIC_SUCCESS

    /** Ofrece el PIN o patrón del teléfono como respaldo si no hay biometría. */
    suspend fun autenticar(actividad: FragmentActivity): Boolean = suspendCancellableCoroutine { continuacion ->
        val ejecutor = ContextCompat.getMainExecutor(actividad)
        val aviso = BiometricPrompt(actividad, ejecutor, object : BiometricPrompt.AuthenticationCallback() {
            override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                if (continuacion.isActive) continuacion.resume(true)
            }

            override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                if (continuacion.isActive) continuacion.resume(false)
            }
        })
        aviso.authenticate(
            BiometricPrompt.PromptInfo.Builder()
                .setTitle("Desbloquear CruzContigo")
                .setSubtitle("Confirma tu identidad para abrir CruzContigo.")
                .setAllowedAuthenticators(metodos)
                .build(),
        )
        continuacion.invokeOnCancellation { ejecutor.execute { aviso.cancelAuthentication() } }
    }
}

/**
 * RNF-01: la app se bloquea al salir de ella. En Android la cámara y los selectores de fotos,
 * contactos y archivos son otras apps: abrirlos desde aquí no debe bloquear ni borrar el
 * formulario, salvo que la persona tarde más de dos minutos en volver.
 */
object Bloqueo {
    private const val margen = 2 * 60 * 1000L

    var desbloqueado by mutableStateOf(false)
        private set
    private var selectorAbierto = false
    private var salida: Long? = null

    fun desbloquear() {
        desbloqueado = true
    }

    /** Se llama justo antes de abrir una cámara, un selector o un permiso del sistema. */
    fun alAbrirSelector() {
        selectorAbierto = true
    }

    /** Se llama cuando el selector entrega su resultado o se cancela. */
    fun alCerrarSelector() {
        selectorAbierto = false
    }

    fun alSalir() {
        salida = SystemClock.elapsedRealtime()
        if (!selectorAbierto) desbloqueado = false
    }

    fun alVolver() {
        val momento = salida ?: return
        if (SystemClock.elapsedRealtime() - momento > margen) desbloqueado = false
        salida = null
    }
}
