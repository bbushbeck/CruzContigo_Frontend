import Foundation

/// Datos capturados en el formulario de medicamentos. Concentra la validación
/// y la conversión a `Medication`, para que la vista solo muestre campos.
struct MedicationDraft: Equatable {
    var name = ""
    var presentation = ""
    var dose = ""
    var unit = ""
    var frequency = ""
    var horarios: [HorarioToma] = []
    var startDate = Calendar.current.startOfDay(for: .now)
    var hasEndDate = false
    var endDate = Calendar.current.startOfDay(for: .now)
    var indication = ""
    var stock = ""
    var refillThresholdDays = 5
    var margenAviso = 30

    init() {}

    nonisolated init(medication: Medication) {
        name = medication.name
        presentation = medication.presentation ?? ""
        dose = medication.dose
        unit = medication.unit ?? ""
        frequency = medication.frequency ?? ""
        let textos = medication.scheduleTimes.flatMap { $0.isEmpty ? nil : $0 } ?? medication.scheduleTime.map { [$0] } ?? []
        horarios = textos.compactMap { texto in
            Self.formateadorHora.date(from: texto).map { HorarioToma(hora: $0) }
        }
        startDate = MedicationDay.date(from: medication.startDate) ?? startDate
        hasEndDate = medication.endDate != nil
        endDate = medication.endDate.flatMap { MedicationDay.date(from: $0) } ?? startDate
        indication = medication.indication ?? ""
        stock = medication.stock ?? ""
        refillThresholdDays = medication.refillThresholdDays
        margenAviso = medication.missedMarginMinutes ?? 30
    }

    var isValid: Bool {
        Self.optionalText(name) != nil && name.count <= 120 &&
        Self.validDecimal(dose, positive: true) && presentation.count <= 60 &&
        unit.count <= 10 && frequency.count <= 60 && indication.utf8.count <= 65535 &&
        (Self.optionalText(stock) == nil || Self.validDecimal(stock, positive: false)) &&
        (!hasEndDate || MedicationDay.string(from: endDate) >= MedicationDay.string(from: startDate))
    }

    /// Construye el tratamiento. Solo debe llamarse cuando `isValid` es verdadero.
    func medication(id: UUID, recipientID: UUID) -> Medication {
        Medication(
            id: id,
            recipientID: recipientID,
            name: name.trimmingCharacters(in: .whitespacesAndNewlines),
            presentation: Self.optionalText(presentation),
            dose: Self.decimalText(dose),
            unit: Self.optionalText(unit),
            frequency: Self.optionalText(frequency),
            scheduleTime: horariosTexto.first,
            scheduleTimes: horariosTexto,
            timeZone: TimeZone.current.identifier,
            startDate: MedicationDay.string(from: startDate),
            endDate: hasEndDate ? MedicationDay.string(from: endDate) : nil,
            indication: Self.optionalText(indication),
            stock: Self.optionalText(stock) == nil ? nil : Self.decimalText(stock),
            refillThresholdDays: refillThresholdDays,
            missedMarginMinutes: margenAviso
        )
    }

    var horariosTexto: [String] {
        Array(Set(horarios.map { Self.formateadorHora.string(from: $0.hora) })).sorted()
    }

    mutating func agregarHorario() {
        guard horarios.count < Self.maximoHorarios else { return }
        let siguiente = horarios.last.map { $0.hora.addingTimeInterval(8 * 3600) }
            ?? Calendar.current.date(from: DateComponents(hour: 8, minute: 0)) ?? .now
        horarios.append(HorarioToma(hora: siguiente))
    }

    static let maximoHorarios = 12

    private static func optionalText(_ value: String) -> String? {
        let value = value.trimmingCharacters(in: .whitespacesAndNewlines)
        return value.isEmpty ? nil : value
    }

    /// HH:mm en 24 h, sin depender del idioma ni del formato regional.
    static let formateadorHora: DateFormatter = {
        let formatter = DateFormatter()
        formatter.locale = Locale(identifier: "en_US_POSIX")
        formatter.dateFormat = "HH:mm"
        return formatter
    }()

    private static func decimalText(_ value: String) -> String {
        value.trimmingCharacters(in: .whitespacesAndNewlines).replacingOccurrences(of: ",", with: ".")
    }

    private static func validDecimal(_ value: String, positive: Bool) -> Bool {
        let normalized = decimalText(value)
        guard normalized.range(of: #"^[0-9]{1,8}(\.[0-9]{1,2})?$"#, options: .regularExpression) != nil,
              let number = Decimal(string: normalized, locale: Locale(identifier: "en_US_POSIX")) else { return false }
        return positive ? number > 0 : number >= 0
    }
}

nonisolated struct HorarioToma: Identifiable, Equatable {
    var id = UUID()
    var hora: Date
}
