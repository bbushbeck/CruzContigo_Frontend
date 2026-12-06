//
//  SesionesActivasView.swift
//  CruzContigo
//

import SwiftUI

struct SesionesActivasView: View {
    @Environment(\.dismiss) private var dismiss
    @State private var viewModel = SesionesActivasViewModel()
    @State private var porCerrar: SesionActiva?
    @State private var cerrandoTodas = false

    var body: some View {
        VStack(spacing: 0) {
            HStack {
                Button("Cerrar") { dismiss() }
                    .foregroundColor(.brandRed)
                    .frame(minHeight: 44)
                Spacer()
                Text("Dispositivos").font(.app(.headline))
                Spacer()
                Button("Cerrar") {}.hidden()
            }
            .padding(.horizontal, 24)
            .padding(.vertical, 12)

            switch viewModel.estado {
            case .cargando:
                Spacer()
                ProgressView("Cargando dispositivos…")
                Spacer()
            case .error(let mensaje):
                Spacer()
                EstadoErrorView(mensaje: mensaje) {
                    Task { await viewModel.cargar() }
                }
                Spacer()
            case .listo:
                contenido
            }
        }
        .tint(.brandRed)
        .task { await viewModel.cargar() }
        .confirmationDialog(
            "¿Cerrar la sesión en \(porCerrar?.nombreVisible ?? "ese dispositivo")?",
            isPresented: Binding(get: { porCerrar != nil }, set: { if !$0 { porCerrar = nil } }),
            titleVisibility: .visible,
            presenting: porCerrar
        ) { sesion in
            Button("Cerrar sesión", role: .destructive) {
                Task { await viewModel.cerrar(sesion) }
            }
            Button("Cancelar", role: .cancel) {}
        } message: { _ in
            Text("Ese dispositivo dejará de ver tu información y tendrá que verificar tu número para volver a entrar.")
        }
        .confirmationDialog("¿Cerrar la sesión en todos los demás dispositivos?", isPresented: $cerrandoTodas, titleVisibility: .visible) {
            Button("Cerrar las demás", role: .destructive) {
                Task { await viewModel.cerrarLasDemas() }
            }
            Button("Cancelar", role: .cancel) {}
        } message: {
            Text("Solo este teléfono seguirá con la sesión abierta.")
        }
        .alert("No se pudo cerrar la sesión", isPresented: Binding(
            get: { viewModel.error != nil },
            set: { if !$0 { viewModel.error = nil } }
        )) {
            Button("Aceptar", role: .cancel) {}
        } message: {
            Text(viewModel.error ?? "")
        }
    }

    private var contenido: some View {
        ScrollView {
            VStack(alignment: .leading, spacing: 24) {
                VStack(alignment: .leading, spacing: 6) {
                    Text("¿Dónde está abierta tu cuenta?")
                        .font(.app(.title2).weight(.bold))
                    Text("Si perdiste un teléfono o no reconoces un dispositivo, cierra su sesión. Dejará de ver tu información de inmediato.")
                        .font(.app(.subheadline))
                        .foregroundColor(.textoSuave)
                }

                SeccionFicha(titulo: "Con sesión activa", icono: "iphone", vacio: "No hay sesiones activas") {
                    ForEach(Array(viewModel.sesiones.enumerated()), id: \.element.id) { indice, sesion in
                        if indice > 0 { Divider() }
                        FilaSesion(sesion: sesion) { porCerrar = sesion }
                    }
                } esVacio: { viewModel.sesiones.isEmpty }

                if viewModel.otras.count > 1 {
                    Button(role: .destructive) {
                        cerrandoTodas = true
                    } label: {
                        Label("Cerrar todas las demás", systemImage: "rectangle.portrait.and.arrow.right")
                            .font(.app(.headline))
                            .foregroundColor(.brandRed)
                            .frame(maxWidth: .infinity, minHeight: 52)
                            .tarjetaBorde(radio: 16)
                    }
                    .disabled(viewModel.procesando)
                }
            }
            .padding(.horizontal, 24)
            .padding(.bottom, 32)
        }
        .refreshable { await viewModel.cargar() }
    }
}

private struct FilaSesion: View {
    let sesion: SesionActiva
    let cerrar: () -> Void

    var body: some View {
        HStack(alignment: .center, spacing: 12) {
            Image(systemName: sesion.plataforma == "android" ? "smartphone" : "iphone")
                .font(.app(.title3))
                .foregroundColor(sesion.esEsta ? .brandRed : .textoSuave)
                .frame(width: 28)
                .accessibilityHidden(true)
            VStack(alignment: .leading, spacing: 2) {
                Text(sesion.nombreVisible)
                    .font(.app(.body).weight(.semibold))
                Text(sesion.detalle())
                    .font(.app(.caption))
                    .foregroundColor(sesion.esEsta ? .brandRed : .textoSuave)
            }
            Spacer()
            if !sesion.esEsta {
                Button("Cerrar sesión", action: cerrar)
                    .font(.app(.subheadline).weight(.bold))
                    .foregroundColor(.brandRed)
                    .frame(minHeight: 44)
                    .accessibilityLabel("Cerrar la sesión en \(sesion.nombreVisible)")
            }
        }
        .padding(.vertical, 8)
        .accessibilityElement(children: .contain)
    }
}
