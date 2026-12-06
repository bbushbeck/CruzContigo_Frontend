import Foundation
import UserNotifications

struct NotificationHandler {
    private let center = UNUserNotificationCenter.current()

    /// Componentes de calendario locales para disparar la notificación
    /// a la hora de pared exacta. Al usar UNCalendarNotificationTrigger,
    /// iOS re-calcula el disparo si el usuario cambia de zona horaria
    /// o hay ahorro de energía (RNF-11).
    func componentes(para fecha: Date, en calendar: Calendar = .current) -> DateComponents {
        calendar.dateComponents([.year, .month, .day, .hour, .minute], from: fecha)
    }

    func actualizar(_ recordatorio: Recordatorio, nombre: String) async {
        cancelar(id: recordatorio.id)
        guard !recordatorio.completado, recordatorio.fecha > .now else { return }
        do {
            guard try await center.requestAuthorization(options: [.alert, .badge, .sound]) else { return }
            try await agendar(
                id: recordatorio.id.uuidString,
                titulo: "CruzContigo",
                cuerpo: "\(nombre): \(recordatorio.titulo)",
                en: recordatorio.fecha
            )
        } catch {
            // La notificación local es opcional. El recordatorio ya está guardado en la API.
            return
        }
    }

    func cancelar(id: UUID) {
        center.removePendingNotificationRequests(withIdentifiers: [id.uuidString])
    }

    func actualizar(cita: Cita, nombre: String) async {
        let identificador = "cita-\(cita.id.uuidString)"
        center.removePendingNotificationRequests(withIdentifiers: [identificador])
        let aviso = cita.fechaHora.addingTimeInterval(-24 * 3600)
        guard aviso > .now else { return }
        do {
            guard try await center.requestAuthorization(options: [.alert, .badge, .sound]) else { return }
            try await agendar(
                id: identificador,
                titulo: "Cita médica mañana",
                cuerpo: "\(nombre): \(cita.especialista)\(cita.lugar.map { " en \($0)" } ?? "")",
                en: aviso
            )
        } catch {
            // La notificación local es opcional. La cita ya está guardada en la API.
            return
        }
    }

    private func agendar(id: String, titulo: String, cuerpo: String, en fecha: Date) async throws {
        let content = UNMutableNotificationContent()
        content.title = titulo
        content.body = cuerpo
        content.sound = .default
        // Las notificaciones locales se entregan aunque el dispositivo
        // esté en ahorro de energía; timeSensitive las hace visibles en enfoque.
        content.interruptionLevel = .timeSensitive
        let trigger = UNCalendarNotificationTrigger(
            dateMatching: componentes(para: fecha),
            repeats: false
        )
        try await center.add(UNNotificationRequest(
            identifier: id, content: content, trigger: trigger
        ))
    }
}
