import Foundation

/// Cliente de `/frida` en la API: interpreta mensajes con el modelo servido por Ollama en la PC.
/// Si la API no tiene modelo configurado, no responde a tiempo o devuelve algo inválido,
/// lanza un error y `FridaDiario` usa el modelo del iPhone.
enum FridaServidor {
    struct Orientacion: Decodable {
        let categoria: String
        let detalle: String
        let tono: String
        let tema: String
        let enfoque: String
    }

    struct Interpretacion: Decodable {
        let intencion: String
        let periodo: String
        let pendientes: Bool
        let accion: String
        let familiar: String?
        let orientacion: Orientacion
    }

    nonisolated private struct PedidoInterpretacion: Encodable {
        let ultimoMensaje: String
        let detallesCubiertos: [String]
        let respuestasRecientes: [String]
        let relatoPrevio: String?
    }

    nonisolated private struct PedidoResumen: Encodable {
        let turnos: [String]
    }

    nonisolated struct Turno: Encodable {
        let deFrida: Bool
        let texto: String
    }

    nonisolated private struct PedidoRedaccion: Encodable {
        let ultimoMensaje: String
        let historial: [Turno]
        let tono: String
        let enfoque: String
        let pregunta: String?
        let respuestaGuia: String
        let recibeCuidados: Bool
    }

    private struct Redaccion: Decodable {
        let respuesta: String
    }

    private struct Seleccion: Decodable {
        let seleccion: [Int]
    }

    enum Falla: Error {
        case sinConfiguracion
        case enPausa
    }

    /// Tras una falla de red, no se vuelve a intentar durante este tiempo para no hacer esperar cada mensaje.
    static let pausaTrasFalla: TimeInterval = 60
    static var fallaReciente: Date?
    static var protocolosAdicionales: [AnyClass] = []

    private static func cliente(espera: TimeInterval) throws -> APIClient {
        guard let base = AppConfig.apiBaseURL, AuthTokenStore.shared.cargar() != nil else {
            throw Falla.sinConfiguracion
        }
        if let fallaReciente, Date.now.timeIntervalSince(fallaReciente) < pausaTrasFalla {
            throw Falla.enPausa
        }
        let configuracion = URLSessionConfiguration.ephemeral
        configuracion.timeoutIntervalForRequest = espera
        configuracion.timeoutIntervalForResource = espera
        configuracion.protocolClasses = protocolosAdicionales + (configuracion.protocolClasses ?? [])
        return APIClient(baseURL: base, session: URLSession(configuration: configuracion))
    }

    private static func registrar<T>(_ operacion: () async throws -> T) async throws -> T {
        do {
            let resultado = try await operacion()
            fallaReciente = nil
            return resultado
        } catch APIError.red(let error) {
            // Solo una falla de red (PC apagada, Wi-Fi caído, tiempo agotado) pausa los intentos.
            fallaReciente = .now
            throw APIError.red(error)
        }
    }

    static func interpretar(
        ultimoMensaje: String, detallesCubiertos: [String], respuestasRecientes: [String], relatoPrevio: String?
    ) async throws -> Interpretacion {
        let api = try cliente(espera: 6)
        return try await registrar {
            try await api.post("frida/interpretar", cuerpo: PedidoInterpretacion(
                ultimoMensaje: ultimoMensaje, detallesCubiertos: detallesCubiertos,
                respuestasRecientes: respuestasRecientes, relatoPrevio: relatoPrevio
            ))
        }
    }

    static func seleccionarResumen(_ turnos: [String]) async throws -> [Int] {
        let api = try cliente(espera: 8)
        let respuesta: Seleccion = try await registrar {
            try await api.post("frida/resumen", cuerpo: PedidoResumen(turnos: turnos))
        }
        return respuesta.seleccion
    }

    /// Redacta la respuesta de escucha con la personalidad de Frida. `respuestaGuia` es la frase
    /// que la app diría sin el modelo; el servidor la usa como guía y la app la conserva como respaldo.
    static func redactar(
        ultimoMensaje: String, historial: [Turno], sugerencia: SugerenciaNotaFrida,
        pregunta: SugerenciaNotaFrida.Detalle?, respuestaGuia: String, recibeCuidados: Bool
    ) async throws -> String {
        let api = try cliente(espera: 7)
        let respuesta: Redaccion = try await registrar {
            try await api.post("frida/redactar", cuerpo: PedidoRedaccion(
                ultimoMensaje: ultimoMensaje, historial: Array(historial.suffix(8)),
                tono: sugerencia.tono.rawValue, enfoque: sugerencia.enfoque.rawValue,
                pregunta: pregunta?.pregunta, respuestaGuia: respuestaGuia, recibeCuidados: recibeCuidados
            ))
        }
        let texto = respuesta.respuesta.trimmingCharacters(in: .whitespacesAndNewlines)
        guard !texto.isEmpty else { throw APIError.respuestaInvalida }
        return texto
    }
}
