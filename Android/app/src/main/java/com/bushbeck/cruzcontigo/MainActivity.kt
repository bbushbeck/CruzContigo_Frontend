package com.bushbeck.cruzcontigo

import android.content.Intent
import android.os.Build
import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.view.WindowCompat
import androidx.fragment.app.FragmentActivity
import com.bushbeck.cruzcontigo.model.CodigoInvitacion
import com.bushbeck.cruzcontigo.service.Bloqueo
import com.bushbeck.cruzcontigo.ui.pantallas.ContenidoApp
import com.bushbeck.cruzcontigo.ui.tema.Preferencias
import com.bushbeck.cruzcontigo.ui.tema.Tema
import com.bushbeck.cruzcontigo.ui.tema.TemaCruzContigo
import com.bushbeck.cruzcontigo.viewmodel.SolicitudesDeFrida

/** `BiometricPrompt` necesita una `FragmentActivity`. */
class MainActivity : FragmentActivity() {
    /**
     * Código recibido por enlace `cruzcontigo://invitacion/CODIGO` (HU-17). Si aún no hay
     * sesión, se conserva y se muestra al terminar de entrar.
     */
    private var codigoInvitacion by mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        if (savedInstanceState == null) atender(intent)
        setContent {
            TemaCruzContigo {
                val claro = !Tema.colores.oscuro
                val protegida = Preferencias.bloqueoBiometrico
                SideEffect {
                    WindowCompat.getInsetsController(window, window.decorView).apply {
                        isAppearanceLightStatusBars = claro
                        isAppearanceLightNavigationBars = claro
                    }
                    // Con el bloqueo activo, la vista de apps recientes no muestra datos médicos.
                    if (Build.VERSION.SDK_INT >= 33) setRecentsScreenshotEnabled(!protegida)
                }
                ContenidoApp(codigoInvitacion) { codigoInvitacion = null }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        atender(intent)
    }

    override fun onStart() {
        super.onStart()
        Bloqueo.alVolver()
    }

    override fun onStop() {
        super.onStop()
        if (!isChangingConfigurations) Bloqueo.alSalir()
    }

    /** Otras apps pueden enviar estas acciones, por eso ninguna acepta texto libre para Frida. */
    private fun atender(intent: Intent) {
        when (intent.action) {
            Intent.ACTION_VIEW -> intent.dataString?.let(CodigoInvitacion::desdeEnlace)?.let { codigoInvitacion = it }
            "$packageName.FRIDA" -> SolicitudesDeFrida.abrir()
            "$packageName.FRIDA_RECORDATORIOS" -> SolicitudesDeFrida.abrir("¿Qué recordatorios tengo hoy?")
        }
    }
}
