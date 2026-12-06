import Foundation
import Observation

@MainActor
@Observable
final class AuthViewModel {
    var telefono = ""
    var codigo = ""
    var mensajeError: String?
    private(set) var challengeId: String?
    private(set) var cargando = false
    private(set) var estaAutenticado: Bool

    var esperandoCodigo: Bool { challengeId != nil }
    var puedeSolicitarCodigo: Bool { telefono.filter(\.isNumber).count >= 10 && !cargando && !bloqueado }
    var puedeVerificar: Bool { codigo.count == 6 && !cargando && !bloqueado }

    /// HU-01 / RNF-02: tras 5 intentos fallidos se bloquea temporalmente
    /// la verificación y el reenvío de códigos.
    private static let maxIntentos = 5
    private static let duracionBloqueo: TimeInterval = 5 * 60
    private var intentosFallidos = 0
    private(set) var bloqueoHasta: Date?

    var bloqueado: Bool {
        guard let bloqueoHasta else { return false }
        return bloqueoHasta > .now
    }

    private let service: AuthService
    private let tokens: AuthTokenStore

    init(service: AuthService? = nil, tokens: AuthTokenStore? = nil) {
        self.service = service ?? AuthService()
        self.tokens = tokens ?? .shared
        self.estaAutenticado = self.tokens.cargar() != nil
    }

    func solicitarCodigo() async {
        guard puedeSolicitarCodigo else { return }
        await ejecutar {
            let response = try await service.solicitarCodigo(telefono: telefonoParaEnvio())
            challengeId = response.challengeId
            codigo = ""
            // Un código nuevo reinicia la ventana de intentos del código anterior.
            intentosFallidos = 0
        }
    }

    func verificarCodigo() async {
        guard puedeVerificar, let challengeId else { return }
        await ejecutar {
            let response = try await service.verificarCodigo(challengeId: challengeId, codigo: codigo)
            try tokens.guardar(response.token)
            estaAutenticado = true
            codigo = ""
        }
        if estaAutenticado {
            intentosFallidos = 0
            bloqueoHasta = nil
        } else if mensajeError != nil {
            intentosFallidos += 1
            if intentosFallidos >= Self.maxIntentos {
                bloqueoHasta = Date().addingTimeInterval(Self.duracionBloqueo)
                intentosFallidos = 0
                mensajeError = "Demasiados intentos fallidos. Vuelve a intentarlo en 5 minutos."
            }
        }
    }

    func cambiarNumero() {
        challengeId = nil
        codigo = ""
        mensajeError = nil
        intentosFallidos = 0
        bloqueoHasta = nil
    }

    func cerrarSesion() async {
        if let token = tokens.cargar() {
            try? await service.cerrarSesion(token: token)
        }
        tokens.eliminar()
        FichasEmergenciaGuardadas.eliminarTodas()
        SincronizadorWidget.borrar()
        estaAutenticado = false
        cambiarNumero()
    }

    /// RNF-01: la API respondió 401; se limpia el estado local porque el servidor ya rechazó el token.
    func sesionExpiro() {
        tokens.eliminar()
        FichasEmergenciaGuardadas.eliminarTodas()
        SincronizadorWidget.borrar()
        estaAutenticado = false
        cambiarNumero()
        mensajeError = "La sesión expiró. Vuelve a iniciar sesión."
    }

    private func telefonoParaEnvio() -> String {
        let digitos = telefono.filter(\.isNumber)
        return !telefono.hasPrefix("+") && digitos.count == 10 ? "+52\(digitos)" : telefono
    }

    private func ejecutar(_ operacion: () async throws -> Void) async {
        cargando = true
        mensajeError = nil
        defer { cargando = false }
        do {
            try await operacion()
        } catch {
            mensajeError = error.localizedDescription
        }
    }
}
