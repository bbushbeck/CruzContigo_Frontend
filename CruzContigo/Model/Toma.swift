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
