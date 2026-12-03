package com.bushbeck.cruzcontigo.service

import android.Manifest
import android.annotation.SuppressLint
import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.bushbeck.cruzcontigo.CruzContigoApp
import com.bushbeck.cruzcontigo.MainActivity
import com.bushbeck.cruzcontigo.R
import com.bushbeck.cruzcontigo.model.Cita
import com.bushbeck.cruzcontigo.model.Fecha
import com.bushbeck.cruzcontigo.model.Recordatorio
import java.time.Duration
import java.time.Instant
import java.util.UUID
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer

/**
 * Avisos locales. Android borra las alarmas al reiniciar, así que se guarda una
 * copia cifrada para volver a programarlas.
 */
object NotificationHandler {
    @Serializable
    data class Aviso(val id: String, val titulo: String, val texto: String, val fecha: Fecha)

    private const val canal = "avisos"
    private val store = LocalJSONStore("avisos.json", ListSerializer(Aviso.serializer()))
    private val contexto get() = CruzContigoApp.contexto

    fun crearCanal() {
        val nuevo = NotificationChannel(
            canal, contexto.getString(R.string.canal_avisos), NotificationManager.IMPORTANCE_HIGH,
        )
        // En la pantalla bloqueada no se muestran nombres ni medicamentos.
        nuevo.lockscreenVisibility = NotificationCompat.VISIBILITY_PRIVATE
        contexto.getSystemService(NotificationManager::class.java).createNotificationChannel(nuevo)
    }

    val necesitaPermiso: Boolean
        get() = Build.VERSION.SDK_INT >= 33 && ContextCompat.checkSelfPermission(
            contexto, Manifest.permission.POST_NOTIFICATIONS,
        ) != PackageManager.PERMISSION_GRANTED

    // La notificación local es opcional: el recordatorio o la cita ya están guardados en la API.
    suspend fun actualizar(recordatorio: Recordatorio, nombre: String) = enDisco {
        val aviso = Aviso(recordatorio.id.toString(), "CruzContigo", "$nombre: ${recordatorio.titulo}", recordatorio.fecha)
        runCatching { reemplazar(aviso.id, aviso.takeIf { !recordatorio.completado }) }
        Unit
    }

    /** Las citas avisan un día antes. */
    suspend fun actualizar(cita: Cita, nombre: String) = enDisco {
        val lugar = cita.lugar?.let { " en $it" }.orEmpty()
        val aviso = Aviso(
            "cita-${cita.id}", "Cita médica mañana", "$nombre: ${cita.especialista}$lugar",
            cita.fechaHora - Duration.ofDays(1),
        )
        runCatching { reemplazar(aviso.id, aviso) }
        Unit
    }

    suspend fun cancelar(id: UUID) = enDisco {
        runCatching { reemplazar(id.toString(), null) }
        Unit
    }

    @Synchronized
    private fun reemplazar(id: String, nuevo: Aviso?) {
        alarmas.cancel(intento(id))
        val futuro = nuevo?.takeIf { it.fecha > Instant.now() }
        store.guardar(cargar().filter { it.id != id } + listOfNotNull(futuro))
        futuro?.let(::programar)
    }

    /** Vuelve a programar tras reiniciar; lo que venció con el teléfono apagado se muestra en seguida. */
    @Synchronized
    fun reprogramar() = cargar().forEach(::programar)

    @SuppressLint("MissingPermission") // Se comprueba con `necesitaPermiso`.
    @Synchronized
    fun mostrar(id: String) {
        val avisos = cargar()
        val aviso = avisos.firstOrNull { it.id == id } ?: return
        store.guardar(avisos - aviso)
        if (necesitaPermiso) return
        val abrir = PendingIntent.getActivity(
            contexto, 0, Intent(contexto, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE,
        )
        val notificacion = NotificationCompat.Builder(contexto, canal)
            .setSmallIcon(R.drawable.ic_notificacion)
            .setColor(ContextCompat.getColor(contexto, R.color.rojo_marca))
            .setContentTitle(aviso.titulo)
            .setContentText(aviso.texto)
            .setStyle(NotificationCompat.BigTextStyle().bigText(aviso.texto))
            .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setContentIntent(abrir)
            .setAutoCancel(true)
            .build()
        NotificationManagerCompat.from(contexto).notify(id.hashCode(), notificacion)
    }

    private val alarmas get() = contexto.getSystemService(AlarmManager::class.java)

    private fun cargar(): List<Aviso> = runCatching { store.cargar() }.getOrNull().orEmpty()

    private fun programar(aviso: Aviso) {
        val momento = aviso.fecha.toEpochMilli()
        if (Build.VERSION.SDK_INT < 31 || alarmas.canScheduleExactAlarms()) {
            alarmas.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, momento, intento(aviso.id))
        } else {
            alarmas.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, momento, intento(aviso.id))
        }
    }

    // La acción distingue un aviso de otro; los extras no cuentan para identificar un PendingIntent.
    private fun intento(id: String): PendingIntent = PendingIntent.getBroadcast(
        contexto, 0,
        Intent(contexto, ReceptorAvisos::class.java).setAction(id),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )
}

class ReceptorAvisos : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        intent.action?.let(NotificationHandler::mostrar)
    }
}

class ReceptorReinicio : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == Intent.ACTION_BOOT_COMPLETED || intent.action == Intent.ACTION_MY_PACKAGE_REPLACED) {
            NotificationHandler.reprogramar()
        }
    }
}
