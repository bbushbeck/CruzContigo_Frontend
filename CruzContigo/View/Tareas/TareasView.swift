import SwiftUI

struct TareasView: View {
    @StateObject private var model: TareasViewModel
    @Environment(\.dismiss) private var dismiss
    @State private var formulario: Formulario?
    @State private var porEliminar: Tarea?
    @State private var mensajeOperacion: String?

    private struct Formulario: Identifiable {
        let id = UUID()
        var tarea: Tarea? = nil
    }

    init(familiarID: UUID, nombreFamiliar: String, service: TareasService = TareasService()) {
        _model = StateObject(wrappedValue: TareasViewModel(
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
                    Text("Tareas y turnos")
                        .font(.app(.title2).bold())
                        .accessibilityAddTraits(.isHeader)
                    Text(model.nombreFamiliar)
                        .font(.app(.subheadline))
                        .foregroundStyle(Color.textoSuave)

                    if model.isLoading && model.tareas.isEmpty {
                        ProgressView("Cargando tareas…")
                    } else if let error = model.errorMessage {
                        EstadoErrorView(mensaje: error) {
                            Task { await model.load() }
                        }
                    } else if model.tareas.isEmpty {
                        ContentUnavailableView(
                            "Sin tareas",
                            systemImage: "checklist",
                            description: Text(model.puedeEditar
                                              ? "Asigna tareas o turnos a quienes forman la red de cuidado."
                                              : "Aquí verás las tareas y turnos que te asignen.")
                        )
                    }

                    if !model.pendientes.isEmpty {
                        Text("Por hacer")
                            .font(.app(.headline))
                            .accessibilityAddTraits(.isHeader)
                        ForEach(model.pendientes) { tarea in
                            fila(tarea)
                        }
                    }

                    if !model.cerradas.isEmpty {
                        Text("Terminadas")
                            .font(.app(.headline))
                            .accessibilityAddTraits(.isHeader)
                        ForEach(model.cerradas) { tarea in
                            fila(tarea)
                        }
                    }

                    if model.puedeEditar {
                        Button {
                            formulario = Formulario()
                        } label: {
                            Label("Asignar tarea o turno", systemImage: "plus")
                                .frame(maxWidth: .infinity, minHeight: 44)
                        }
                        .buttonStyle(.borderedProminent)
                        .disabled(model.guardando || model.isLoading)
                    }
                }
                .padding()
            }
            .refreshable { await model.load() }
        }
        .task { await model.load() }
        .sheet(item: $formulario) { formulario in
            EditorTareaView(tarea: formulario.tarea, responsables: model.responsables) { datos in
                await model.save(datos, id: formulario.tarea?.id)
            }
        }
        .confirmationDialog(
            "Eliminar tarea",
            isPresented: Binding(get: { porEliminar != nil }, set: { if !$0 { porEliminar = nil } }),
            titleVisibility: .visible,
            presenting: porEliminar
        ) { tarea in
            Button("Eliminar", role: .destructive) {
                Task { mensajeOperacion = await model.delete(tarea) }
            }
        } message: { tarea in
            Text(tarea.titulo)
        }
        .alert("No se pudo actualizar", isPresented: Binding(
            get: { mensajeOperacion != nil }, set: { if !$0 { mensajeOperacion = nil } }
        )) {
            Button("Aceptar", role: .cancel) {}
        } message: {
            Text(mensajeOperacion ?? "")
        }
        .tint(.brandRed)
    }

    private func fila(_ tarea: Tarea) -> some View {
        HStack(alignment: .top, spacing: 12) {
            Button {
                Task { mensajeOperacion = await model.avanzar(tarea) }
            } label: {
                Image(systemName: tarea.estado.icono)
                    .icono(.mediano)
                    .foregroundStyle(tarea.estado == .completada ? Color.green : (tarea.estado == .cancelada ? Color.textoSuave : Color.brandRed))
                    .frame(width: 44, height: 44)
            }
            .buttonStyle(.plain)
            .disabled(!model.puedeCambiarEstado(tarea) || model.guardando)
            .accessibilityLabel("Estado: \(tarea.estado.titulo)")
            .accessibilityHint(model.puedeCambiarEstado(tarea) ? "Cambia a \(tarea.estado.siguiente.titulo)" : "")

            VStack(alignment: .leading, spacing: 5) {
                Label(tarea.tipo.titulo, systemImage: tarea.tipo.icono)
                    .font(.app(.caption).weight(.semibold))
                    .foregroundStyle(Color.textoSuave)
                Text(tarea.titulo)
                    .font(.app(.subheadline).bold())
                    .strikethrough(tarea.estado.cerrada)
                Text(tarea.horario)
                    .font(.app(.caption))
                    .foregroundStyle(Color.brandRed)
                Text(tarea.esMia ? "Responsable: tú" : "Responsable: \(tarea.responsable ?? "sin asignar")")
                    .font(.app(.caption))
                    .foregroundStyle(Color.textoSuave)
                Text(tarea.estado.titulo)
                    .font(.app(.caption).weight(.semibold))
            }
            Spacer(minLength: 0)
            if model.puedeEditar {
                Menu {
                    Button("Editar") { formulario = Formulario(tarea: tarea) }
                    if tarea.estado != .cancelada {
                        Button("Cancelar tarea") {
                            Task { mensajeOperacion = await model.cambiar(tarea, a: .cancelada) }
                        }
                    }
                    Button("Eliminar", role: .destructive) { porEliminar = tarea }
                } label: {
                    Image(systemName: "ellipsis.circle")
                        .frame(width: 44, height: 44)
                }
                .accessibilityLabel("Opciones de \(tarea.titulo)")
            }
        }
        .padding(12)
        .background(Color.tintaSuave, in: RoundedRectangle(cornerRadius: 15))
    }
}
