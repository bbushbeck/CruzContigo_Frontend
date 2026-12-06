import Foundation

struct CuentaService: ServicioSesiones {
    func descargarDatos() async throws -> Data {
        try await cliente().getData("cuenta/datos")
    }

    func eliminarCuenta() async throws {
        try await cliente().delete("cuenta")
    }

    func sesiones() async throws -> [SesionActiva] {
        try await cliente().get("cuenta/sesiones")
    }

    func cerrarSesion(_ id: UUID) async throws {
        try await cliente().delete("cuenta/sesiones/\(id.uuidString.lowercased())")
    }

    func cerrarLasDemas() async throws {
        try await cliente().delete("cuenta/sesiones")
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
