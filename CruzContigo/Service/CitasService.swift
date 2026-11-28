import Foundation

struct CitasService {
    func listar(familiarID: UUID) async throws -> [Cita] {
        try await cliente().get("familiares/\(familiarID.uuidString)/citas")
    }

    func guardar(_ datos: DatosCita, familiarID: UUID, id: UUID?) async throws -> Cita {
        let api = try cliente()
        if let id {
            return try await api.put("familiares/\(familiarID.uuidString)/citas/\(id.uuidString)", cuerpo: datos)
        }
        return try await api.post("familiares/\(familiarID.uuidString)/citas", cuerpo: datos)
    }

    private func cliente() throws -> APIClient {
        guard let url = AppConfig.apiBaseURL else {
            throw APIError.servidor("Configura CRUZ_API_URL para conectar con la API.")
        }
        guard let token = AuthTokenStore.shared.cargar() else {
            throw APIError.servidor("Inicia sesión para consultar las citas.")
        }
        return APIClient(baseURL: url, token: token)
    }
}
