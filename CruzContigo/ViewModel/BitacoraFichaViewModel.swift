//
//  BitacoraFichaViewModel.swift
//  CruzContigo
//

import Foundation
import Observation

@MainActor
@Observable
final class BitacoraFichaViewModel {
    enum Estado: Equatable {
        case cargando, listo, error(String)
    }

    let familiarID: UUID
    private(set) var registros: [RegistroBitacora] = []
    private(set) var estado: Estado = .cargando

    private let repositorio: AccesosRepository

    init(familiarID: UUID, repositorio: AccesosRepository? = nil) {
        self.familiarID = familiarID
        self.repositorio = repositorio ?? Repositorios.accesos()
    }

    func cargar() async {
        if registros.isEmpty { estado = .cargando }
        do {
            registros = try await repositorio.bitacora(familiarID: familiarID).sorted { $0.fecha > $1.fecha }
            estado = .listo
        } catch {
            estado = .error(error.localizedDescription)
        }
    }
}
