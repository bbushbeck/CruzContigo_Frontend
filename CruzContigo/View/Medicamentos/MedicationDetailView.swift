import SwiftUI

/// Detalle de un tratamiento, con opciones para editarlo o eliminarlo.
struct MedicationDetailView: View {
    let medicationID: UUID
    @ObservedObject var model: MedicationViewModel
    @State private var showingEdit = false
    @State private var showingDelete = false
    @State private var isDeleting = false
    @State private var deleteError: String?
    /// HU-18: historial de tomas del medicamento.
    @State private var tomas: [Toma] = []
    @State private var registrandoToma = false
    @State private var errorToma: String?
    @Environment(\.dismiss) private var dismiss

    private let servicioTomas = TomaService()

    private var medication: Medication? { model.medications.first { $0.id == medicationID } }

    var body: some View {
        Group {
            if let medication {
                List {
                    Section {
                        Label(medication.name, systemImage: "pills.fill")
                            .font(.app(.title2).bold())
                            .foregroundStyle(MedicalStyle.red)
                        LabeledContent("Estado", value: medication.status.rawValue)
                    }
                    Section("Tratamiento") {
                        LabeledContent("Presentación", value: medication.presentation ?? "No especificada")
                        LabeledContent("Dosis", value: medication.doseLabel)
                        LabeledContent("Frecuencia", value: medication.frequency ?? "No indicada")
                        LabeledContent("Horarios", value: medication.horarios.isEmpty ? "No indicados" : medication.horarios.joined(separator: " · "))
                        LabeledContent("Inicio", value: MedicationDay.label(medication.startDate))
                        if let end = medication.endDate {
                            LabeledContent("Fin", value: MedicationDay.label(end))
                        }
                    }
                    Section("Información adicional") {
                        LabeledContent("Indicación", value: medication.indication ?? "No especificada")
                        LabeledContent("Existencias", value: medication.stock ?? "No registradas")
                        LabeledContent("Umbral de resurtido", value: "\(medication.refillThresholdDays) días")
                    }
                    // HU-18: marcar la toma como tomada, omitida o pospuesta.
                    Section("Registrar toma") {
                        HStack(spacing: 8) {
                            ForEach(EstadoToma.allCases) { estado in
                                Button(estado.titulo) {
                                    Task { await registrar(estado, medication: medication) }
                                }
                                .buttonStyle(.bordered)
                                .tint(colorEstado(estado))
                                .disabled(registrandoToma)
                            }
                        }
                        .frame(maxWidth: .infinity)
                    }
                    Section("Historial de tomas") {
                        if tomas.isEmpty {
                            Text("Sin tomas registradas")
                                .foregroundStyle(Color.textoSuave)
                        } else {
                            ForEach(tomas) { toma in
                                HStack {
                                    Label(toma.estado.titulo, systemImage: iconoEstado(toma.estado))
                                        .foregroundStyle(colorEstado(toma.estado))
                                    Spacer()
                                    VStack(alignment: .trailing, spacing: 2) {
                                        Text(toma.horaCorta)
                                        Text(toma.autor?.isEmpty == false ? toma.autor! : "Alguien de la red")
                                            .font(.app(.caption))
                                            .foregroundStyle(Color.textoSuave)
                                    }
                                }
                            }
                        }
                    }
                    Section {
                        Button("Eliminar medicamento", role: .destructive) { showingDelete = true }
                            .disabled(isDeleting)
                    }
                }
                .scrollContentBackground(.hidden)
                .background(Color.fondoApp)
                .navigationTitle("Detalle")
                .toolbar(.visible, for: .navigationBar)
                .toolbar {
                    Button("Editar") { showingEdit = true }
                        .disabled(isDeleting)
                }
                .task { await cargarHistorial(medication: medication) }
                .refreshable { await cargarHistorial(medication: medication) }
                .sheet(isPresented: $showingEdit) {
                    NavigationStack {
                        MedicationFormView(recipientID: medication.recipientID, model: model, editing: medication)
                    }
                }
                .confirmationDialog("¿Eliminar este medicamento?", isPresented: $showingDelete) {
                    Button("Eliminar", role: .destructive) {
                        isDeleting = true
                        Task {
                            let error = await model.delete(medication)
                            isDeleting = false
                            if let error {
                                deleteError = error
                            } else {
                                dismiss()
                            }
                        }
                    }
                } message: { Text("Esta acción elimina el registro de la lista.") }
                .alert("No se pudo eliminar", isPresented: Binding(
                    get: { deleteError != nil },
                    set: { if !$0 { deleteError = nil } }
                )) {
                    Button("Aceptar", role: .cancel) { deleteError = nil }
                } message: { Text(deleteError ?? "") }
                .alert("No se pudo registrar la toma", isPresented: Binding(
                    get: { errorToma != nil },
                    set: { if !$0 { errorToma = nil } }
                )) {
                    Button("Aceptar", role: .cancel) { errorToma = nil }
                } message: { Text(errorToma ?? "") }
            } else {
                ContentUnavailableView("Medicamento no disponible", systemImage: "pills")
            }
        }
    }

    private func registrar(_ estado: EstadoToma, medication: Medication) async {
        guard !registrandoToma else { return }
        registrandoToma = true
        defer { registrandoToma = false }
        do {
            let toma = try await servicioTomas.registrar(
                familiarID: medication.recipientID, medicamentoID: medication.id,
                datos: DatosToma(estado: estado)
            )
            tomas.insert(toma, at: 0)
        } catch {
            errorToma = error.localizedDescription
        }
    }

    private func cargarHistorial(medication: Medication) async {
        do {
            tomas = try await servicioTomas.historial(
                familiarID: medication.recipientID, medicamentoID: medication.id
            )
        } catch {
            errorToma = error.localizedDescription
        }
    }

    private func colorEstado(_ estado: EstadoToma) -> Color {
        switch estado {
        case .tomada: .green
        case .omitida: .red
        case .pospuesta: .orange
        }
    }

    private func iconoEstado(_ estado: EstadoToma) -> String {
        switch estado {
        case .tomada: "checkmark.circle.fill"
        case .omitida: "xmark.circle.fill"
        case .pospuesta: "clock.fill"
        }
    }
}
