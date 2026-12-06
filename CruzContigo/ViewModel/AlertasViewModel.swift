import Foundation
public import Combine

@MainActor
final class AlertasViewModel: ObservableObject {
    @Published private(set) var alertas: [AlertaAyuda] = []
    @Published var errorMessage: String?
    @Published var isLoading = false
    @Published private(set) var atendiendo: UUID?

    let familiarID: UUID
    let nombreFamiliar: String
    private let service: AlertasAyudaService

    init(service: AlertasAyudaService, familiarID: UUID, nombreFamiliar: String) {
        self.service = service
        self.familiarID = familiarID
        self.nombreFamiliar = nombreFamiliar
    }

    func load() async {
        guard !isLoading else { return }
        isLoading = true
        errorMessage = nil
        defer { isLoading = false }
        do {
            alertas = try await service.listar(familiarID: familiarID)
        } catch {
            guard !Task.isCancelled else { return }
            errorMessage = "No se pudo cargar el historial: \(error.localizedDescription)"
        }
    }

    func atender(_ alerta: AlertaAyuda) async -> String? {
        guard atendiendo == nil else { return nil }
        atendiendo = alerta.id
        defer { atendiendo = nil }
        do {
            let actualizada = try await service.atender(alertaID: alerta.id, familiarID: familiarID)
            if let indice = alertas.firstIndex(where: { $0.id == actualizada.id }) {
                alertas[indice] = actualizada
            }
            await AvisosRed.compartidos.actualizar()
            return nil
        } catch {
            await load()
            return error.localizedDescription
        }
    }
}
