import Foundation

// HU-18 (RF-21): registro de una toma con estado, hora y autor.
enum EstadoToma: String, Codable, CaseIterable, Identifiable {
    case tomada, omitida, pospuesta

    var id: String { rawValue }

    var titulo: String {
        switch self {
        case .tomada: "Tomada"
        case .omitida: "Omitida"
        case .pospuesta: "Pospuesta"
        }
    }
}

struct Toma: Decodable, Identifiable {
    let id: UUID
    let medicamentoID: UUID?
    let estado: EstadoToma
    let programadaPara: Date
    let registradaEn: Date
    let autor: String?

    var horaCorta: String {
        registradaEn.formatted(.dateTime.day().month().hour().minute().locale(Locale(identifier: "es_MX")))
    }
}

struct DatosToma: Encodable {
    let estado: EstadoToma
    var programadaPara: Date? = nil
}

enum EstadoAgenda: String, Decodable {
    case tomada, omitida, pospuesta, pendiente
    case sinRegistrar = "sin_registrar"

    var titulo: String {
        switch self {
        case .tomada: "Tomada"
        case .omitida: "Omitida"
        case .pospuesta: "Pospuesta"
        case .pendiente: "Pendiente"
        case .sinRegistrar: "Sin registrar"
        }
    }

    var icono: String {
        switch self {
        case .tomada: "checkmark.circle.fill"
        case .omitida: "xmark.circle.fill"
        case .pospuesta: "clock.fill"
        case .pendiente: "circle"
        case .sinRegistrar: "exclamationmark.triangle.fill"
        }
    }

    var registrada: Bool { self == .tomada || self == .omitida }
}

struct TomaDelDia: Decodable, Identifiable {
    let programadaPara: Date
    let hora: String
    let estado: EstadoAgenda
    let autor: String?
    let registradaEn: Date?

    var id: Date { programadaPara }

    var detalle: String? {
        guard let registradaEn else { return nil }
        let horaRegistro = registradaEn.formatted(.dateTime.hour().minute().locale(Locale(identifier: "es_MX")))
        return "\(estado.titulo) por \(autor?.isEmpty == false ? autor! : "alguien de la red") a las \(horaRegistro)"
    }
}
