import Foundation

enum CanalAlerta: String, Codable {
    case emergencias
    case contactoEmergencia = "contacto_emergencia"
    case redCuidado = "red_cuidado"

    var descripcion: String {
        switch self {
        case .emergencias: "Solicitud de ayuda a emergencias"
        case .contactoEmergencia: "Solicitud de ayuda a un contacto"
        case .redCuidado: "Solicitud de ayuda a su red"
        }
    }
}

enum EstadoAlerta: String, Codable {
    case enviada, atendida, cancelada, fallida

    var titulo: String {
        switch self {
        case .enviada: "Registrada · recepción sin confirmar"
        case .atendida: "Recepción confirmada"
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
    let estadoReal: String?
    let atendidaPor: String?
    let atendidaEn: Date?
    let creadaEn: Date

    var estadoVerificado: Bool {
        switch estado {
        case .enviada:
            (estadoReal == nil || estadoReal == "registrada") && atendidaPor == nil && atendidaEn == nil
        case .atendida:
            (estadoReal == nil || estadoReal == "confirmada") && atendidaPor?.isEmpty == false && atendidaEn != nil
        case .cancelada, .fallida:
            estadoReal == nil || estadoReal == estado.rawValue
        }
    }
}

struct DatosAlerta: Encodable {
    let canal: CanalAlerta
    var id: UUID? = nil
}

struct AlertaEnviada: Decodable {
    let alerta: AlertaAyuda
    let notificados: Int
    let destinatariosDisponibles: Int?

    var disponibles: Int { destinatariosDisponibles ?? notificados }
}
