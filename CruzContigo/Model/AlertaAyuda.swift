import Foundation

enum DestinoAlerta: String, Codable {
    case emergencias
    case cruzRoja = "cruz_roja"
    case persona
    case contacto

    var descripcion: String {
        switch self {
        case .emergencias: "Llamó al 911"
        case .cruzRoja: "Llamó a Cruz Roja"
        case .persona: "Llamó a la persona cuidada"
        case .contacto: "Llamó a un contacto de emergencia"
        }
    }
}

enum EstadoAlerta: String, Codable {
    case enviada, atendida
}

nonisolated struct UbicacionAlerta: Codable, Hashable, Sendable {
    let latitud: Double
    let longitud: Double
    var precision: Int? = nil

    var enlaceMapa: URL? {
        URL(string: "https://maps.apple.com/?ll=\(latitud),\(longitud)&q=Ubicaci%C3%B3n")
    }
}

struct AlertaAyuda: Decodable, Identifiable, Hashable {
    let id: UUID
    let familiarID: UUID
    let destino: DestinoAlerta
    let detalle: String?
    let creadaPor: String
    let esTuya: Bool
    let ubicacion: UbicacionAlerta?
    let estado: EstadoAlerta
    let atendidaPor: String?
    let atendidaEn: Date?
    let creadaEn: Date
}

struct DatosAlerta: Encodable {
    let destino: DestinoAlerta
    var detalle: String? = nil
    var ubicacion: UbicacionAlerta? = nil
}

struct AlertaEnviada: Decodable {
    let alerta: AlertaAyuda
    let notificados: Int
}
