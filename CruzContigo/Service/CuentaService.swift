import Foundation

struct CuentaService {
    func descargarDatos() async throws -> Data {
        try await cliente().getData("cuenta/datos")
    }

    func eliminarCuenta() async throws {
        try await cliente().delete("cuenta")
    }

    private func cliente() throws -> APIClient {
        guard let url = AppConfig.apiBaseURL else {
            throw APIError.servidor("Configura CRUZ_API_URL para conectar con la API.")
        }
        guard let token = AuthTokenStore.shared.cargar() else {
            throw APIError.servidor("Inicia sesión para continuar.")
        }
        return APIClient(baseURL: url, token: token)
    }
}
