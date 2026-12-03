package com.bushbeck.cruzcontigo.ui.componentes

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.ContactsContract.CommonDataKinds.Phone
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.ActivityResult
import androidx.activity.result.contract.ActivityResultContract
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import com.bushbeck.cruzcontigo.service.Bloqueo
import com.bushbeck.cruzcontigo.service.NotificationHandler

data class ContactoElegido(val nombre: String, val telefono: String)

/** Abre otra pantalla del sistema sin que la app se bloquee mientras la persona elige. */
@Composable
fun <I, O> rememberSelector(contrato: ActivityResultContract<I, O>, recibir: (O) -> Unit): (I) -> Unit {
    val contexto = LocalContext.current
    val actual by rememberUpdatedState(recibir)
    val lanzador = rememberLauncherForActivityResult(contrato) {
        Bloqueo.alCerrarSelector()
        actual(it)
    }
    return { entrada ->
        Bloqueo.alAbrirSelector()
        try {
            lanzador.launch(entrada)
        } catch (_: android.content.ActivityNotFoundException) {
            Bloqueo.alCerrarSelector()
            Toast.makeText(contexto, "Este dispositivo no tiene una app para hacerlo.", Toast.LENGTH_LONG).show()
        }
    }
}

/**
 * Elige un teléfono de los contactos. Android da acceso solo a ese dato, así que la app no
 * pide permiso para leer la agenda (y por eso tampoco recibe el cumpleaños).
 */
@Composable
fun rememberSelectorContacto(recibir: (ContactoElegido) -> Unit): () -> Unit {
    val contexto = LocalContext.current
    val abrir = rememberSelector(ActivityResultContracts.StartActivityForResult()) { resultado: ActivityResult ->
        val uri = resultado.data?.data
        if (resultado.resultCode == Activity.RESULT_OK && uri != null) leerContacto(contexto, uri)?.let(recibir)
    }
    return { abrir(Intent(Intent.ACTION_PICK, Phone.CONTENT_URI)) }
}

private fun leerContacto(contexto: Context, uri: Uri): ContactoElegido? = runCatching {
    contexto.contentResolver.query(uri, arrayOf(Phone.DISPLAY_NAME, Phone.NUMBER), null, null, null)?.use {
        if (it.moveToFirst()) ContactoElegido(it.getString(0).orEmpty(), it.getString(1).orEmpty()) else null
    }
}.getOrNull()

/** Pide permiso para mostrar avisos (Android 13+). Los avisos son opcionales. */
@Composable
fun rememberPermisoAvisos(): () -> Unit {
    val pedir = rememberSelector(ActivityResultContracts.RequestPermission()) { }
    return { if (NotificationHandler.necesitaPermiso) pedir(Manifest.permission.POST_NOTIFICATIONS) }
}

@Composable
fun rememberPermisoMicrofono(recibir: (Boolean) -> Unit): () -> Unit {
    val contexto = LocalContext.current
    val permiso = Manifest.permission.RECORD_AUDIO
    val pedir = rememberSelector(ActivityResultContracts.RequestPermission(), recibir)
    return {
        if (ContextCompat.checkSelfPermission(contexto, permiso) == PackageManager.PERMISSION_GRANTED) recibir(true)
        else pedir(permiso)
    }
}
