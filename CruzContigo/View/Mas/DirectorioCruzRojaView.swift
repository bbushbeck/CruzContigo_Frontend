//
//  DirectorioCruzRojaView.swift
//  CruzContigo
//

import SwiftUI

struct DirectorioCruzRojaView: View {
    enum Seccion: String, CaseIterable, Identifiable {
        case sedes = "Sedes"
        case servicios = "Servicios"

        var id: String { rawValue }
    }

    @Environment(\.openURL) private var openURL
    @State private var seccion: Seccion = .sedes
    @State private var llamada: LlamadaCruzRoja?

    var body: some View {
        PantallaCruzRoja(etiqueta: "DIRECTORIO Y DONACIONES", llamada: $llamada) {
            Button {
                llamada = LlamadaCruzRoja(nombre: "Urgencias de Cruz Roja", telefono: DirectorioCruzRoja.urgencias)
            } label: {
                HStack(spacing: 14) {
                    Image(systemName: "phone.fill")
                        .font(.app(.title3))
                        .accessibilityHidden(true)
                    VStack(alignment: .leading, spacing: 2) {
                        Text("Urgencias las 24 horas")
                            .font(.app(.headline))
                        Text(DirectorioCruzRoja.urgencias)
                            .font(.app(.subheadline))
                    }
                    Spacer()
                }
                .foregroundColor(.white)
                .padding(16)
                .background(RoundedRectangle(cornerRadius: 18).fill(Color.brandRed))
            }
            .accessibilityHint("Llama a la línea de urgencias de Cruz Roja")

            Picker("Sección", selection: $seccion) {
                ForEach(Seccion.allCases) { Text($0.rawValue).tag($0) }
            }
            .pickerStyle(.segmented)

            switch seccion {
            case .sedes: sedes
            case .servicios: servicios
            }

            VStack(spacing: 12) {
                if let donativos = DirectorioCruzRoja.donativos {
                    PrimaryButton(title: "Donar en el sitio oficial") { openURL(donativos) }
                }
                if let sitio = DirectorioCruzRoja.sitio {
                    Link("Visitar cruzrojanuevoleon.org", destination: sitio)
                        .font(.app(.subheadline).weight(.semibold))
                        .foregroundColor(.brandRed)
                        .frame(minHeight: 44)
                }
            }
            .frame(maxWidth: .infinity)
        }
    }

    private var sedes: some View {
        VStack(spacing: 12) {
            ForEach(DirectorioCruzRoja.sedes) { sede in
                TarjetaCruzRoja {
                    VStack(alignment: .leading, spacing: 8) {
                        Text(sede.nombre)
                            .font(.app(.headline))
                        Label(sede.direccion, systemImage: "mappin.and.ellipse")
                            .font(.app(.subheadline))
                        Label(sede.horario, systemImage: "clock")
                            .font(.app(.caption))
                            .foregroundColor(.textoSuave)
                        HStack(spacing: 10) {
                            if let telefono = sede.telefono {
                                BotonContactoCruzRoja(titulo: telefono, icono: "phone") {
                                    llamada = LlamadaCruzRoja(nombre: "Cruz Roja \(sede.nombre)", telefono: telefono)
                                }
                            }
                            if let urgencias = sede.urgencias, urgencias != DirectorioCruzRoja.urgencias {
                                BotonContactoCruzRoja(titulo: "Urgencias", icono: "cross.case") {
                                    llamada = LlamadaCruzRoja(nombre: "Urgencias de \(sede.nombre)", telefono: urgencias)
                                }
                            }
                            if let mapa = URL(string: "https://maps.apple.com/?q=\(sede.direccion.addingPercentEncoding(withAllowedCharacters: .urlQueryAllowed) ?? "")") {
                                BotonContactoCruzRoja(titulo: "Mapa", icono: "map") { openURL(mapa) }
                            }
                        }
                    }
                }
            }
        }
    }

