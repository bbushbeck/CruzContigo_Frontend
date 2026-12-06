import Foundation
import Observation

@MainActor
@Observable
final class EnlacesWidget {
    static let compartidos = EnlacesWidget()
    private(set) var pendiente: EnlaceWidget?

    func abrir(_ enlace: EnlaceWidget) {
        pendiente = enlace
    }

    func tomar() -> EnlaceWidget? {
        defer { pendiente = nil }
        return pendiente
    }
}
