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
    @State private var tomasDeHoy: [TomaDelDia] = []
    @State private var registrandoToma = false
    @State private var errorToma: String?
    @State private var errorCarga: String?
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
                        LabeledContent("Dosis disponibles", value: medication.stock ?? "No registradas")
                        if let dias = medication.diasRestantesTexto {
                            LabeledContent("Tratamiento", value: dias)
                        }
                        if medication.necesitaResurtido {
                            Label("Quedan pocos días de tratamiento. Conviene resurtirlo.", systemImage: "exclamationmark.triangle.fill")
                                .foregroundStyle(.orange)
                        }
                        LabeledContent("Umbral de resurtido", value: "\(medication.refillThresholdDays) días")
                    }
                    // HU-18: marcar la toma como tomada, omitida o pospuesta.
                    if medication.horarios.isEmpty {
                        Section("Registrar toma") {
                            botonesToma(medication: medication, programadaPara: nil, sinPosponer: false)
                        }
                    } else {
                        Section {
                            if tomasDeHoy.isEmpty {
                                Text("No hay tomas programadas para hoy")
                                    .foregroundStyle(Color.textoSuave)
                            }
                            ForEach(tomasDeHoy) { toma in
                                filaTomaDelDia(toma, medication: medication)
                            }
                        } header: {
                            Text("Tomas de hoy")
                        } footer: {
                            Text("Toda la red ve estos registros. Si una toma no se registra en \(medication.missedMarginMinutes ?? 30) minutos, se avisa a los demás.")
                        }
                    }
                    Section("Historial de tomas") {
                        if let errorCarga {
                            Text(errorCarga)
                                .foregroundStyle(Color.textoSuave)
                        }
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
                .task(id: medication.id) {
                    await cargarHistorial(medication: medication)
                    while !Task.isCancelled {
                        try? await Task.sleep(for: .seconds(30))
                        guard !Task.isCancelled else { return }
                        await cargarHistorial(medication: medication, pasiva: true)
                    }
                }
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

    private func botonesToma(medication: Medication, programadaPara: Date?, sinPosponer: Bool) -> some View {
        HStack(spacing: 8) {
            ForEach(EstadoToma.allCases.filter { !(sinPosponer && $0 == .pospuesta) }) { estado in
                Button(estado.titulo) {
                    Task { await registrar(estado, medication: medication, programadaPara: programadaPara) }
                }
                .buttonStyle(.bordered)
                .tint(colorEstado(estado))
                .disabled(registrandoToma)
            }
        }
        .frame(maxWidth: .infinity)
    }

    private func filaTomaDelDia(_ toma: TomaDelDia, medication: Medication) -> some View {
        VStack(alignment: .leading, spacing: 8) {
            HStack {
                Text(toma.hora)
                    .font(.app(.headline))
                Spacer()
                Label(toma.estado.titulo, systemImage: toma.estado.icono)
                    .foregroundStyle(colorAgenda(toma.estado))
            }
            if let detalle = toma.detalle {
                Text(detalle)
                    .font(.app(.caption))
                    .foregroundStyle(Color.textoSuave)
            }
            if !toma.estado.registrada {
                botonesToma(medication: medication, programadaPara: toma.programadaPara, sinPosponer: toma.estado == .pospuesta)
            }
        }
        .padding(.vertical, 4)
    }

    private func registrar(_ estado: EstadoToma, medication: Medication, programadaPara: Date?) async {
        guard !registrandoToma else { return }
        registrandoToma = true
        defer { registrandoToma = false }
        do {
            _ = try await servicioTomas.registrar(
                familiarID: medication.recipientID, medicamentoID: medication.id,
                datos: DatosToma(estado: estado, programadaPara: programadaPara)
            )
        } catch {
            errorToma = error.localizedDescription
        }
        await cargarHistorial(medication: medication)
        await model.load(for: medication.recipientID)
        await AvisosRed.compartidos.actualizar()
    }

    private func cargarHistorial(medication inicial: Medication, pasiva: Bool = false) async {
        let medication = self.medication ?? inicial
        do {
            tomas = try await servicioTomas.historial(
                familiarID: medication.recipientID, medicamentoID: medication.id, pasiva: pasiva
            )
            if !medication.horarios.isEmpty {
                tomasDeHoy = try await servicioTomas.hoy(
                    familiarID: medication.recipientID, medicamentoID: medication.id, pasiva: pasiva
                )
            }
            errorCarga = nil
        } catch {
            errorCarga = "No se pudieron actualizar las tomas: \(error.localizedDescription)"
        }
    }

    private func colorAgenda(_ estado: EstadoAgenda) -> Color {
        switch estado {
        case .tomada: .green
        case .omitida, .sinRegistrar: .red
        case .pospuesta: .orange
        case .pendiente: Color.textoSuave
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
