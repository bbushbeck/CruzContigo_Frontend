package com.bushbeck.cruzcontigo.model

import java.time.Instant
import java.time.ZoneId
import java.util.UUID

object ResumenRecordatoriosFrida {
    fun filtrar(
        recordatorios: List<Recordatorio>,
        periodo: ConsultaFrida.Periodo,
        pendientes: Boolean = false,
        familiarID: UUID? = null,
        ahora: Instant = Instant.now(),
        zona: ZoneId = ZoneId.systemDefault(),
    ): List<Recordatorio> {
        val hoy = ahora.atZone(zona).toLocalDate()
        val dia = when (periodo) {
            ConsultaFrida.Periodo.hoy -> hoy
            ConsultaFrida.Periodo.manana -> hoy.plusDays(1)
            ConsultaFrida.Periodo.todos, ConsultaFrida.Periodo.proximos -> null
        }
        val proximos = periodo == ConsultaFrida.Periodo.proximos
        return recordatorios.filter {
            when {
                familiarID != null && it.familiarID != familiarID -> false
                (pendientes || proximos) && it.completado -> false
                dia != null -> it.fecha.atZone(zona).toLocalDate() == dia
                else -> !proximos || it.fecha >= ahora
            }
        }
    }
}
