import Foundation
import CoreLocation
import UIKit

private struct SinCuerpo: Encodable {}

struct AlertasAyudaService {
    func enviar(_ datos: DatosAlerta, familiarID: UUID) async throws -> AlertaEnviada {
        let tarea = UIApplication.shared.beginBackgroundTask(withName: "alertaAyuda")
        defer { UIApplication.shared.endBackgroundTask(tarea) }
        return try await cliente().post(ruta(familiarID), cuerpo: datos)
    }

    func listar(familiarID: UUID) async throws -> [AlertaAyuda] {
        try await cliente().get(ruta(familiarID))
    }

    func atender(alertaID: UUID, familiarID: UUID) async throws -> AlertaAyuda {
        try await cliente().put("\(ruta(familiarID))/\(alertaID.uuidString)/atender", cuerpo: SinCuerpo())
    }

    func ruta(_ familiarID: UUID) -> String {
        "familiares/\(familiarID.uuidString)/alertas"
    }

    func cliente() throws -> APIClient {
        guard let url = AppConfig.apiBaseURL else {
            throw APIError.servidor("Configura CRUZ_API_URL para conectar con la API.")
        }
        guard let token = AuthTokenStore.shared.cargar() else {
            throw APIError.servidor("Inicia sesión para avisar a tu red.")
        }
        return APIClient(baseURL: url, token: token)
    }
}

enum UbicacionActual {
    static func obtener(limite: Duration = .seconds(6)) async -> UbicacionAlerta? {
        let sesion = CLServiceSession(authorization: .whenInUse)
        defer { sesion.invalidate() }
        return await withTaskGroup(of: UbicacionAlerta?.self) { grupo in
            grupo.addTask {
                do {
                    for try await actualizacion in CLLocationUpdate.liveUpdates() {
                        if let ubicacion = actualizacion.location {
                            return UbicacionAlerta(
                                latitud: ubicacion.coordinate.latitude,
                                longitud: ubicacion.coordinate.longitude,
                                precision: Int(ubicacion.horizontalAccuracy.rounded())
                            )
                        }
                        if actualizacion.authorizationDenied || actualizacion.authorizationDeniedGlobally
                            || actualizacion.authorizationRestricted {
                            return nil
                        }
                    }
                } catch {
                    return nil
                }
                return nil
            }
            grupo.addTask {
                try? await Task.sleep(for: limite)
                return nil
            }
            let primero = await grupo.next() ?? nil
            grupo.cancelAll()
            return primero
        }
    }

    static func solicitarPermiso() async {
        _ = await obtener(limite: .seconds(15))
    }
}
