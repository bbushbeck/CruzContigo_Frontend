import SwiftUI

struct AlertasView: View {
    @StateObject private var model: AlertasViewModel
    @Environment(\.dismiss) private var dismiss
    @Environment(\.openURL) private var openURL
    @State private var mensajeOperacion: String?

    init(familiarID: UUID, nombreFamiliar: String, service: AlertasAyudaService = AlertasAyudaService()) {
        _model = StateObject(wrappedValue: AlertasViewModel(
            service: service, familiarID: familiarID, nombreFamiliar: nombreFamiliar
        ))
    }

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
                    Text("Historial de alertas")
                        .font(.app(.title2).bold())
                        .accessibilityAddTraits(.isHeader)
                    Text(model.nombreFamiliar)
                        .font(.app(.subheadline))
                        .foregroundStyle(Color.textoSuave)

                    if model.isLoading && model.alertas.isEmpty {
                        ProgressView("Cargando alertas…")
                    } else if let error = model.errorMessage {
                        EstadoErrorView(mensaje: error) {
                            Task { await model.load() }
                        }
                    } else if model.alertas.isEmpty {
                        ContentUnavailableView(
                            "Sin alertas",
                            systemImage: "checkmark.shield",
                            description: Text("Aquí aparecerán las solicitudes de ayuda y quién las atendió.")
                        )
                    }

                    ForEach(model.alertas) { alerta in
                        fila(alerta)
                    }
                }
                .padding()
            }
            .refreshable { await model.load() }
        }
        .task { await model.load() }
        .alert("No se pudo marcar como atendida", isPresented: Binding(
            get: { mensajeOperacion != nil }, set: { if !$0 { mensajeOperacion = nil } }
        )) {
            Button("Aceptar", role: .cancel) {}
        } message: {
            Text(mensajeOperacion ?? "")
        }
        .tint(.brandRed)
    }

    private func fecha(_ fecha: Date) -> String {
        fecha.formatted(.dateTime.day().month().hour().minute().locale(Locale(identifier: "es_MX")))
    }

    private func fila(_ alerta: AlertaAyuda) -> some View {
        VStack(alignment: .leading, spacing: 8) {
            HStack {
                Label(alerta.estado == .atendida ? "Atendida" : "Sin atender",
                      systemImage: alerta.estado == .atendida ? "checkmark.circle.fill" : "exclamationmark.circle.fill")
                    .font(.app(.caption).weight(.bold))
                    .foregroundStyle(alerta.estado == .atendida ? Color.green : Color.brandRed)
                Spacer()
                Text(fecha(alerta.creadaEn))
                    .font(.app(.caption))
                    .foregroundStyle(Color.textoSuave)
            }
            Text(alerta.esTuya ? "Pediste ayuda" : "\(alerta.creadaPor) pidió ayuda")
                .font(.app(.headline))
            Text(alerta.detalle.map { "\(alerta.destino.descripcion): \($0)" } ?? alerta.destino.descripcion)
                .font(.app(.subheadline))
                .foregroundStyle(Color.textoSuave)
            if let atendidaPor = alerta.atendidaPor {
                Text("Atendió: \(atendidaPor)\(alerta.atendidaEn.map { " · \(fecha($0))" } ?? "")")
                    .font(.app(.caption))
                    .foregroundStyle(Color.textoSuave)
            }
            HStack(spacing: 10) {
                if let mapa = alerta.ubicacion?.enlaceMapa {
                    Button {
                        openURL(mapa)
                    } label: {
                        Label("Ver ubicación", systemImage: "mappin.and.ellipse")
                            .frame(minHeight: 44)
                    }
                    .buttonStyle(.bordered)
                }
                if alerta.estado == .enviada && !alerta.esTuya {
                    Button {
                        Task { mensajeOperacion = await model.atender(alerta) }
                    } label: {
                        Label("La atiendo yo", systemImage: "hand.raised.fill")
                            .frame(minHeight: 44)
                    }
                    .buttonStyle(.borderedProminent)
                    .disabled(model.atendiendo != nil)
                }
            }
        }
        .padding(12)
        .background(Color.tintaSuave, in: RoundedRectangle(cornerRadius: 15))
        .accessibilityElement(children: .contain)
    }
}
