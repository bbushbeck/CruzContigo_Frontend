import Foundation

enum TipoTarea: String, Codable, CaseIterable, Identifiable {
    case tarea, turno

    var id: String { rawValue }

    var titulo: String {
        switch self {
        case .tarea: "Tarea"
        case .turno: "Turno"
        }
    }

    var icono: String {
        switch self {
        case .tarea: "checklist"
        case .turno: "clock.badge.checkmark"
        }
    }
}

enum EstadoTarea: String, Codable, CaseIterable, Identifiable {
    case pendiente
    case enCurso = "en_curso"
    case hecha

    var id: String { rawValue }

    var titulo: String {
        switch self {
        case .pendiente: "Pendiente"
        case .enCurso: "En curso"
        case .hecha: "Hecha"
        }
    }

    var icono: String {
        switch self {
        case .pendiente: "circle"
        case .enCurso: "circle.lefthalf.filled"
        case .hecha: "checkmark.circle.fill"
        }
    }

    var siguiente: EstadoTarea {
        switch self {
        case .pendiente: .enCurso
        case .enCurso: .hecha
        case .hecha: .pendiente
        }
    }
}

struct Tarea: Decodable, Identifiable, Hashable {
    let id: UUID
    let familiarID: UUID
    let tipo: TipoTarea
    let titulo: String
    let detalle: String?
    let responsableID: UUID?
    let responsableNombre: String?
    let inicio: Date
    let fin: Date?
    let estado: EstadoTarea
    let esMia: Bool

    var horario: String {
        let formato = Date.FormatStyle.dateTime.day().month().hour().minute().locale(Locale(identifier: "es_MX"))
        guard let fin else { return inicio.formatted(formato) }
        let soloHora = Date.FormatStyle.dateTime.hour().minute().locale(Locale(identifier: "es_MX"))
        let mismoDia = Calendar.current.isDate(inicio, inSameDayAs: fin)
        return "\(inicio.formatted(formato)) – \(fin.formatted(mismoDia ? soloHora : formato))"
    }

    var datos: DatosTarea {
        DatosTarea(tipo: tipo, titulo: titulo, detalle: detalle, responsableID: responsableID,
                   inicio: inicio, fin: fin, estado: estado)
    }
}

struct DatosTarea: Encodable, Equatable {
    var tipo: TipoTarea = .tarea
    var titulo: String
    var detalle: String? = nil
    var responsableID: UUID? = nil
    var inicio: Date
    var fin: Date? = nil
    var estado: EstadoTarea = .pendiente

    var esValida: Bool {
        let limpio = titulo.trimmingCharacters(in: .whitespacesAndNewlines)
        guard !limpio.isEmpty, limpio.count <= 120, (detalle?.count ?? 0) <= 1000 else { return false }
        if let fin { return fin > inicio }
        return tipo == .tarea
    }
}

struct ResponsableTarea: Decodable, Identifiable, Hashable {
    let id: UUID
    let nombre: String
    let rol: String
}

struct ListaTareas: Decodable {
    let puedeEditar: Bool
    let tareas: [Tarea]
    let responsables: [ResponsableTarea]
}
