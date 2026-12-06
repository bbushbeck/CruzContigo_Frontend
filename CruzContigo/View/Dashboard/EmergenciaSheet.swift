//
//  EmergenciaSheet.swift
//  CruzContigo
//

import SwiftUI

struct EmergenciaSheet: View {
    let persona: Familiar?
    let abrirModulo: (Modulo) -> Void

    @Environment(\.dismiss) private var dismiss
    @Environment(\.openURL) private var openURL
    @State private var llamadaPendiente: Llamada?
    /// Copias guardadas para cuando la lista de familiares no cargó (por ejemplo, sin red).
    @State private var guardadas: [FichaEmergencia] = []
    @State private var fichaGuardada: FichaEmergencia?
    @State private var avisoRed: AvisoEnviado?
    @State private var ultimaLlamada: Llamada?
    @AppStorage("compartirUbicacionAyuda") private var compartirUbicacion = false

    struct Llamada: Identifiable {
        let id = UUID()
        let pregunta: String
        let numero: String
        var destino: DestinoAlerta = .contacto
        var detalle: String? = nil
    }

    enum AvisoEnviado: Equatable {
        case enviando
        case enviado(Int)
        case fallo(String)
    }

    private var contactosDePersona: [ContactoEmergencia] {
        guard let persona, persona.modulosVisibles.contains(.emergencia) else { return [] }
        return Array((FichasEmergenciaGuardadas.obtener(persona.id)?.contactos ?? []).filter { !$0.esPropio }.prefix(3))
    }

    var body: some View {
        ScrollView {
            VStack(alignment: .leading, spacing: 20) {
                HStack {
                    Spacer()
                    Button {
                        dismiss()
                    } label: {
                        Image(systemName: "xmark")
                            .icono(.navegacion)
                            .foregroundColor(.textoSuave)
                            .frame(width: 44, height: 44)
                            .background(Circle().fill(Color.rellenoSuave))
                    }
                    .accessibilityLabel("Cerrar")
                }

                VStack(alignment: .leading, spacing: 8) {
                    Text("¿Necesitas ayuda?")
                        .font(.app(.largeTitle).weight(.bold))
                        .accessibilityAddTraits(.isHeader)
                    Text("Elige una opción. Antes de llamar te pediremos confirmar.")
                        .font(.app(.body))
                        .foregroundColor(.textoSuave)
                }

                if persona != nil {
                    Toggle(isOn: $compartirUbicacion) {
                        VStack(alignment: .leading, spacing: 2) {
                            Text("Compartir mi ubicación con mi red")
                                .font(.app(.subheadline).weight(.semibold))
                            Text("Al confirmar una llamada avisamos a tu red de cuidado.")
                                .font(.app(.caption))
                                .foregroundColor(.textoSuave)
                        }
                    }
                    .tint(.brandRed)
                    .onChange(of: compartirUbicacion) { _, activo in
                        if activo { Task { await UbicacionActual.solicitarPermiso() } }
                    }
                }

                if let avisoRed {
                    estadoAviso(avisoRed)
                }

                Button {
                    llamadaPendiente = Llamada(pregunta: "¿Llamar al 911?", numero: "911", destino: .emergencias)
                } label: {
                    HStack(spacing: 14) {
                        Image(systemName: "phone.fill")
                            .icono(.grande)
                        VStack(alignment: .leading, spacing: 2) {
                            Text("Llamar al 911")
                                .font(.app(.title3).weight(.bold))
                            Text("Emergencias: policía, ambulancia y bomberos")
                                .font(.app(.subheadline))
                                .opacity(0.9)
                        }
                        .multilineTextAlignment(.leading)
                        Spacer()
                    }
                    .foregroundColor(.white)
                    .padding(20)
                    .frame(maxWidth: .infinity, minHeight: 80)
                    .background(RoundedRectangle(cornerRadius: 20).fill(Color.rojoSolido))
                }
                .accessibilityHint("Pide confirmación y abre el marcador del teléfono")

                opcion(
                    icono: "cross.circle.fill",
                    titulo: "Llamar a Cruz Roja",
                    subtitulo: "(81) 1477 1477 · Ambulancias en Monterrey, N.L."
                ) {
                    llamadaPendiente = Llamada(pregunta: "¿Llamar a Cruz Roja al (81) 1477 1477?", numero: "8114771477", destino: .cruzRoja)
                }

                if let persona, let telefono = persona.telefono {
                    opcion(
                        icono: "phone.arrow.up.right",
                        titulo: "Llamar a \(persona.nombre)",
                        subtitulo: formatear(telefono)
                    ) {
                        llamadaPendiente = Llamada(pregunta: "¿Llamar a \(persona.nombre)?", numero: telefono, destino: .persona)
                    }
                }

                // RF-15: sus contactos de emergencia, desde la copia guardada (abre sin conexión).
                ForEach(contactosDePersona) { contacto in
                    opcion(
                        icono: "person.crop.circle.badge.exclamationmark",
                        titulo: "Llamar a \(contacto.nombre)",
                        subtitulo: contacto.detalle + " · " + formatear(contacto.telefono)
                    ) {
                        llamadaPendiente = Llamada(pregunta: "¿Llamar a \(contacto.nombre)?", numero: contacto.telefono, destino: .contacto, detalle: contacto.nombre)
                    }
                }

                if persona == nil, !guardadas.isEmpty {
                    ForEach(guardadas) { ficha in
                        opcion(
                            icono: Modulo.emergencia.icono,
                            titulo: "Ficha de emergencia de \(ficha.nombre)",
                            subtitulo: "Guardada en este teléfono. Abre sin conexión."
                        ) {
                            fichaGuardada = ficha
                        }
                    }
                } else if persona.map({ $0.modulosVisibles.contains(.emergencia) }) ?? true {
                    opcion(
                        icono: Modulo.emergencia.icono,
                        titulo: persona.map { "Ficha de emergencia de \($0.nombre)" } ?? "Ficha de emergencia",
                        subtitulo: "Alergias, tipo de sangre, medicamentos y contactos. Abre sin conexión."
                    ) {
                        abrirModulo(.emergencia)
                    }
                }

                Label {
                    Text("CruzContigo no envía ambulancias ni llama de forma automática. Siempre eres tú quien confirma la llamada.")
                } icon: {
                    Image(systemName: "info.circle")
                }
                .font(.app(.footnote))
                .foregroundColor(.textoSuave)
            }
            .padding(24)
        }
        .onAppear { guardadas = FichasEmergenciaGuardadas.todas() }
        .fullScreenCover(item: $fichaGuardada) { ficha in
            FichaEmergenciaView(familiarID: ficha.familiarID)
        }
        .presentationDetents([.medium, .large])
        .presentationDragIndicator(.visible)
        .confirmationDialog(
            llamadaPendiente?.pregunta ?? "",
            isPresented: Binding(
                get: { llamadaPendiente != nil },
                set: { if !$0 { llamadaPendiente = nil } }
            ),
            titleVisibility: .visible,
            presenting: llamadaPendiente
        ) { llamada in
            Button("Llamar ahora") {
                avisarRed(llamada)
                if let url = URL(string: "tel://\(llamada.numero)") {
                    openURL(url)
                }
            }
            Button("Cancelar", role: .cancel) {}
        }
        .vibracion(.warning, trigger: llamadaPendiente?.id)
    }

