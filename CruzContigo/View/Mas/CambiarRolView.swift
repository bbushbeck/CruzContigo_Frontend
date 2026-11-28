//
//  CambiarRolView.swift
//  CruzContigo
//

import SwiftUI

struct CambiarRolView: View {
    @Environment(\.dismiss) private var dismiss
    @AppStorage("rolUsuario") private var rolGuardado: String = UserRole.cuidador.rawValue
    @State private var seleccion: UserRole

    init() {
        let guardado = UserDefaults.standard.string(forKey: "rolUsuario") ?? UserRole.cuidador.rawValue
        _seleccion = State(initialValue: UserRole(rawValue: guardado) ?? .cuidador)
    }

    var body: some View {
        VStack(spacing: 0) {
            Text("¿Cómo usas CruzContigo?")
                .font(.app(.title2).weight(.bold))
                .frame(maxWidth: .infinity, alignment: .leading)
                .padding(.horizontal, 24)
                .padding(.top, 24)

            VStack(spacing: 16) {
                RoleCard(
                    title: "Soy cuidador",
                    subtitle: "Quiero cuidar a un familiar\no a otra persona.",
                    icon: "person.2",
                    isSelected: seleccion == .cuidador
                ) {
                    seleccion = .cuidador
                }

                RoleCard(
                    title: "Recibo cuidados",
                    subtitle: "Quiero consultar mi salud\ny recibir apoyo.",
                    icon: "heart",
                    isSelected: seleccion == .recibeCuidados
                ) {
                    seleccion = .recibeCuidados
                }
            }
            .padding(.horizontal, 24)
            .padding(.top, 24)

            Spacer()

            PrimaryButton(title: "Guardar") {
                rolGuardado = seleccion.rawValue
                Task { try? await AuthService().actualizarRolPreferido(seleccion.valorAPI) }
                dismiss()
            }
            .padding(.horizontal, 24)
            .padding(.bottom, 32)
        }
    }
}

#Preview {
    CambiarRolView()
}
