import SwiftUI

struct AlertasView: View {
    let familiarID: UUID
    let puedeAtender: Bool
    var service = AlertasAyudaService()

    @Environment(\.dismiss) private var dismiss
    @State private var alertas: [AlertaAyuda] = []
    @State private var cargando = false
    @State private var error: String?
    @State private var atendiendo: UUID?
    @State private var mensajeOperacion: String?

    var body: some View {
        VStack(spacing: 0) {
            HStack {
                BrandBackButton { dismiss() }
                Spacer()
            }
            .padding(.horizontal, 24)
            .padding(.top, 12)

            ScrollView {
                VStack(alignment: .leading, spacing: 16) {
                    Text("Historial de alertas")
                        .font(.app(.title2).bold())
                        .accessibilityAddTraits(.isHeader)
                    Text("Cada vez que alguien de la red pide ayuda desde la app queda registrado aquí.")
                        .font(.app(.subheadline))
                        .foregroundStyle(Color.textoSuave)

                    if cargando && alertas.isEmpty {
                        ProgressView("Cargando alertas…")
                    } else if let error {
                        EstadoErrorView(mensaje: error) {
                            Task { await cargar() }
                        }
                    } else if alertas.isEmpty {
                        ContentUnavailableView(
                            "Sin alertas",
                            systemImage: "checkmark.shield",
                            description: Text("Aquí aparecerán las solicitudes de ayuda.")
                        )
                    }

                    ForEach(alertas) { alerta in
                        fila(alerta)
                    }
                }
                .padding()
            }
            .refreshable { await cargar() }
        }
        .task { await cargar() }
        .alert("No se pudo actualizar", isPresented: Binding(
            get: { mensajeOperacion != nil }, set: { if !$0 { mensajeOperacion = nil } }
        )) {
            Button("Aceptar", role: .cancel) {}
        } message: {
            Text(mensajeOperacion ?? "")
        }
        .tint(.brandRed)
    }

    private func fila(_ alerta: AlertaAyuda) -> some View {
        HStack(alignment: .top, spacing: 12) {
            Image(systemName: alerta.estado == .atendida ? "checkmark.circle.fill" : "exclamationmark.bubble.fill")
                .icono(.mediano)
                .foregroundStyle(alerta.estado == .atendida ? Color.green : Color.brandRed)
                .frame(width: 44, height: 44)
                .accessibilityHidden(true)

            VStack(alignment: .leading, spacing: 5) {
                Text(alerta.esTuya ? "Tú pediste ayuda" : "\(alerta.creadaPor) pidió ayuda")
                    .font(.app(.subheadline).bold())
                Text(alerta.canal.descripcion)
                    .font(.app(.caption))
                    .foregroundStyle(Color.textoSuave)
                Text(alerta.creadaEn.formatted(.dateTime.weekday(.abbreviated).day().month().hour().minute().locale(Locale(identifier: "es_MX"))))
                    .font(.app(.caption))
                    .foregroundStyle(Color.brandRed)
                if alerta.estado == .atendida, let quien = alerta.atendidaPor {
                    Text(textoAtendida(quien, en: alerta.atendidaEn))
                        .font(.app(.caption).weight(.semibold))
                } else {
                    Text(alerta.estado.titulo)
                        .font(.app(.caption).weight(.semibold))
                }
                if alerta.estado == .enviada && puedeAtender && !alerta.esTuya {
                    Button {
                        Task { await atender(alerta) }
                    } label: {
                        if atendiendo == alerta.id {
                            ProgressView()
                        } else {
                            Label("Confirmar recepción", systemImage: "checkmark")
                        }
                    }
                    .buttonStyle(.bordered)
                    .frame(minHeight: 44)
                    .disabled(atendiendo != nil)
                }
            }
            Spacer(minLength: 0)
        }
        .padding(12)
        .background(Color.tintaSuave, in: RoundedRectangle(cornerRadius: 15))
    }

    private func textoAtendida(_ quien: String, en fecha: Date?) -> String {
        guard let fecha else { return "Recepción confirmada por \(quien)" }
        let hora = fecha.formatted(.dateTime.hour().minute().locale(Locale(identifier: "es_MX")))
        return "Recepción confirmada por \(quien) a las \(hora)"
    }

    private func cargar() async {
        guard !cargando else { return }
        cargando = true
        error = nil
        defer { cargando = false }
        do {
            let lista = try await service.listar(familiarID: familiarID)
            withAnimation { alertas = lista }
        } catch {
            guard !Task.isCancelled else { return }
            alertas = []
            self.error = "No se pudieron cargar las alertas: \(error.localizedDescription)"
        }
    }

    private func atender(_ alerta: AlertaAyuda) async {
        guard atendiendo == nil else { return }
        atendiendo = alerta.id
        defer { atendiendo = nil }
        do {
            let actualizada = try await service.atender(alerta)
            withAnimation {
                if let indice = alertas.firstIndex(where: { $0.id == actualizada.id }) {
                    alertas[indice] = actualizada
                }
            }
            await AvisosRed.compartidos.actualizar()
        } catch {
            mensajeOperacion = "No pudimos confirmar el cambio: \(error.localizedDescription)"
            alertas = []
            await cargar()
        }
    }
}
