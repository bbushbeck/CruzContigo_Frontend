import Foundation
import UIKit

struct AlertasAyudaService {
    func enviar(_ canal: CanalAlerta, familiarID: UUID) async throws -> AlertaEnviada {
        let tarea = UIApplication.shared.beginBackgroundTask(withName: "alertaAyuda", expirationHandler: nil)
        defer { UIApplication.shared.endBackgroundTask(tarea) }
        return try await cliente().post(ruta(familiarID), cuerpo: DatosAlerta(canal: canal))
    }

    private func ruta(_ familiarID: UUID) -> String {
        "familiares/\(familiarID.uuidString)/alertas"
    }

    private func cliente() throws -> APIClient {
        guard let url = AppConfig.apiBaseURL else {
            throw APIError.servidor("Configura CRUZ_API_URL para conectar con la API.")
        }
        guard let token = AuthTokenStore.shared.cargar() else {
            throw APIError.servidor("Inicia sesión para avisar a tu red.")
        }
        return APIClient(baseURL: url, token: token)
    }
}
