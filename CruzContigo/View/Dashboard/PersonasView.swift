//
//  PersonasView.swift
//  CruzContigo
//

import SwiftUI

struct PersonasView: View {
    @Environment(FamiliaresStore.self) private var store
    @State private var ruta: [Ruta] = []

    var body: some View {
        NavigationStack(path: $ruta) {
            ScrollView {
                VStack(alignment: .leading, spacing: 20) {
                    HStack(alignment: .firstTextBaseline) {
                        Text("Personas")
                            .font(.app(.largeTitle).weight(.bold))
                            .accessibilityAddTraits(.isHeader)
                        Spacer()
                        NavigationLink(value: Ruta.agregarFamiliar) {
                            EnlaceTexto(titulo: "Agregar", icono: "plus")
                        }
                    }

                    if store.familiares.isEmpty {
                        EstadoVacioFamiliares {
                            ruta.append(.agregarFamiliar)
                        }
                    } else {
                        Text("\(store.familiares.count) persona\(store.familiares.count == 1 ? "" : "s") a tu cuidado")
                            .font(.app(.subheadline))
                            .foregroundColor(.textoSuave)
                        VStack(spacing: 12) {
                            ForEach(store.familiares) { familiar in
                                NavigationLink(value: Ruta.familiar(familiar.id)) {
                                    FamiliarCard(familiar: familiar)
                                }
                                .buttonStyle(.plain)
                            }
                        }
                    }
                }
                .padding(.horizontal, 20)
                .padding(.top, 8)
                .padding(.bottom, 32)
            }
            .fondoBarraEstado()
            .refreshable { await store.cargar() }
            .toolbar(.hidden, for: .navigationBar)
            .conDestinos()
        }
    }
}

struct MasView: View {
    @Environment(AuthViewModel.self) private var auth
    @State private var ruta: [Ruta] = []
    @State private var confirmarCierre = false
    @State private var mostrarCambiarRol = false
    @State private var mostrarSesiones = false
    @State private var archivoDatos: URL?
    @State private var procesandoCuenta = false
    @State private var confirmarEliminacion = false
    @State private var errorCuenta: String?
    @AppStorage("rolUsuario") private var rolUsuario = UserRole.cuidador.rawValue

    private var tituloRolActual: String {
        UserRole(rawValue: rolUsuario) == .recibeCuidados ? "Recibo cuidados" : "Soy cuidador"
    }
    @AppStorage("onboardingCompletado") private var onboardingCompletado = true
    @AppStorage("bloqueoBiometrico") private var bloqueoBiometrico = true

