import Foundation
public import Combine

@MainActor
final class CitasViewModel: ObservableObject {
    @Published private(set) var citas: [Cita] = []
    @Published var errorMessage: String?
    @Published var isLoading = false
    @Published private(set) var guardando = false

    let familiarID: UUID
    let nombreFamiliar: String
    private let service: CitasService
    private let notificaciones = NotificationHandler()

    init(service: CitasService, familiarID: UUID, nombreFamiliar: String) {
        self.service = service
        self.familiarID = familiarID
        self.nombreFamiliar = nombreFamiliar
    }

    func load() async {
        guard !isLoading, !guardando else { return }
        isLoading = true
        errorMessage = nil
        defer { isLoading = false }
        do {
            citas = try await service.listar(familiarID: familiarID)
        } catch {
            guard !Task.isCancelled else { return }
            errorMessage = "No se pudieron cargar las citas: \(error.localizedDescription)"
        }
    }

    func save(_ datos: DatosCita, id: UUID?) async -> String? {
        guard !isLoading, !guardando else { return "Espera a que termine la actualización." }
        guardando = true
        defer { guardando = false }
        do {
            let cita = try await service.guardar(datos, familiarID: familiarID, id: id)
            citas.removeAll { $0.id == cita.id }
            citas.append(cita)
            citas.sort { $0.fechaHora < $1.fechaHora }
            await notificaciones.actualizar(cita: cita, nombre: nombreFamiliar)
            return nil
        } catch {
            return "No se pudo guardar: \(error.localizedDescription)"
        }
    }
}
