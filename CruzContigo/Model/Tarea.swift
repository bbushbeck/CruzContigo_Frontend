import Foundation

enum TipoTarea: String, Codable, CaseIterable, Identifiable {
    case aseo, comida, traslado, acompanamiento, otro

    var id: String { rawValue }

    var titulo: String {
        switch self {
        case .aseo: "Aseo"
        case .comida: "Comida"
        case .traslado: "Traslado"
        case .acompanamiento: "Acompañamiento"
        case .otro: "Otro"
        }
    }

    var icono: String {
        switch self {
        case .aseo: "shower.fill"
        case .comida: "fork.knife"
        case .traslado: "car.fill"
        case .acompanamiento: "person.2.fill"
        case .otro: "checklist"
        }
    }
}

enum EstadoTarea: String, Codable, CaseIterable, Identifiable {
    case pendiente
    case enCurso = "en_curso"
    case completada
    case cancelada

    var id: String { rawValue }

    var titulo: String {
        switch self {
        case .pendiente: "Pendiente"
        case .enCurso: "En curso"
        case .completada: "Completada"
        case .cancelada: "Cancelada"
        }
    }

    var icono: String {
        switch self {
        case .pendiente: "circle"
        case .enCurso: "circle.lefthalf.filled"
        case .completada: "checkmark.circle.fill"
        case .cancelada: "xmark.circle"
        }
    }

    var siguiente: EstadoTarea {
        switch self {
        case .pendiente: .enCurso
        case .enCurso: .completada
        case .completada, .cancelada: .pendiente
        }
    }

    var cerrada: Bool { self == .completada || self == .cancelada }
}

struct Tarea: Decodable, Identifiable, Hashable {
    let id: UUID
    let tipo: TipoTarea
    let titulo: String
    let inicio: Date
    let fin: Date?
    let estado: EstadoTarea
    let responsableID: UUID?
    let responsable: String?
    let esMia: Bool

    var horario: String {
        let formato = Date.FormatStyle.dateTime.weekday(.abbreviated).day().month().hour().minute().locale(Locale(identifier: "es_MX"))
        guard let fin else { return inicio.formatted(formato) }
        let soloHora = Date.FormatStyle.dateTime.hour().minute().locale(Locale(identifier: "es_MX"))
        let mismoDia = Calendar.current.isDate(inicio, inSameDayAs: fin)
        return "\(inicio.formatted(formato)) – \(fin.formatted(mismoDia ? soloHora : formato))"
    }

    var datos: DatosTarea {
        DatosTarea(tipo: tipo, titulo: titulo, inicio: inicio, fin: fin, responsableID: responsableID)
    }
}

struct DatosTarea: Encodable, Equatable {
    var tipo: TipoTarea = .otro
    var titulo: String
    var inicio: Date
    var fin: Date? = nil
    var responsableID: UUID? = nil

    var esValida: Bool {
        let limpio = titulo.trimmingCharacters(in: .whitespacesAndNewlines)
        guard !limpio.isEmpty, limpio.count <= 120 else { return false }
        if let fin { return fin > inicio }
        return true
    }
}

struct ResponsableTarea: Decodable, Identifiable, Hashable {
    let id: UUID
    let nombre: String
}

struct ListaTareas: Decodable {
    let puedeEditar: Bool
    let tareas: [Tarea]
    let responsables: [ResponsableTarea]
}
