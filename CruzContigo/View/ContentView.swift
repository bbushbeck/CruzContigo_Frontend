
import SwiftUI

struct ContentView: View {
    @AppStorage("onboardingCompletado") private var onboardingCompletado = false
    @AppStorage("bloqueoBiometrico") private var bloqueoBiometrico = true
    @Environment(\.scenePhase) private var scenePhase
    @State private var auth = AuthViewModel()
    @State private var familiaresStore = FamiliaresStore()
    @State private var preferencias = Preferencias.compartidas
    /// Código recibido por enlace `cruzcontigo://invitacion/CODIGO` (HU-17). Si aún no hay
    /// sesión, se conserva y se muestra al terminar de entrar.
    @State private var enlaceInvitacion: EnlaceInvitacion?
    /// RNF-01: bloqueo local con biometría o PIN. Al abrir la app hay que verificar identidad.
    @State private var desbloqueado = false

    struct EnlaceInvitacion: Identifiable {
        let id = UUID()
        let codigo: String
    }

    private var requiereBloqueo: Bool {
        bloqueoBiometrico && Biometria.disponible && !desbloqueado
    }

    var body: some View {
        Group {
            if auth.estaAutenticado && onboardingCompletado {
                if requiereBloqueo {
                    BloqueoBiometricoView { desbloqueado = true }
                        .transition(.opacity)
                } else {
                    MainTabView()
                        .transition(.opacity)
                }
            } else {
                OnboardingFlowView(auth: auth) {
                    withAnimation {
                        onboardingCompletado = true
                    }
                }
                .transition(.opacity)
            }
        }
        .onOpenURL { url in
            if let enlace = EnlaceWidget(url: url) {
                EnlacesWidget.compartidos.abrir(enlace)
            } else if let codigo = CodigoInvitacion.desdeEnlace(url) {
                enlaceInvitacion = EnlaceInvitacion(codigo: codigo)
            }
        }
        // RNF-01: si la API responde 401 en cualquier módulo, se vuelve a la pantalla de acceso.
        .onReceive(NotificationCenter.default.publisher(for: .sesionExpiro)) { _ in
            auth.sesionExpiro()
        }
        // Tras un OTP reciente no se repide biometría; el bloqueo se arma al salir de la app.
        .onChange(of: auth.estaAutenticado) { _, autenticado in
            if autenticado { desbloqueado = true }
        }
        .onChange(of: scenePhase) { _, fase in
            if fase != .active { desbloqueado = false }
        }
        .sheet(item: Binding(
            get: { auth.estaAutenticado && onboardingCompletado ? enlaceInvitacion : nil },
            set: { enlaceInvitacion = $0 }
        )) { enlace in
            AceptarInvitacionView(codigoInicial: enlace.codigo)
        }
        .environment(auth)
        .environment(familiaresStore)
        .environment(preferencias)
        .aplicarPreferencias(preferencias)
        .environment(\.locale, Locale(identifier: "es_MX"))
    }
}

enum PasoOnboarding: Hashable {
    case seleccionarRol
}

struct OnboardingFlowView: View {
    @Bindable var auth: AuthViewModel
    let terminar: () -> Void

    @State private var ruta: [PasoOnboarding] = []

    var body: some View {
        NavigationStack(path: $ruta) {
            VerifyPhoneView(
                viewModel: auth,
                onVerificado: {
                    ruta.append(.seleccionarRol)
                }
            )
            .toolbar(.hidden, for: .navigationBar)
            .navigationDestination(for: PasoOnboarding.self) { paso in
                switch paso {
                case .seleccionarRol:
                    OnboardingRoleView {
                        terminar()
                    }
                    .toolbar(.hidden, for: .navigationBar)
                }
            }
        }
        .tint(.brandRed)
    }
}

#Preview {
   // ContentView()
}
