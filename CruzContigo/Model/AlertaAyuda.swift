import Foundation

enum CanalAlerta: String, Codable {
    case emergencias
    case contactoEmergencia = "contacto_emergencia"
    case redCuidado = "red_cuidado"

    var descripcion: String {
        switch self {
        case .emergencias: "Llamó a emergencias"
        case .contactoEmergencia: "Llamó a un contacto de emergencia"
        case .redCuidado: "Avisó a su red de cuidado"
        }
    }
}

enum EstadoAlerta: String, Codable {
    case enviada, atendida, cancelada, fallida

    var titulo: String {
        switch self {
        case .enviada: "Sin atender"
        case .atendida: "Atendida"
        case .cancelada: "Cancelada"
        case .fallida: "No se pudo enviar"
        }
    }
}

struct AlertaAyuda: Decodable, Identifiable, Hashable {
    let id: UUID
    let familiarID: UUID
    let canal: CanalAlerta
    let creadaPor: String
    let esTuya: Bool
    let estado: EstadoAlerta
    let atendidaPor: String?
    let atendidaEn: Date?
    let creadaEn: Date
}

struct DatosAlerta: Encodable {
    let canal: CanalAlerta
}

struct AlertaEnviada: Decodable {
    let alerta: AlertaAyuda
    let notificados: Int
}
