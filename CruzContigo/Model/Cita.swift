import Foundation

struct Cita: Decodable, Identifiable {
    let id: UUID
    let familiarID: UUID
    let especialista: String
    let especialidad: String?
    let lugar: String?
    let fechaHora: Date
    let notas: String?

    var yaPaso: Bool { fechaHora < .now }

    var fechaCorta: String {
        fechaHora.formatted(.dateTime.day().month().hour().minute().locale(Locale(identifier: "es_MX")))
    }

    var datos: DatosCita {
        DatosCita(especialista: especialista, especialidad: especialidad, lugar: lugar,
                  fechaHora: fechaHora, notas: notas)
    }
}

struct DatosCita: Encodable {
    var especialista: String
    var especialidad: String? = nil
    var lugar: String? = nil
    var fechaHora: Date
    var notas: String? = nil
}
