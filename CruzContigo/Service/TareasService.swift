import Foundation

private struct CambioEstadoTarea: Encodable {
    let estado: EstadoTarea
}

struct TareasService {
    func listar(familiarID: UUID) async throws -> ListaTareas {
        try await cliente().get(ruta(familiarID))
    }

    func guardar(_ datos: DatosTarea, familiarID: UUID, id: UUID?) async throws -> Tarea {
        let api = try cliente()
        if let id {
            return try await api.put("\(ruta(familiarID))/\(id.uuidString)", cuerpo: datos)
        }
        return try await api.post(ruta(familiarID), cuerpo: datos)
    }

    func cambiarEstado(_ estado: EstadoTarea, tareaID: UUID, familiarID: UUID) async throws -> Tarea {
        try await cliente().put("\(ruta(familiarID))/\(tareaID.uuidString)/estado", cuerpo: CambioEstadoTarea(estado: estado))
    }

    func eliminar(tareaID: UUID, familiarID: UUID) async throws {
        try await cliente().delete("\(ruta(familiarID))/\(tareaID.uuidString)")
    }

    private func ruta(_ familiarID: UUID) -> String {
        "familiares/\(familiarID.uuidString)/tareas"
    }

    private func cliente() throws -> APIClient {
        guard let url = AppConfig.apiBaseURL else {
            throw APIError.servidor("Configura CRUZ_API_URL para conectar con la API.")
        }
        guard let token = AuthTokenStore.shared.cargar() else {
            throw APIError.servidor("Inicia sesión para consultar las tareas.")
        }
        return APIClient(baseURL: url, token: token)
    }
}