    var body: some View {
        NavigationStack(path: $ruta) {
            ScrollView {
                VStack(alignment: .leading, spacing: 20) {
                    Text("Más")
                        .font(.app(.largeTitle).weight(.bold))
                        .accessibilityAddTraits(.isHeader)

                    VStack(spacing: 0) {
                        ForEach(Array(Modulo.generales.enumerated()), id: \.element) { indice, modulo in
                            if indice > 0 { Divider().padding(.leading, 72) }
                            NavigationLink(value: Ruta.modulo(modulo, familiarID: nil)) {
                                ModuloFila(modulo: modulo)
                            }
                            .buttonStyle(.plain)
                        }
                    }
                    .tarjetaBorde()

                    // RNF-01: bloqueo local con biometría o PIN del dispositivo.
                    if Biometria.disponible {
                        Toggle(isOn: $bloqueoBiometrico) {
                            Label("Bloqueo con biometría o PIN", systemImage: "lock.shield.fill")
                                .font(.app(.headline))
                        }
                        .tint(.brandRed)
                        .frame(maxWidth: .infinity, minHeight: 52)
                        .padding(.horizontal, 16)
                        .tarjetaBorde(radio: 16)
                    }

                    Button {
                        mostrarSesiones = true
                    } label: {
                        HStack {
                            Label("Dispositivos con sesión", systemImage: "iphone.and.arrow.forward")
                                .font(.app(.headline))
                                .foregroundColor(.primary)
                            Spacer()
                            Image(systemName: "chevron.right")
                                .font(.app(.caption))
                                .foregroundColor(.textoSuave)
                        }
                        .frame(maxWidth: .infinity, minHeight: 52)
                        .padding(.horizontal, 16)
                        .tarjetaBorde(radio: 16)
                    }
                    .buttonStyle(.plain)

                    Button {
                        mostrarCambiarRol = true
                    } label: {
                        HStack {
                            Label("Tipo de cuenta", systemImage: "person.crop.circle")
                                .font(.app(.headline))
                                .foregroundColor(.primary)
                            Spacer()
                            Text(tituloRolActual)
                                .font(.app(.subheadline))
                                .foregroundColor(.textoSuave)
                            Image(systemName: "chevron.right")
                                .font(.app(.caption))
                                .foregroundColor(.textoSuave)
                        }
                        .frame(maxWidth: .infinity, minHeight: 52)
                        .padding(.horizontal, 16)
                        .tarjetaBorde(radio: 16)
                    }
                    .buttonStyle(.plain)

                    VStack(alignment: .leading, spacing: 0) {
                        Text("Tus datos (ARCO)")
                            .font(.app(.caption)).bold()
                            .foregroundColor(.textoSuave)
                            .padding([.horizontal, .top], 16)
                        Button {
                            Task { await descargarDatos() }
                        } label: {
                            HStack {
                                Label("Descargar mis datos", systemImage: "arrow.down.doc.fill")
                                    .font(.app(.headline))
                                    .foregroundColor(.primary)
                                Spacer()
                                if procesandoCuenta && archivoDatos == nil {
                                    ProgressView()
                                } else if archivoDatos != nil {
                                    ShareLink(item: archivoDatos!) {
                                        Label("Compartir", systemImage: "square.and.arrow.up")
                                            .font(.app(.subheadline))
                                    }
                                }
                            }
                            .frame(maxWidth: .infinity, minHeight: 52)
                            .padding(.horizontal, 16)
                        }
                        .buttonStyle(.plain)
                        .disabled(procesandoCuenta)
                        Divider().padding(.leading, 16)
                        Button(role: .destructive) {
                            confirmarEliminacion = true
                        } label: {
                            Label("Eliminar mi cuenta y mis datos", systemImage: "trash.fill")
                                .font(.app(.headline))
                                .foregroundColor(.brandRed)
                                .frame(maxWidth: .infinity, minHeight: 52, alignment: .leading)
                                .padding(.horizontal, 16)
                        }
                        .disabled(procesandoCuenta)
                    }
                    .padding(.bottom, 8)
                    .tarjetaBorde(radio: 16)

                    Button(role: .destructive) {
                        confirmarCierre = true
                    } label: {
                        Label("Cerrar sesión", systemImage: "rectangle.portrait.and.arrow.right")
                            .font(.app(.headline))
                            .foregroundColor(.brandRed)
                            .frame(maxWidth: .infinity, minHeight: 52)
                            .tarjetaBorde(radio: 16)
                    }

                    HStack(spacing: 6) {
                        Image(systemName: "lock.fill").font(.app(.caption))
                        Text("Tu información se mantiene protegida.").font(.app(.footnote))
                    }
                    .foregroundColor(.textoSuave)
                    .frame(maxWidth: .infinity)
                }
                .padding(.horizontal, 20)
                .padding(.top, 8)
                .padding(.bottom, 32)
            }
            .fondoBarraEstado()
            .toolbar(.hidden, for: .navigationBar)
            .conDestinos()
            .sheet(isPresented: $mostrarCambiarRol) {
                CambiarRolView()
            }
            .sheet(isPresented: $mostrarSesiones) {
                SesionesActivasView()
            }
            .confirmationDialog("¿Cerrar sesión?", isPresented: $confirmarCierre, titleVisibility: .visible) {
                Button("Cerrar sesión", role: .destructive) {
                    Task {
                        await auth.cerrarSesion()
                        withAnimation { onboardingCompletado = false }
                    }
                }
                Button("Cancelar", role: .cancel) {}
            } message: {
                Text("Tendrás que verificar tu número de nuevo para entrar.")
            }
            .confirmationDialog("¿Eliminar tu cuenta?", isPresented: $confirmarEliminacion, titleVisibility: .visible) {
                Button("Eliminar definitivamente", role: .destructive) {
                    Task { await eliminarCuenta() }
                }
                Button("Cancelar", role: .cancel) {}
            } message: {
                Text("Se eliminarán tus datos de forma definitiva y no podrás recuperarlos. Esta acción queda registrada.")
            }
            .alert("No se pudo completar", isPresented: Binding(
                get: { errorCuenta != nil }, set: { if !$0 { errorCuenta = nil } }
            )) {
                Button("Aceptar", role: .cancel) {}
            } message: {
                Text(errorCuenta ?? "")
            }
        }
    }

    private func descargarDatos() async {
        guard !procesandoCuenta else { return }
        procesandoCuenta = true
        defer { procesandoCuenta = false }
        do {
            let datos = try await CuentaService().descargarDatos()
            let archivo = FileManager.default.temporaryDirectory.appending(path: "mis-datos-cruzcontigo.json")
            try datos.write(to: archivo, options: [.atomic, .completeFileProtection])
            archivoDatos = archivo
        } catch {
            errorCuenta = error.localizedDescription
        }
    }

    private func eliminarCuenta() async {
        guard !procesandoCuenta else { return }
        procesandoCuenta = true
        defer { procesandoCuenta = false }
        do {
            try await CuentaService().eliminarCuenta()
            await auth.cerrarSesion()
            withAnimation { onboardingCompletado = false }
        } catch {
            errorCuenta = error.localizedDescription
        }
    }
}
