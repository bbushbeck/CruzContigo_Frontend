import SwiftUI

struct EditorTareaView: View {
    @Environment(\.dismiss) private var dismiss

    let tarea: Tarea?
    let responsables: [ResponsableTarea]
    let onGuardar: (DatosTarea) async -> String?
    @State private var datos: DatosTarea
    @State private var detalle: String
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
        _detalle = State(initialValue: tarea?.detalle ?? "")
        _tieneFin = State(initialValue: tarea?.fin != nil)
        _fin = State(initialValue: tarea?.fin ?? inicio.addingTimeInterval(4 * 3600))
    }

    private var resultado: DatosTarea {
        var copia = datos
        copia.titulo = datos.titulo.trimmingCharacters(in: .whitespacesAndNewlines)
        let limpio = detalle.trimmingCharacters(in: .whitespacesAndNewlines)
        copia.detalle = limpio.isEmpty ? nil : limpio
        copia.fin = (tieneFin || datos.tipo == .turno) ? fin : nil
        return copia
    }

    var body: some View {
        NavigationStack {
            Form {
                Picker("Tipo", selection: $datos.tipo) {
                    ForEach(TipoTarea.allCases) { tipo in
                        Text(tipo.titulo).tag(tipo)
                    }
                }
                .pickerStyle(.segmented)
                TextField(datos.tipo == .turno ? "Turno (ej. Noche con papá)" : "Tarea (ej. Bañar a mamá)", text: $datos.titulo)
                TextField("Detalle (opcional)", text: $detalle, axis: .vertical)

                Section("Responsable") {
                    Picker("Responsable", selection: $datos.responsableID) {
                        Text("Sin asignar").tag(UUID?.none)
                        ForEach(responsables) { responsable in
                            Text(responsable.nombre).tag(Optional(responsable.id))
                        }
                    }
                }

                Section("Horario") {
                    DatePicker(datos.tipo == .turno ? "Inicio del turno" : "Fecha y hora", selection: $datos.inicio)
                    if datos.tipo == .tarea {
                        Toggle("Tiene hora de fin", isOn: $tieneFin)
                    }
                    if tieneFin || datos.tipo == .turno {
                        DatePicker("Fin", selection: $fin, in: datos.inicio.addingTimeInterval(60)...)
                    }
                }

                if tarea != nil {
                    Picker("Estado", selection: $datos.estado) {
                        ForEach(EstadoTarea.allCases) { estado in
                            Text(estado.titulo).tag(estado)
                        }
                    }
                }

                if let error {
                    Text(error).foregroundStyle(Color.brandRed)
                }
            }
            .disabled(guardando)
            .navigationTitle(tarea == nil ? "Asignar" : "Editar")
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
