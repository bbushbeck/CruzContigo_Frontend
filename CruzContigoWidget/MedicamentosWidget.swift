import Foundation
import SwiftUI
import WidgetKit

struct MedicamentosWidget: Widget {
    var body: some WidgetConfiguration {
        StaticConfiguration(kind: AlmacenWidget.medicamentos, provider: ProveedorWidget()) { entrada in
            MedicamentosWidgetView(entrada: entrada)
                .containerBackground(.background, for: .widget)
                .widgetURL(EnlaceWidget.medicamentos.url)
                .environment(\.locale, EstiloWidget.locale)
        }
        .configurationDisplayName("Próximos medicamentos")
        .description("Muestra tu próxima toma. En la pantalla bloqueada solo aparece la hora.")
        .supportedFamilies([.systemSmall, .systemMedium, .accessoryCircular, .accessoryRectangular, .accessoryInline])
    }
}

struct MedicamentosWidgetView: View {
    let entrada: EntradaWidget

    @Environment(\.widgetFamily) private var familia

    private var tomas: [InstantaneaWidget.Toma] { entrada.instantanea?.tomas(desde: entrada.date) ?? [] }
    private var juntas: [InstantaneaWidget.Toma] { entrada.instantanea?.tomasJuntas(desde: entrada.date) ?? [] }

    var body: some View {
        switch familia {
        case .accessoryInline: inline
        case .accessoryCircular: circular
        case .accessoryRectangular: rectangular
        case .systemMedium: mediano
        default: pequeno
        }
    }

    private var inline: some View {
        Group {
            if let primera = juntas.first {
                Label("Toma: \(EstiloWidget.cuando(primera.fecha, desde: entrada.date))", systemImage: "pills.fill")
            } else {
                Label(entrada.instantanea == nil ? "Abre CruzContigo" : "Sin tomas pendientes", systemImage: "pills.fill")
            }
        }
    }

    private var circular: some View {
        ZStack {
            AccessoryWidgetBackground()
            VStack(spacing: 1) {
                Image(systemName: "pills.fill")
                    .font(.caption)
                    .widgetAccentable()
                if let primera = juntas.first {
                    Text(EstiloWidget.hora(primera.fecha))
                        .font(.system(size: 12, weight: .semibold))
                        .minimumScaleFactor(0.6)
                        .lineLimit(1)
                } else {
                    Text("--")
                        .font(.caption)
                }
            }
            .padding(2)
        }
        .accessibilityElement(children: .ignore)
        .accessibilityLabel(juntas.first.map { "Próxima toma: \(EstiloWidget.cuando($0.fecha, desde: entrada.date))" } ?? "Sin tomas pendientes")
    }

    private var rectangular: some View {
        VStack(alignment: .leading, spacing: 1) {
            Label("Próxima toma", systemImage: "pills.fill")
                .font(.headline)
                .widgetAccentable()
            if let primera = juntas.first {
                Text(EstiloWidget.cuando(primera.fecha, desde: entrada.date))
                    .font(.body)
                Text(juntas.count == 1 ? "1 medicamento" : "\(juntas.count) medicamentos")
                    .font(.caption)
                    .foregroundStyle(.secondary)
            } else {
                Text(entrada.instantanea == nil ? "Abre CruzContigo" : "Sin tomas pendientes")
                    .font(.body)
            }
        }
        .frame(maxWidth: .infinity, alignment: .leading)
        .accessibilityElement(children: .combine)
    }

    @ViewBuilder
    private var pequeno: some View {
        if let primera = juntas.first {
            VStack(alignment: .leading, spacing: 4) {
                Label("Próxima toma", systemImage: "pills.fill")
                    .font(.caption.weight(.bold))
                    .foregroundStyle(EstiloWidget.rojo)
                    .widgetAccentable()
                Text(EstiloWidget.hora(primera.fecha))
                    .font(.title2.weight(.bold))
                if let dia = EstiloWidget.diaCorto(primera.fecha, desde: entrada.date) {
                    Text(dia)
                        .font(.caption)
                        .foregroundStyle(.secondary)
                }
                Spacer(minLength: 0)
                Text(primera.nombre)
                    .font(.headline)
                    .lineLimit(2)
                    .privacySensitive()
                Text(juntas.count > 1 ? "\(primera.dosis) y \(juntas.count - 1) más" : primera.dosis)
                    .font(.caption)
                    .foregroundStyle(.secondary)
                    .lineLimit(1)
                    .privacySensitive()
            }
            .frame(maxWidth: .infinity, maxHeight: .infinity, alignment: .topLeading)
            .accessibilityElement(children: .combine)
        } else {
            vacio
        }
    }

    @ViewBuilder
    private var mediano: some View {
        if tomas.isEmpty {
            vacio
        } else {
            VStack(alignment: .leading, spacing: 6) {
                HStack {
                    Label("Próximas tomas", systemImage: "pills.fill")
                        .font(.caption.weight(.bold))
                        .foregroundStyle(EstiloWidget.rojo)
                        .widgetAccentable()
                    Spacer()
                    if let persona = entrada.instantanea?.persona, !persona.isEmpty {
                        Text(persona)
                            .font(.caption)
                            .foregroundStyle(.secondary)
                            .lineLimit(1)
                            .privacySensitive()
                    }
                }
                ForEach(Array(tomas.prefix(3).enumerated()), id: \.offset) { _, toma in
                    HStack(alignment: .firstTextBaseline, spacing: 8) {
                        VStack(alignment: .leading, spacing: 0) {
                            Text(EstiloWidget.hora(toma.fecha))
                                .font(.headline)
                            if let dia = EstiloWidget.diaCorto(toma.fecha, desde: entrada.date) {
                                Text(dia)
                                    .font(.caption2)
                                    .foregroundStyle(.secondary)
                            }
                        }
                        .frame(width: 64, alignment: .leading)
                        Text(toma.nombre)
                            .font(.subheadline.weight(.semibold))
                            .lineLimit(1)
                            .privacySensitive()
                        Spacer(minLength: 4)
                        Text(toma.dosis)
                            .font(.caption)
                            .foregroundStyle(.secondary)
                            .lineLimit(1)
                            .privacySensitive()
                    }
                    .accessibilityElement(children: .combine)
                }
                Spacer(minLength: 0)
            }
            .frame(maxWidth: .infinity, maxHeight: .infinity, alignment: .topLeading)
        }
    }

    private var vacio: some View {
        Group {
            if entrada.instantanea == nil {
                MensajeWidget(icono: "pills.fill", titulo: "Próximos medicamentos", detalle: "Abre CruzContigo para ver tus tomas.")
            } else {
                MensajeWidget(icono: "checkmark.circle.fill", titulo: "Sin tomas pendientes", detalle: "No hay tomas en los próximos días.")
            }
        }
    }
}
