package com.bushbeck.cruzcontigo.service

import android.content.Context
import android.net.Uri
import androidx.core.content.FileProvider
import com.bushbeck.cruzcontigo.CruzContigoApp
import java.io.File

/** Archivos sin cifrar que otra app necesita leer. Se borran al abrir la app y al salir de la cuenta. */
object ArchivosTemporales {
    private val cache get() = CruzContigoApp.contexto.cacheDir
    private val carpetas = listOf("camara", "compartidos")

    fun nuevo(carpeta: String, nombre: String): File {
        val directorio = File(cache, carpeta).apply { mkdirs() }
        return File(directorio, nombre)
    }

    fun uri(contexto: Context, archivo: File): Uri =
        FileProvider.getUriForFile(contexto, "${contexto.packageName}.archivos", archivo)

    /** La foto de una receta ya se guardó cifrada; no se deja la original. */
    fun limpiarCamara() {
        File(cache, "camara").deleteRecursively()
    }

    fun limpiar() = carpetas.forEach { File(cache, it).deleteRecursively() }
}
