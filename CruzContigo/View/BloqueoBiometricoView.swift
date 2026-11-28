import LocalAuthentication
import SwiftUI

/// RNF-01: verificación local con biometría o código del dispositivo.
enum Biometria {
    static var disponible: Bool {
        LAContext().canEvaluatePolicy(.deviceOwnerAuthentication, error: nil)
    }

    /// La política ofrece el código del dispositivo como respaldo si no hay biometría.
    static func autenticar() async -> Bool {
        let contexto = LAContext()
        do {
            return try await contexto.evaluatePolicy(
                .deviceOwnerAuthentication,
                localizedReason: "Confirma tu identidad para abrir CruzContigo."
            )
        } catch {
            return false
        }
    }
}

struct BloqueoBiometricoView: View {
    let alDesbloquear: () -> Void
    @State private var intentando = false

    var body: some View {
        VStack(spacing: 28) {
            Spacer()
            BrandLogoView()
            Text("Tu información está protegida")
                .font(.app(.subheadline))
                .foregroundStyle(Color.textoSuave)
            Spacer()
            Button {
                Task { await desbloquear() }
            } label: {
                Label("Desbloquear", systemImage: "faceid")
                    .font(.app(.headline))
                    .frame(maxWidth: .infinity, minHeight: 52)
            }
            .buttonStyle(.borderedProminent)
            .tint(.brandRed)
            .disabled(intentando)
            .padding(.horizontal, 24)
            .padding(.bottom, 40)
        }
        .frame(maxWidth: .infinity, maxHeight: .infinity)
        .background(Color.fondoApp)
        .task { await desbloquear() }
    }

    private func desbloquear() async {
        guard !intentando else { return }
        intentando = true
        defer { intentando = false }
        if await Biometria.autenticar() {
            alDesbloquear()
        }
    }
}
