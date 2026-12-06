import Foundation

enum TipoAviso: String, Decodable {
    case tomaSinRegistrar = "toma_sin_registrar"
    case resurtido
    case alertaAyuda = "alerta_ayuda"
    case otro

    init(from decoder: Decoder) throws {
        let valor = try decoder.singleValueContainer().decode(String.self)
        self = TipoAviso(rawValue: valor) ?? .otro
    }

    var icono: String {
        switch self {
        case .tomaSinRegistrar: "pills.circle.fill"
        case .resurtido: "cross.vial.fill"
        case .alertaAyuda: "exclamationmark.bubble.fill"
        case .otro: "bell.badge.fill"
        }
    }

    var modulo: Modulo {
        switch self {
        case .tomaSinRegistrar, .resurtido: .medicamentos
        case .alertaAyuda: .emergencia
        case .otro: .recordatorios
        }
    }
}

struct AvisoRed: Decodable, Identifiable, Hashable {
    let id: String
    let tipo: TipoAviso
    let familiarID: UUID
    let familiarNombre: String
    let medicamentoID: UUID?
    let titulo: String
    let mensaje: String
    let fecha: Date
}
