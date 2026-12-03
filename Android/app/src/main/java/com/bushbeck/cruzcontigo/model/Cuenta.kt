package com.bushbeck.cruzcontigo.model

import kotlinx.serialization.Serializable

@Serializable
data class SolicitudCodigo(val phoneNumber: String)

@Serializable
data class RespuestaSolicitud(val challengeId: String)

@Serializable
data class VerificacionCodigo(val challengeId: String, val code: String)

@Serializable
data class RespuestaAuth(val token: String)

@Serializable
data class RolPreferido(val rolPreferido: String)
