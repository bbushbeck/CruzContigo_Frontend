import SwiftUI

struct EditorTareaView: View {
    @Environment(\.dismiss) private var dismiss

    let tarea: Tarea?
    let responsables: [ResponsableTarea]
    let onGuardar: (DatosTarea) async -> String?
    @State private var datos: DatosTarea
    @State private var tieneFin: Bool
    @State private var fin: Date
    @State private var guardando = false
    @State private var error: String?

    init(tarea: Tarea?, responsables: [ResponsableTarea], onGuardar: @escaping (DatosTarea) async -> String?) {
        self.tarea = tarea
        self.responsables = responsables
        self.onGuardar = onGuardar
        let inicio = tarea?.inicio ?? Date().addingTimeInterval(3600)
        _datos = State(initialValue: tarea?.datos ?? DatosTarea(titulo: "", inicio: inicio))
        _tieneFin = State(initialValue: tarea?.fin != nil)
        _fin = State(initialValue: tarea?.fin ?? inicio.addingTimeInterval(3600))
    }

    private var resultado: DatosTarea {
        var copia = datos
        copia.titulo = datos.titulo.trimmingCharacters(in: .whitespacesAndNewlines)
        copia.fin = tieneFin ? fin : nil
        return copia
    }

    private var responsablesDisponibles: [ResponsableTarea] {
        guard let actual = tarea?.responsableID, let nombre = tarea?.responsable,
              !responsables.contains(where: { $0.id == actual }) else { return responsables }
        return responsables + [ResponsableTarea(id: actual, nombre: nombre)]
    }

    var body: some View {
        NavigationStack {
            Form {
                Section {
                    TextField("Qué hay que hacer (ej. Baño de la mañana)", text: $datos.titulo)
                    Picker("Tipo", selection: $datos.tipo) {
                        ForEach(TipoTarea.allCases) { tipo in
                            Label(tipo.titulo, systemImage: tipo.icono).tag(tipo)
                        }
                    }
                }

                Section("Responsable") {
                    Picker("Responsable", selection: $datos.responsableID) {
                        Text("Sin asignar").tag(UUID?.none)
                        ForEach(responsablesDisponibles) { responsable in
                            Text(responsable.nombre).tag(Optional(responsable.id))
                        }
                    }
                }

                Section {
                    DatePicker("Inicio", selection: $datos.inicio)
                    Toggle("Es un turno con hora de fin", isOn: $tieneFin)
                    if tieneFin {
                        DatePicker("Fin", selection: $fin, in: datos.inicio.addingTimeInterval(60)...)
                    }
                } header: {
                    Text("Horario")
                } footer: {
                    Text("La persona responsable verá esta tarea en su app y podrá marcar cómo va.")
                }

                if let error {
                    Text(error).foregroundStyle(Color.brandRed)
                }
            }
            .disabled(guardando)
            .navigationTitle(tarea == nil ? "Asignar" : "Editar")
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .cancellationAction) {
                    Button("Cancelar") { dismiss() }.disabled(guardando)
                }
                ToolbarItem(placement: .confirmationAction) {
                    Button("Guardar") {
                        Task { await guardar() }
                    }
                    .disabled(guardando || !resultado.esValida)
                }
            }
        }
        .interactiveDismissDisabled(guardando)
        .tint(.brandRed)
    }

    private func guardar() async {
        guard !guardando else { return }
        guardando = true
        error = nil
        defer { guardando = false }
        if let mensaje = await onGuardar(resultado) {
            error = mensaje
        } else {
            dismiss()
        }
    }
}
