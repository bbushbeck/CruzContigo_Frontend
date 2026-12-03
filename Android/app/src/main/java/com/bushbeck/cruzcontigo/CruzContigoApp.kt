package com.bushbeck.cruzcontigo

import android.app.Application
import android.content.Context
import com.bushbeck.cruzcontigo.service.ArchivosTemporales
import com.bushbeck.cruzcontigo.service.FridaDiario
import com.bushbeck.cruzcontigo.service.GeminiNanoFrida
import com.bushbeck.cruzcontigo.service.NotificationHandler

class CruzContigoApp : Application() {
    override fun onCreate() {
        super.onCreate()
        contexto = applicationContext
        NotificationHandler.crearCanal()
        FridaDiario.modelo = GeminiNanoFrida
        ArchivosTemporales.limpiar()
    }

    companion object {
        /** Contexto de la aplicación (no de una pantalla), así que no retiene actividades. */
        lateinit var contexto: Context
            private set
    }
}
