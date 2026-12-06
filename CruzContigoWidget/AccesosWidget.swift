import Foundation
import SwiftUI
import WidgetKit

struct AccesosWidget: Widget {
    var body: some WidgetConfiguration {
        StaticConfiguration(kind: AlmacenWidget.accesos, provider: ProveedorWidget()) { entrada in
            AccesosWidgetView(entrada: entrada)
                .containerBackground(.background, for: .widget)
                .environment(\.locale, EstiloWidget.locale)
        }
        .configurationDisplayName("Recordatorios y accesos")
        .description("Tu próximo recordatorio y accesos rápidos a CruzContigo. En la pantalla bloqueada no muestra datos médicos.")
        .supportedFamilies([.systemSmall, .systemMedium, .accessoryCircular, .accessoryRectangular])
    }
}

struct AccesosWidgetView: View {
    let entrada: EntradaWidget

    @Environment(\.widgetFamily) private var familia

    private var siguiente: InstantaneaWidget.Aviso? { entrada.instantanea?.recordatorios(desde: entrada.date).first }

    var body: some View {
        switch familia {
        case .accessoryCircular: circular
        case .accessoryRectangular: rectangular
        case .systemMedium: mediano
        default: pequeno
        }
    }

    private var circular: some View {
        ZStack {
            AccessoryWidgetBackground()
            VStack(spacing: 1) {
                Image(systemName: "cross.case.fill")
                    .font(.title3)
                    .widgetAccentable()
                Text("SOS")
                    .font(.system(size: 11, weight: .bold))
            }
        }
        .widgetURL(EnlaceWidget.emergencia.url)
        .accessibilityElement(children: .ignore)
        .accessibilityLabel("Abrir ficha de emergencia")
    }

    private var rectangular: some View {
        VStack(alignment: .leading, spacing: 1) {
            Label("Recordatorio", systemImage: "bell.fill")
                .font(.headline)
                .widgetAccentable()
            if let siguiente {
                Text(EstiloWidget.cuando(siguiente.fecha, desde: entrada.date))
                    .font(.body)
                Text("Toca para verlo")
                    .font(.caption)
                    .foregroundStyle(.secondary)
            } else {
                Text(entrada.instantanea == nil ? "Abre CruzContigo" : "Sin pendientes")
                    .font(.body)
            }
        }
        .frame(maxWidth: .infinity, alignment: .leading)
        .widgetURL(EnlaceWidget.recordatorios.url)
        .accessibilityElement(children: .combine)
    }

    private var pequeno: some View {
        proximoRecordatorio
            .widgetURL(EnlaceWidget.recordatorios.url)
    }

    private var mediano: some View {
        VStack(alignment: .leading, spacing: 8) {
            proximoRecordatorio
            HStack(spacing: 8) {
                BotonAcceso(enlace: .medicamentos, titulo: "Medicinas", icono: "pills.fill")
                BotonAcceso(enlace: .recordatorios, titulo: "Avisos", icono: "bell.fill")
                BotonAcceso(enlace: .emergencia, titulo: "Emergencia", icono: "cross.case.fill")
                BotonAcceso(enlace: .frida, titulo: "Frida", icono: "bubble.left.and.bubble.right.fill")
            }
        }
    }

    @ViewBuilder
    private var proximoRecordatorio: some View {
        if let siguiente {
            VStack(alignment: .leading, spacing: 2) {
                Label("Próximo recordatorio", systemImage: "bell.fill")
                    .font(.caption.weight(.bold))
                    .foregroundStyle(EstiloWidget.rojo)
                    .widgetAccentable()
                Text(EstiloWidget.cuando(siguiente.fecha, desde: entrada.date))
                    .font(.headline)
                Text(siguiente.titulo)
                    .font(.subheadline)
                    .lineLimit(familia == .systemSmall ? 3 : 1)
                    .privacySensitive()
            }
            .frame(maxWidth: .infinity, maxHeight: .infinity, alignment: .topLeading)
            .accessibilityElement(children: .combine)
        } else if entrada.instantanea == nil {
            MensajeWidget(icono: "bell.fill", titulo: "Recordatorios", detalle: "Abre CruzContigo para ver tus pendientes.")
        } else {
            MensajeWidget(icono: "checkmark.circle.fill", titulo: "Sin pendientes", detalle: "No tienes recordatorios próximos.")
        }
    }
}

struct BotonAcceso: View {
    let enlace: EnlaceWidget
    let titulo: String
    let icono: String

    var body: some View {
        Link(destination: enlace.url) {
            VStack(spacing: 4) {
                Image(systemName: icono)
                    .font(.title3)
                    .foregroundStyle(enlace == .emergencia ? EstiloWidget.rojo : .primary)
                    .widgetAccentable()
                Text(titulo)
                    .font(.caption2.weight(.semibold))
                    .lineLimit(1)
                    .minimumScaleFactor(0.7)
            }
            .frame(maxWidth: .infinity, minHeight: 44)
            .background(RoundedRectangle(cornerRadius: 12).fill(.quaternary))
        }
        .accessibilityLabel(titulo)
    }
}
