package com.bushbeck.cruzcontigo.service

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import androidx.core.content.edit
import com.bushbeck.cruzcontigo.CruzContigoApp
import com.bushbeck.cruzcontigo.model.json
import java.io.File
import java.io.IOException
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import kotlinx.serialization.KSerializer

interface Cifrador {
    fun cifrar(datos: ByteArray): ByteArray
    fun descifrar(datos: ByteArray): ByteArray
}

/** AES-GCM con una llave que nunca sale del Android Keystore. */
object CifradorKeystore : Cifrador {
    private const val alias = "CruzContigo.datos"
    private const val transformacion = "AES/GCM/NoPadding"
    private const val largoIV = 12

    @Synchronized
    private fun llave(): SecretKey {
        val keystore = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (keystore.getKey(alias, null) as? SecretKey)?.let { return it }
        val usos = KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
        return KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore").run {
            init(
                KeyGenParameterSpec.Builder(alias, usos)
                    .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                    .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                    .setKeySize(256)
                    .build(),
            )
            generateKey()
        }
    }

    override fun cifrar(datos: ByteArray): ByteArray {
        val cipher = Cipher.getInstance(transformacion).apply { init(Cipher.ENCRYPT_MODE, llave()) }
        return cipher.iv + cipher.doFinal(datos)
    }

    override fun descifrar(datos: ByteArray): ByteArray {
        if (datos.size <= largoIV) throw IOException("Archivo dañado")
        val cipher = Cipher.getInstance(transformacion)
        cipher.init(Cipher.DECRYPT_MODE, llave(), GCMParameterSpec(128, datos, 0, largoIV))
        return cipher.doFinal(datos, largoIV, datos.size - largoIV)
    }
}

/** Carpeta privada de la app. Las pruebas la reemplazan por una temporal y sin Keystore. */
object Almacen {
    var carpeta: () -> File = { CruzContigoApp.contexto.filesDir }
    var cifrador: Cifrador = CifradorKeystore

    fun leer(ruta: String): ByteArray? {
        val archivo = File(carpeta(), ruta)
        return if (archivo.exists()) cifrador.descifrar(archivo.readBytes()) else null
    }

    /** Escribe en un archivo temporal y lo renombra, para no dejar datos a medias. */
    fun escribir(ruta: String, datos: ByteArray) {
        val archivo = File(carpeta(), ruta)
        archivo.parentFile?.mkdirs()
        val temporal = File(archivo.path + ".tmp")
        temporal.writeBytes(cifrador.cifrar(datos))
        if (!temporal.renameTo(archivo)) throw IOException("No se pudo guardar el archivo")
    }

    fun borrar(ruta: String) {
        File(carpeta(), ruta).delete()
    }
}

class LocalJSONStore<T>(private val archivo: String, private val serializador: KSerializer<T>) {
    fun cargar(): T? = Almacen.leer(archivo)?.let { json.decodeFromString(serializador, it.decodeToString()) }

    fun guardar(valor: T) =
        Almacen.escribir(archivo, json.encodeToString(serializador, valor).encodeToByteArray())
}

/** Token de sesión cifrado. Equivale al Keychain de iOS. */
object AuthTokenStore {
    private const val clave = "token"
    private val prefs get() = CruzContigoApp.contexto.getSharedPreferences("auth", Context.MODE_PRIVATE)

    fun guardar(token: String) {
        val cifrado = CifradorKeystore.cifrar(token.encodeToByteArray())
        prefs.edit(commit = true) { putString(clave, Base64.encodeToString(cifrado, Base64.NO_WRAP)) }
    }

    fun cargar(): String? {
        val texto = prefs.getString(clave, null) ?: return null
        // Si la llave del Keystore cambió (por ejemplo, tras restaurar el teléfono), hay que volver a entrar.
        return runCatching {
            CifradorKeystore.descifrar(Base64.decode(texto, Base64.NO_WRAP)).decodeToString()
        }.getOrNull()
    }

    fun eliminar() = prefs.edit(commit = true) { remove(clave) }
}
