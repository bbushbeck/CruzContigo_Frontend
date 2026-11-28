import SwiftUI

struct EditorCitaView: View {
    @Environment(\.dismiss) private var dismiss

    let cita: Cita?
    let onGuardar: (DatosCita) async -> String?
    @State private var especialista: String
    @State private var especialidad: String
    @State private var lugar: String
    @State private var fechaHora: Date
    @State private var notas: String
    @State private var guardando = false
    @State private var error: String?

    init(cita: Cita?, onGuardar: @escaping (DatosCita) async -> String?) {
        self.cita = cita
        self.onGuardar = onGuardar
        _especialista = State(initialValue: cita?.especialista ?? "")
        _especialidad = State(initialValue: cita?.especialidad ?? "")
        _lugar = State(initialValue: cita?.lugar ?? "")
        _fechaHora = State(initialValue: cita?.fechaHora ?? Date().addingTimeInterval(3600))
        _notas = State(initialValue: cita?.notas ?? "")
    }

    var body: some View {
        NavigationStack {
            Form {
                TextField("Especialista", text: $especialista)
                TextField("Especialidad (opcional)", text: $especialidad)
                TextField("Lugar (opcional)", text: $lugar)
                if let cita {
                    DatePicker("Fecha y hora", selection: $fechaHora, in: min(cita.fechaHora, .now)...)
                } else {
                    DatePicker("Fecha y hora", selection: $fechaHora, in: Date.now...)
                }
                if cita != nil {
                    Section("Notas posteriores a la cita") {
                        TextEditor(text: $notas)
                            .frame(minHeight: 80)
                    }
                }
                if let error {
                    Text(error).foregroundStyle(Color.brandRed)
                }
            }
            .disabled(guardando)
            .navigationTitle(cita == nil ? "Nueva cita" : "Editar cita")
            .toolbar {
                ToolbarItem(placement: .cancellationAction) {
                    Button("Cancelar") { dismiss() }.disabled(guardando)
                }
                ToolbarItem(placement: .confirmationAction) {
                    Button("Guardar") {
                        Task { await guardar() }
                    }
                    .disabled(guardando || especialistaLimpio.isEmpty || especialistaLimpio.count > 120)
                }
            }
        }
        .interactiveDismissDisabled(guardando)
        .tint(.brandRed)
    }

    private var especialistaLimpio: String {
        especialista.trimmingCharacters(in: .whitespacesAndNewlines)
    }

    private func recortar(_ texto: String) -> String? {
        let limpio = texto.trimmingCharacters(in: .whitespacesAndNewlines)
        return limpio.isEmpty ? nil : limpio
    }

    private func guardar() async {
        guard !guardando else { return }
        guardando = true
        error = nil
        defer { guardando = false }
        let mensaje = await onGuardar(DatosCita(
            especialista: especialistaLimpio,
            especialidad: recortar(especialidad),
            lugar: recortar(lugar),
            fechaHora: fechaHora,
            notas: recortar(notas)
        ))
        if let mensaje {
            error = mensaje
        } else {
            dismiss()
        }
    }
}
