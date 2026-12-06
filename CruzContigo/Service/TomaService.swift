import Foundation

// HU-18: registra tomas y consulta el historial de adherencia de un medicamento.
struct TomaService {
    func hoy(familiarID: UUID, medicamentoID: UUID, pasiva: Bool = false) async throws -> [TomaDelDia] {
        var api = try cliente()
        api.pasiva = pasiva
        return try await api.get(ruta(familiarID: familiarID, medicamentoID: medicamentoID) + "/hoy")
    }

    func historial(familiarID: UUID, medicamentoID: UUID, pasiva: Bool = false) async throws -> [Toma] {
        var api = try cliente()
        api.pasiva = pasiva
        return try await api.get(ruta(familiarID: familiarID, medicamentoID: medicamentoID))
    }

    func registrar(familiarID: UUID, medicamentoID: UUID, datos: DatosToma) async throws -> Toma {
        try await cliente().post(ruta(familiarID: familiarID, medicamentoID: medicamentoID), cuerpo: datos)
    }

    private func ruta(familiarID: UUID, medicamentoID: UUID) -> String {
        "familiares/\(familiarID.uuidString)/medicamentos/\(medicamentoID.uuidString)/tomas"
    }

    private func cliente() throws -> APIClient {
        guard let url = AppConfig.apiBaseURL else {
            throw APIError.servidor("Configura CRUZ_API_URL para conectar con la API.")
        }
        guard let token = AuthTokenStore.shared.cargar() else {
            throw APIError.servidor("Inicia sesión para registrar tomas.")
        }
        return APIClient(baseURL: url, token: token)
    }
}
