import Foundation
import Observation
import UserNotifications
import BackgroundTasks

struct AvisosRedService {
    func listar(pasiva: Bool = true) async throws -> [AvisoRed] {
        guard let url = AppConfig.apiBaseURL else {
            throw APIError.servidor("Configura CRUZ_API_URL para conectar con la API.")
        }
        guard let token = AuthTokenStore.shared.cargar() else {
            throw APIError.servidor("Inicia sesión para consultar los avisos de tu red.")
        }
        return try await APIClient(baseURL: url, token: token, pasiva: pasiva).get("avisos")
    }
}

@Observable
final class AvisosRed {
    static let compartidos = AvisosRed()
    static let tareaSegundoPlano = "com.bushbeck.CruzContigo.avisos"
    private static let claveNotificados = "avisosRedNotificados"
    private static let maximoRecordados = 300

    private(set) var avisos: [AvisoRed] = []

    private let servicio: AvisosRedService
    private let defaults: UserDefaults
    private let center = UNUserNotificationCenter.current()

    init(servicio: AvisosRedService = AvisosRedService(), defaults: UserDefaults = .standard) {
        self.servicio = servicio
        self.defaults = defaults
    }

    func actualizar() async {
        guard AppConfig.apiBaseURL != nil, AuthTokenStore.shared.cargar() != nil else { return }
        guard let recibidos = try? await servicio.listar() else { return }
        avisos = recibidos
        await notificarNuevos(recibidos)
    }

    func nuevos(en recibidos: [AvisoRed]) -> [AvisoRed] {
        let notificados = Set(defaults.stringArray(forKey: Self.claveNotificados) ?? [])
        return recibidos.filter { !notificados.contains($0.id) }
    }

    func marcarNotificados(_ lista: [AvisoRed]) {
        let anteriores = defaults.stringArray(forKey: Self.claveNotificados) ?? []
        let todos = anteriores + lista.map(\.id).filter { !anteriores.contains($0) }
        defaults.set(Array(todos.suffix(Self.maximoRecordados)), forKey: Self.claveNotificados)
    }

    private func notificarNuevos(_ recibidos: [AvisoRed]) async {
        let lista = nuevos(en: recibidos)
        guard !lista.isEmpty else { return }
        marcarNotificados(lista)
        guard (try? await center.requestAuthorization(options: [.alert, .badge, .sound])) == true else { return }
        for aviso in lista {
            let content = UNMutableNotificationContent()
            content.title = aviso.titulo
            content.body = aviso.mensaje
            content.sound = .default
            content.interruptionLevel = .timeSensitive
            content.userInfo = ["familiarID": aviso.familiarID.uuidString]
            try? await center.add(UNNotificationRequest(identifier: "aviso-\(aviso.id)", content: content, trigger: nil))
        }
    }

    static func programarRevision() {
        let solicitud = BGAppRefreshTaskRequest(identifier: tareaSegundoPlano)
        solicitud.earliestBeginDate = Date(timeIntervalSinceNow: 15 * 60)
        try? BGTaskScheduler.shared.submit(solicitud)
    }

    func revisarEnSegundoPlano() async {
        Self.programarRevision()
        await actualizar()
    }
}
