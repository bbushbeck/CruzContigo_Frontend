//
//  SesionesActivasViewModel.swift
//  CruzContigo
//

import Foundation
import Observation

@MainActor
@Observable
final class SesionesActivasViewModel {
    enum Estado: Equatable {
        case cargando, listo, error(String)
    }

    private(set) var sesiones: [SesionActiva] = []
    private(set) var estado: Estado = .cargando
    var procesando = false
    var error: String?

    private let servicio: ServicioSesiones

    init(servicio: ServicioSesiones = CuentaService()) {
        self.servicio = servicio
    }

    var otras: [SesionActiva] { sesiones.filter { !$0.esEsta } }

    func cargar() async {
        if sesiones.isEmpty { estado = .cargando }
        do {
            sesiones = try await servicio.sesiones()
            estado = .listo
        } catch {
            estado = .error(error.localizedDescription)
        }
    }

    func cerrar(_ sesion: SesionActiva) async {
        guard !sesion.esEsta else { return }
        procesando = true
        defer { procesando = false }
        do {
            try await servicio.cerrarSesion(sesion.id)
            sesiones.removeAll { $0.id == sesion.id }
        } catch {
            self.error = error.localizedDescription
        }
    }

    func cerrarLasDemas() async {
        guard !otras.isEmpty else { return }
        procesando = true
        defer { procesando = false }
        do {
            try await servicio.cerrarLasDemas()
            sesiones.removeAll { !$0.esEsta }
        } catch {
            self.error = error.localizedDescription
        }
    }
}
