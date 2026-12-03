package com.bushbeck.cruzcontigo.viewmodel

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import com.bushbeck.cruzcontigo.model.Familiar
import com.bushbeck.cruzcontigo.service.FamiliarRepository
import com.bushbeck.cruzcontigo.service.intentar
import com.bushbeck.cruzcontigo.service.mensaje
import java.util.UUID

class FamiliaresStore : ViewModel() {
    var familiares by mutableStateOf<List<Familiar>>(emptyList())
        private set
    var estado by mutableStateOf<Estado>(Estado.Inicial)
        private set

    fun buscar(id: UUID?): Familiar? = familiares.firstOrNull { it.id == id }

    /** La persona elegida en Inicio o, si ya no está, la primera. */
    fun seleccionada(id: String): Familiar? =
        familiares.firstOrNull { it.id.toString() == id } ?: familiares.firstOrNull()

    suspend fun cargar() {
        estado = Estado.Cargando
        intentar { FamiliarRepository.listar() }
            .onSuccess {
                familiares = it.sortedBy(Familiar::fechaRegistro)
                estado = Estado.Listo
            }
            .onFailure { estado = Estado.Error(it.mensaje) }
    }

    /** Devuelve la persona guardada o el error. */
    suspend fun agregar(familiar: Familiar): Result<Familiar> = intentar {
        FamiliarRepository.crear(familiar).also {
            familiares = familiares + it
            estado = Estado.Listo
        }
    }

    /** Devuelve `null` si se guardó; si no, el mensaje de error. */
    suspend fun actualizar(familiar: Familiar): String? = intentar {
        val actualizado = FamiliarRepository.actualizar(familiar)
        familiares = familiares.map { if (it.id == familiar.id) actualizado else it }
    }.exceptionOrNull()?.mensaje

    suspend fun eliminar(familiar: Familiar): String? = intentar {
        FamiliarRepository.eliminar(familiar.id)
        familiares = familiares.filter { it.id != familiar.id }
    }.exceptionOrNull()?.mensaje

    /** Al salir de la cuenta no se conservan los datos en memoria. */
    fun vaciar() {
        familiares = emptyList()
        estado = Estado.Inicial
    }
}
