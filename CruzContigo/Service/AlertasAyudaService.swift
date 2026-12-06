import Foundation
import UIKit

struct AlertasAyudaService {
    var clienteConfigurado: APIClient? = nil

    func enviar(_ canal: CanalAlerta, familiarID: UUID, id: UUID) async throws -> AlertaEnviada {
        if clienteConfigurado != nil {
            return try await registrar(canal, familiarID: familiarID, id: id)
        }
        let tarea = UIApplication.shared.beginBackgroundTask(withName: "alertaAyuda", expirationHandler: nil)
        defer { UIApplication.shared.endBackgroundTask(tarea) }
        return try await registrar(canal, familiarID: familiarID, id: id)
    }

    private func registrar(_ canal: CanalAlerta, familiarID: UUID, id: UUID) async throws -> AlertaEnviada {
        let respuesta: AlertaEnviada = try await cliente().post(ruta(familiarID), cuerpo: DatosAlerta(canal: canal, id: id))
        guard respuesta.alerta.id == id, respuesta.alerta.familiarID == familiarID,
              respuesta.alerta.canal == canal, respuesta.alerta.esTuya,
              respuesta.alerta.estadoVerificado, respuesta.disponibles >= 0,
              respuesta.alerta.estado == .enviada || respuesta.alerta.estado == .atendida else {
            throw APIError.respuestaInvalida
        }
        return respuesta
    }

    fileprivate func ruta(_ familiarID: UUID) -> String {
        "familiares/\(familiarID.uuidString)/alertas"
    }

    fileprivate func cliente() throws -> APIClient {
        if let clienteConfigurado { return clienteConfigurado }
        guard let url = AppConfig.apiBaseURL else {
            throw APIError.servidor("Configura CRUZ_API_URL para conectar con la API.")
        }
        guard let token = AuthTokenStore.shared.cargar() else {
            throw APIError.servidor("Inicia sesión para avisar a tu red.")
        }
        return APIClient(baseURL: url, token: token)
    }
}

private struct SinCuerpo: Encodable {}

extension AlertasAyudaService {
    func listar(familiarID: UUID) async throws -> [AlertaAyuda] {
        let lista: [AlertaAyuda] = try await cliente().get(ruta(familiarID))
        guard lista.allSatisfy({ $0.familiarID == familiarID && $0.estadoVerificado }) else {
            throw APIError.respuestaInvalida
        }
        return lista
    }

    func atender(_ alerta: AlertaAyuda) async throws -> AlertaAyuda {
        let actual: AlertaAyuda = try await cliente().put("\(ruta(alerta.familiarID))/\(alerta.id.uuidString)/atender", cuerpo: SinCuerpo())
        guard actual.id == alerta.id, actual.familiarID == alerta.familiarID,
              actual.estado == .atendida, actual.estadoVerificado else {
            throw APIError.respuestaInvalida
        }
        return actual
    }
}
