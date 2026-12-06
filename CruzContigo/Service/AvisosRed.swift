import Foundation
import Observation
import UserNotifications

struct AvisosRedService {
    func listar() async throws -> [AvisoRed] {
        guard let url = AppConfig.apiBaseURL else {
            throw APIError.servidor("Configura CRUZ_API_URL para conectar con la API.")
        }
        return try await APIClient(baseURL: url, pasiva: true).get("avisos")
    }
}

@Observable
final class AvisosRed {
    static let compartidos = AvisosRed()
    private static let claveNotificados = "avisosRedNotificados"

    private(set) var avisos: [AvisoRed] = []

    private let servicio: AvisosRedService
    private let defaults: UserDefaults

    init(servicio: AvisosRedService = AvisosRedService(), defaults: UserDefaults = .standard) {
        self.servicio = servicio
        self.defaults = defaults
    }

    func actualizar() async {
        guard AppConfig.apiBaseURL != nil, AuthTokenStore.shared.cargar() != nil else { return }
        guard let recibidos = try? await servicio.listar() else { return }
        avisos = recibidos
        await notificar(nuevos(en: recibidos))
    }

    func nuevos(en recibidos: [AvisoRed]) -> [AvisoRed] {
        let notificados = Set(defaults.stringArray(forKey: Self.claveNotificados) ?? [])
        return recibidos.filter { !notificados.contains($0.id) }
    }

    func marcarNotificados(_ lista: [AvisoRed]) {
        let anteriores = defaults.stringArray(forKey: Self.claveNotificados) ?? []
        let todos = anteriores + lista.map(\.id).filter { !anteriores.contains($0) }
        defaults.set(Array(todos.suffix(300)), forKey: Self.claveNotificados)
    }

    private func notificar(_ lista: [AvisoRed]) async {
        guard !lista.isEmpty else { return }
        marcarNotificados(lista)
        let center = UNUserNotificationCenter.current()
        guard (try? await center.requestAuthorization(options: [.alert, .badge, .sound])) == true else { return }
        for aviso in lista {
            let content = UNMutableNotificationContent()
            content.title = aviso.titulo
            content.body = aviso.mensaje
            content.sound = .default
            try? await center.add(UNNotificationRequest(identifier: "aviso-\(aviso.id)", content: content, trigger: nil))
        }
    }
}

final class PresentadorNotificaciones: NSObject, UNUserNotificationCenterDelegate {
    static let compartido = PresentadorNotificaciones()

    nonisolated func userNotificationCenter(
        _ center: UNUserNotificationCenter,
        willPresent notification: UNNotification
    ) async -> UNNotificationPresentationOptions {
        [.banner, .list, .sound]
    }
}
