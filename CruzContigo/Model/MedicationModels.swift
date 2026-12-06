import Foundation

struct CareRecipient: Identifiable, Hashable, Codable {
    var id: UUID
    var name: String
    var age: Int
}

enum MedicationStatus: String, CaseIterable, Identifiable {
    case active = "Actual"
    case discontinued = "Anterior"
    var id: String { rawValue }
}

struct Medication: Identifiable, Codable, Equatable {
    var id: UUID = UUID()
    var recipientID: UUID
    var name: String
    var presentation: String? = nil
    var dose: String
    var unit: String? = nil
    var frequency: String? = nil
    /// HU-05: horario de la toma en formato HH:mm (hora local).
    var scheduleTime: String? = nil
    var scheduleTimes: [String]? = nil
    var timeZone: String? = nil
    var startDate: String
    var endDate: String? = nil
    var indication: String? = nil
    var stock: String? = nil
    var refillThresholdDays: Int = 5
    var missedMarginMinutes: Int? = nil
    var daysLeft: Int? = nil

    var status: MedicationStatus {
        if let endDate, endDate < MedicationDay.string(from: .now) { return .discontinued }
        return .active
    }

    var horarios: [String] {
        if let scheduleTimes, !scheduleTimes.isEmpty { return scheduleTimes }
        return scheduleTime.map { [$0] } ?? []
    }

    var necesitaResurtido: Bool {
        guard let daysLeft else { return false }
        return daysLeft <= refillThresholdDays
    }

    var diasRestantesTexto: String? {
        guard let daysLeft else { return nil }
        switch daysLeft {
        case 0: return "Sin existencias"
        case 1: return "Alcanza para 1 día"
        default: return "Alcanza para \(daysLeft) días"
        }
    }

    var doseLabel: String {
        [dose, unit].compactMap { $0 }.filter { !$0.isEmpty }.joined(separator: " ")
    }
}

extension CareRecipient {
    init(familiar: Familiar) {
        self.init(id: familiar.id, name: familiar.nombreCompleto, age: familiar.edad)
    }

    nonisolated static let maria = CareRecipient(id: UUID(uuidString: "11111111-1111-1111-1111-111111111111")!, name: "María López", age: 72)
    nonisolated static let jose = CareRecipient(id: UUID(uuidString: "22222222-2222-2222-2222-222222222222")!, name: "José Torres", age: 68)
    nonisolated static let examples = [maria, jose]
}
