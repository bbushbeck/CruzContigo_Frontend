import Foundation
import UserNotifications

struct RecordatorioToma: Hashable {
    let id: String
    let cuerpo: String
    let hora: Int
    let minuto: Int
    let familiarID: UUID
    let medicamentoID: UUID
}

struct RecordatoriosMedicamentos {
    static let prefijoGeneral = "med-"

    private let center = UNUserNotificationCenter.current()

    static func prefijo(de familiarID: UUID) -> String {
        "\(prefijoGeneral)\(familiarID.uuidString)-"
    }

    static func programados(_ medicamentos: [Medication], familiarID: UUID, nombre: String, hoy: Date = .now) -> [RecordatorioToma] {
        let fechaHoy = MedicationDay.string(from: hoy)
        return medicamentos
            .filter { $0.recipientID == familiarID && $0.status == .active && $0.startDate <= fechaHoy }
            .flatMap { medicamento in
                medicamento.horarios.compactMap { horario -> RecordatorioToma? in
                    let partes = horario.split(separator: ":").compactMap { Int($0) }
                    guard partes.count == 2, (0..<24).contains(partes[0]), (0..<60).contains(partes[1]) else { return nil }
                    return RecordatorioToma(
                        id: "\(Self.prefijo(de: familiarID))\(medicamento.id.uuidString)-\(horario)",
                        cuerpo: "\(nombre): \(medicamento.name) \(medicamento.doseLabel) · \(horario)",
                        hora: partes[0],
                        minuto: partes[1],
                        familiarID: familiarID,
                        medicamentoID: medicamento.id
                    )
                }
            }
    }

    func sincronizar(_ medicamentos: [Medication], familiarID: UUID, nombre: String) async {
        let deseados = Self.programados(medicamentos, familiarID: familiarID, nombre: nombre)
        let idsDeseados = Set(deseados.map(\.id))
        let pendientes = await center.pendingNotificationRequests().map(\.identifier)
        let sobrantes = pendientes.filter { $0.hasPrefix(Self.prefijo(de: familiarID)) && !idsDeseados.contains($0) }
        center.removePendingNotificationRequests(withIdentifiers: sobrantes)
        guard !deseados.isEmpty else { return }
        do {
            guard try await center.requestAuthorization(options: [.alert, .badge, .sound]) else { return }
            for recordatorio in deseados {
                try await agendar(recordatorio)
            }
        } catch {
            return
        }
    }

    func conservarSolo(familiares: Set<UUID>) async {
        let pendientes = await center.pendingNotificationRequests().map(\.identifier)
        let sobrantes = pendientes.filter { id in
            id.hasPrefix(Self.prefijoGeneral) && !familiares.contains { id.hasPrefix(Self.prefijo(de: $0)) }
        }
        center.removePendingNotificationRequests(withIdentifiers: sobrantes)
    }

    func sincronizarTodos(_ familiares: [Familiar], servicio: any MedicationService = MedicationServices.live()) async {
        let conMedicamentos = familiares.filter { $0.modulosVisibles.contains(.medicamentos) }
        await conservarSolo(familiares: Set(conMedicamentos.map(\.id)))
        for familiar in conMedicamentos {
            guard let medicamentos = try? await servicio.fetchMedications(for: familiar.id) else { continue }
            await sincronizar(medicamentos, familiarID: familiar.id, nombre: familiar.nombreCompleto)
        }
    }

    private func agendar(_ recordatorio: RecordatorioToma) async throws {
        let content = UNMutableNotificationContent()
        content.title = "Hora de la toma"
        content.body = recordatorio.cuerpo
        content.sound = .default
        content.interruptionLevel = .timeSensitive
        content.userInfo = [
            "familiarID": recordatorio.familiarID.uuidString,
            "medicamentoID": recordatorio.medicamentoID.uuidString,
        ]
        let trigger = UNCalendarNotificationTrigger(
            dateMatching: DateComponents(hour: recordatorio.hora, minute: recordatorio.minuto),
            repeats: true
        )
        try await center.add(UNNotificationRequest(identifier: recordatorio.id, content: content, trigger: trigger))
    }
}