    private var servicios: some View {
        VStack(spacing: 12) {
            ForEach(DirectorioCruzRoja.servicios) { servicio in
                TarjetaCruzRoja {
                    HStack(alignment: .top, spacing: 14) {
                        Image(systemName: servicio.icono)
                            .font(.app(.title3))
                            .foregroundColor(.brandRed)
                            .frame(width: 32)
                            .accessibilityHidden(true)
                        VStack(alignment: .leading, spacing: 4) {
                            Text(servicio.nombre)
                                .font(.app(.headline))
                            Text(servicio.detalle)
                                .font(.app(.subheadline))
                                .foregroundColor(.textoSuave)
                        }
                    }
                }
            }
        }
    }
}

struct LlamadaCruzRoja: Identifiable {
    let nombre: String
    let telefono: String
    var id: String { nombre + telefono }
}

struct PantallaCruzRoja<Content: View>: View {
    let etiqueta: String
    @Binding var llamada: LlamadaCruzRoja?
    @ViewBuilder let content: Content

    @Environment(\.dismiss) private var dismiss
    @Environment(\.openURL) private var openURL

    var body: some View {
        VStack(spacing: 0) {
            HStack {
                BrandBackButton { dismiss() }
                Spacer()
            }
            .padding(.horizontal, 24)
            .padding(.top, 12)

            ScrollView {
                VStack(alignment: .leading, spacing: 20) {
                    VStack(alignment: .leading, spacing: 8) {
                        Text(etiqueta)
                            .font(.app(.caption))
                            .fontWeight(.bold)
                            .foregroundColor(.brandRed)
                        Text("Cruz Roja Nuevo León")
                            .font(.app(.largeTitle).weight(.bold))
                            .accessibilityAddTraits(.isHeader)
                    }

                    AvisoVerificacionCruzRoja(verificacion: DirectorioCruzRoja.verificacion)

                    content
                }
                .padding(.horizontal, 24)
                .padding(.top, 8)
                .padding(.bottom, 32)
            }
        }
        .tint(.brandRed)
        .confirmationDialog(
            "¿Llamar a \(llamada?.nombre ?? "")?",
            isPresented: Binding(get: { llamada != nil }, set: { if !$0 { llamada = nil } }),
            titleVisibility: .visible,
            presenting: llamada
        ) { llamada in
            Button("Llamar al \(llamada.telefono)") {
                if let url = URL(string: "tel://\(llamada.telefono.filter(\.isNumber))") {
                    openURL(url)
                }
            }
            Button("Cancelar", role: .cancel) {}
        }
    }
}

struct AvisoVerificacionCruzRoja: View {
    let verificacion: VerificacionCruzRoja

    var body: some View {
        HStack(alignment: .top, spacing: 12) {
            Image(systemName: verificacion.esValidada ? "checkmark.seal.fill" : "info.circle.fill")
                .font(.app(.title3))
                .foregroundColor(.brandRed)
                .accessibilityHidden(true)
            VStack(alignment: .leading, spacing: 4) {
                Text(verificacion.titulo)
                    .font(.app(.headline))
                Text(verificacion.detalle)
                    .font(.app(.subheadline))
                    .foregroundColor(.textoSuave)
            }
            Spacer(minLength: 0)
        }
        .padding(16)
        .background(RoundedRectangle(cornerRadius: 18).fill(Color.tintaSuave))
        .accessibilityElement(children: .combine)
    }
}

struct TarjetaCruzRoja<Content: View>: View {
    @ViewBuilder let content: Content

    var body: some View {
        content
            .padding(16)
            .frame(maxWidth: .infinity, alignment: .leading)
            .tarjetaBorde()
            .accessibilityElement(children: .contain)
    }
}

struct BotonContactoCruzRoja: View {
    let titulo: String
    let icono: String
    let accion: () -> Void

    var body: some View {
        Button(action: accion) {
            Label(titulo, systemImage: icono)
                .font(.app(.caption).weight(.bold))
                .lineLimit(1)
                .foregroundColor(.brandRed)
                .padding(.horizontal, 12)
                .frame(minHeight: 44)
                .background(Capsule().fill(Color.tintaSuave))
        }
        .buttonStyle(.plain)
    }
}
