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
    var startDate: String
    var endDate: String? = nil
    var indication: String? = nil
    var stock: String? = nil
    var refillThresholdDays: Int = 5

    var status: MedicationStatus {
        if let endDate, endDate < MedicationDay.string(from: .now) { return .discontinued }
        return .active
    }

    var doseLabel: String {
        [Self.sinCerosFinales(dose), unit].compactMap { $0 }.filter { !$0.isEmpty }.joined(separator: " ")
    }

    /// La API envía la dosis como DECIMAL(10,2): «500.00» se muestra «500» y «0.50», «0.5».
    private static func sinCerosFinales(_ texto: String) -> String {
        guard texto.contains("."), Double(texto) != nil else { return texto }
        var limpio = texto
        while limpio.hasSuffix("0") { limpio.removeLast() }
        if limpio.hasSuffix(".") { limpio.removeLast() }
        return limpio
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
