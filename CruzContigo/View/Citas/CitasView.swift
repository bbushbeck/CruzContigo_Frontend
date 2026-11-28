import SwiftUI

struct CitasView: View {
    @StateObject private var model: CitasViewModel
    @Environment(\.dismiss) private var dismiss
    @State private var formulario: Formulario?
    @State private var mensajeOperacion: String?

    private struct Formulario: Identifiable {
        let id = UUID()
        var cita: Cita? = nil
    }

    init(familiarID: UUID, nombreFamiliar: String, service: CitasService = CitasService()) {
        _model = StateObject(wrappedValue: CitasViewModel(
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
                    Text("Citas médicas")
                        .font(.app(.title2).bold())
                        .accessibilityAddTraits(.isHeader)
                    Text(model.nombreFamiliar)
                        .font(.app(.subheadline))
                        .foregroundStyle(Color.textoSuave)

                    if model.isLoading && model.citas.isEmpty {
                        ProgressView("Cargando citas…")
                    } else if let error = model.errorMessage {
                        EstadoErrorView(mensaje: error) {
                            Task { await model.load() }
                        }
                    } else if model.citas.isEmpty {
                        ContentUnavailableView("Sin citas", systemImage: "calendar")
                    }

                    ForEach(model.citas) { cita in
                        fila(cita)
                    }

                    Button {
                        formulario = Formulario()
                    } label: {
                        Label("Agregar cita", systemImage: "plus")
                            .frame(maxWidth: .infinity, minHeight: 44)
                    }
                    .buttonStyle(.borderedProminent)
                    .disabled(model.guardando || model.isLoading)
                }
                .padding()
            }
            .refreshable { await model.load() }
        }
        .task { await model.load() }
        .sheet(item: $formulario) { formulario in
            EditorCitaView(cita: formulario.cita) { datos in
                await model.save(datos, id: formulario.cita?.id)
            }
        }
        .alert("No se pudo guardar", isPresented: Binding(
            get: { mensajeOperacion != nil }, set: { if !$0 { mensajeOperacion = nil } }
        )) {
            Button("Aceptar", role: .cancel) {}
        } message: {
            Text(mensajeOperacion ?? "")
        }
    }

    private func fila(_ cita: Cita) -> some View {
        Button {
            formulario = Formulario(cita: cita)
        } label: {
            HStack(spacing: 12) {
                VStack(alignment: .leading, spacing: 5) {
                    Text(cita.especialista)
                        .font(.app(.subheadline).bold())
                    if let especialidad = cita.especialidad, !especialidad.isEmpty {
                        Text(especialidad)
                            .font(.app(.caption))
                            .foregroundStyle(Color.textoSuave)
                    }
                    if let lugar = cita.lugar, !lugar.isEmpty {
                        Text(lugar)
                            .font(.app(.caption))
                            .foregroundStyle(Color.textoSuave)
                    }
                    if let notas = cita.notas, !notas.isEmpty {
                        Text("Notas: \(notas)")
                            .font(.app(.caption))
                            .foregroundStyle(Color.textoSuave)
                            .lineLimit(2)
                    }
                    Text(cita.fechaCorta)
                        .font(.app(.caption))
                        .foregroundStyle(Color.brandRed)
                }
                Spacer()
                if cita.yaPaso {
                    Text("Pasada")
                        .font(.app(.caption))
                        .foregroundStyle(Color.textoSuave)
                }
            }
            .padding(12)
            .background(Color.tintaSuave, in: RoundedRectangle(cornerRadius: 15))
        }
        .buttonStyle(.plain)
        .disabled(model.guardando || model.isLoading)
        .accessibilityLabel("Editar cita con \(cita.especialista)")
    }
}
