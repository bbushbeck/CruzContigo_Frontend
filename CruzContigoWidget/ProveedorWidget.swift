import Foundation
import SwiftUI
import WidgetKit

struct EntradaWidget: TimelineEntry {
    let date: Date
    let instantanea: InstantaneaWidget?
}

struct ProveedorWidget: TimelineProvider {
    func placeholder(in context: Context) -> EntradaWidget {
        EntradaWidget(date: .now, instantanea: .ejemplo)
    }

    func getSnapshot(in context: Context, completion: @escaping (EntradaWidget) -> Void) {
        let guardada = AlmacenWidget.leer()
        completion(EntradaWidget(date: .now, instantanea: context.isPreview ? (guardada ?? .ejemplo) : guardada))
    }

    func getTimeline(in context: Context, completion: @escaping (Timeline<EntradaWidget>) -> Void) {
        let ahora = Date.now
        let instantanea = AlmacenWidget.leer()
        let fechas = (instantanea?.tomas(desde: ahora).map(\.fecha) ?? [])
            + (instantanea?.recordatorios(desde: ahora).map(\.fecha) ?? [])
        let cambios = Set(fechas).sorted().prefix(40).map { $0.addingTimeInterval(60) }
        let entradas = [EntradaWidget(date: ahora, instantanea: instantanea)]
            + cambios.map { EntradaWidget(date: $0, instantanea: instantanea) }
        let siguiente = ahora.addingTimeInterval(6 * 3600)
        completion(Timeline(entries: entradas, policy: .after(siguiente)))
    }
}

extension InstantaneaWidget {
    static var ejemplo: InstantaneaWidget {
        let ahora = Date.now
        return InstantaneaWidget(
            persona: "María",
            tomas: [
                Toma(nombre: "Paracetamol", dosis: "500 mg", fecha: ahora.addingTimeInterval(3600)),
                Toma(nombre: "Vitamina D", dosis: "1 tableta", fecha: ahora.addingTimeInterval(3 * 3600)),
                Toma(nombre: "Paracetamol", dosis: "500 mg", fecha: ahora.addingTimeInterval(9 * 3600))
            ],
            recordatorios: [Aviso(titulo: "Caminar 15 minutos", fecha: ahora.addingTimeInterval(2 * 3600))],
            actualizadoEn: ahora
        )
    }
}

enum EstiloWidget {
    static let rojo = Color(red: 0.86, green: 0.11, blue: 0.14)
    static let locale = Locale(identifier: "es_MX")

    static func hora(_ fecha: Date) -> String {
        fecha.formatted(.dateTime.hour().minute().locale(locale))
    }

    static func cuando(_ fecha: Date, desde ahora: Date) -> String {
        let calendario = Calendar.current
        if calendario.isDate(fecha, inSameDayAs: ahora) { return "Hoy, \(hora(fecha))" }
        if let manana = calendario.date(byAdding: .day, value: 1, to: ahora),
           calendario.isDate(fecha, inSameDayAs: manana) {
            return "Mañana, \(hora(fecha))"
        }
        return fecha.formatted(.dateTime.weekday(.wide).hour().minute().locale(locale))
    }

    static func diaCorto(_ fecha: Date, desde ahora: Date) -> String? {
        let calendario = Calendar.current
        if calendario.isDate(fecha, inSameDayAs: ahora) { return nil }
        if let manana = calendario.date(byAdding: .day, value: 1, to: ahora),
           calendario.isDate(fecha, inSameDayAs: manana) {
            return "Mañana"
        }
        return fecha.formatted(.dateTime.weekday(.abbreviated).locale(locale))
    }
}

struct MensajeWidget: View {
    let icono: String
    let titulo: String
    let detalle: String

    var body: some View {
        VStack(alignment: .leading, spacing: 4) {
            Image(systemName: icono)
                .font(.title3)
                .foregroundStyle(EstiloWidget.rojo)
                .widgetAccentable()
            Text(titulo)
                .font(.headline)
                .lineLimit(2)
            Text(detalle)
                .font(.caption)
                .foregroundStyle(.secondary)
                .lineLimit(3)
        }
        .frame(maxWidth: .infinity, maxHeight: .infinity, alignment: .topLeading)
        .accessibilityElement(children: .combine)
    }
}
