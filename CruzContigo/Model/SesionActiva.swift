//
//  SesionActiva.swift
//  CruzContigo
//

import Foundation

struct SesionActiva: Codable, Identifiable, Hashable {
    let id: UUID
    let dispositivo: String?
    let plataforma: String
    let ultimoAcceso: Date?
    let esEsta: Bool

    var nombreVisible: String {
        if let dispositivo, !dispositivo.isEmpty, !dispositivo.contains("CFNetwork") { return dispositivo }
        return plataforma == "android" ? "Teléfono Android" : "iPhone"
    }

    func detalle(ahora: Date = Date()) -> String {
        if esEsta { return "Este teléfono" }
        guard let ultimoAcceso else { return "Sin uso registrado" }
        return "Último uso \(ultimoAcceso.formatted(.relative(presentation: .named, unitsStyle: .wide)))"
    }
}

protocol ServicioSesiones {
    func sesiones() async throws -> [SesionActiva]
    func cerrarSesion(_ id: UUID) async throws
    func cerrarLasDemas() async throws
}