    private func avisarRed(_ llamada: Llamada) {
        guard let persona else { return }
        ultimaLlamada = llamada
        avisoRed = .enviando
        let compartir = compartirUbicacion
        Task {
            let ubicacion = compartir ? await UbicacionActual.obtener() : nil
            do {
                let enviada = try await AlertasAyudaService().enviar(
                    DatosAlerta(destino: llamada.destino, detalle: llamada.detalle, ubicacion: ubicacion),
                    familiarID: persona.id
                )
                avisoRed = .enviado(enviada.notificados)
            } catch {
                avisoRed = .fallo(error.localizedDescription)
            }
        }
    }

    @ViewBuilder
    private func estadoAviso(_ estado: AvisoEnviado) -> some View {
        switch estado {
        case .enviando:
            Label("Avisando a tu red de cuidado…", systemImage: "antenna.radiowaves.left.and.right")
                .font(.app(.subheadline))
                .foregroundColor(.textoSuave)
        case .enviado(let notificados):
            Label(
                notificados == 0
                    ? "Solicitud registrada. Aún no hay más personas en tu red."
                    : "Avisamos a \(notificados == 1 ? "1 persona" : "\(notificados) personas") de tu red.",
                systemImage: "checkmark.circle.fill"
            )
            .font(.app(.subheadline).weight(.semibold))
            .foregroundColor(.green)
        case .fallo(let mensaje):
            VStack(alignment: .leading, spacing: 8) {
                Label("No se pudo avisar a tu red: \(mensaje)", systemImage: "exclamationmark.triangle.fill")
                    .font(.app(.subheadline).weight(.semibold))
                    .foregroundColor(.brandRed)
                if let ultimaLlamada {
                    Button("Reintentar aviso") { avisarRed(ultimaLlamada) }
                        .font(.app(.subheadline).weight(.bold))
                        .frame(minHeight: 44)
                }
            }
        }
    }

    private func opcion(icono: String, titulo: String, subtitulo: String, accion: @escaping () -> Void) -> some View {
        Button(action: accion) {
            HStack(spacing: 14) {
                ZStack {
                    Circle()
                        .fill(Color.clear)
                        .frame(width: 48, height: 48)
                    Image(systemName: icono)
                        .icono(.mediano)
                        .foregroundColor(.brandRed)
                }
                .accessibilityHidden(true)
                VStack(alignment: .leading, spacing: 2) {
                    Text(titulo)
                        .font(.app(.headline))
                        .foregroundColor(.primary)
                    Text(subtitulo)
                        .font(.app(.subheadline))
                        .foregroundColor(.textoSuave)
                }
                .multilineTextAlignment(.leading)
                Spacer(minLength: 0)
                Image(systemName: "chevron.right")
                    .icono(.flecha)
                    .foregroundColor(Color.iconoSuave)
            }
            .padding(16)
            .tarjetaBorde()
        }
        .buttonStyle(.plain)
    }

    private func formatear(_ t: String) -> String {
        guard t.count == 10 else { return t }
        return "\(t.prefix(2)) \(t.dropFirst(2).prefix(4)) \(t.suffix(4))"
    }
}
