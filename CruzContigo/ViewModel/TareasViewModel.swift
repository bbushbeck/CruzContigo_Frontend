import Foundation
public import Combine

@MainActor
final class TareasViewModel: ObservableObject {
    @Published private(set) var tareas: [Tarea] = []
    @Published private(set) var responsables: [ResponsableTarea] = []
    @Published private(set) var puedeEditar = false
    @Published var errorMessage: String?
    @Published var isLoading = false
    @Published private(set) var guardando = false

    let familiarID: UUID
    let nombreFamiliar: String
    private let service: TareasService

    init(service: TareasService, familiarID: UUID, nombreFamiliar: String) {
        self.service = service
        self.familiarID = familiarID
        self.nombreFamiliar = nombreFamiliar
    }

    var pendientes: [Tarea] { tareas.filter { !$0.estado.cerrada } }
    var cerradas: [Tarea] { tareas.filter { $0.estado.cerrada } }

    func puedeCambiarEstado(_ tarea: Tarea) -> Bool {
        puedeEditar || tarea.esMia
    }

    func load() async {
        guard !isLoading, !guardando else { return }
        isLoading = true
        errorMessage = nil
        defer { isLoading = false }
        do {
            let lista = try await service.listar(familiarID: familiarID)
            tareas = lista.tareas
            responsables = lista.responsables
            puedeEditar = lista.puedeEditar
        } catch {
            guard !Task.isCancelled else { return }
            errorMessage = "No se pudieron cargar las tareas: \(error.localizedDescription)"
        }
    }

    func save(_ datos: DatosTarea, id: UUID?) async -> String? {
        guard !guardando else { return "Espera a que termine la actualización." }
        guardando = true
        defer { guardando = false }
        do {
            reemplazar(try await service.guardar(datos, familiarID: familiarID, id: id))
            return nil
        } catch {
            return "No se pudo guardar: \(error.localizedDescription)"
        }
    }

    func avanzar(_ tarea: Tarea) async -> String? {
        await cambiar(tarea, a: tarea.estado.siguiente)
    }

    func cambiar(_ tarea: Tarea, a estado: EstadoTarea) async -> String? {
        guard !guardando else { return nil }
        guardando = true
        defer { guardando = false }
        do {
            reemplazar(try await service.cambiarEstado(estado, tareaID: tarea.id, familiarID: familiarID))
            return nil
        } catch {
            return "No se pudo actualizar: \(error.localizedDescription)"
        }
    }

    func delete(_ tarea: Tarea) async -> String? {
        guard !guardando else { return nil }
        guardando = true
        defer { guardando = false }
        do {
            try await service.eliminar(tareaID: tarea.id, familiarID: familiarID)
            tareas.removeAll { $0.id == tarea.id }
            return nil
        } catch {
            return "No se pudo eliminar: \(error.localizedDescription)"
        }
    }

    private func reemplazar(_ tarea: Tarea) {
        tareas.removeAll { $0.id == tarea.id }
        tareas.append(tarea)
        tareas.sort { $0.inicio < $1.inicio }
    }
}
