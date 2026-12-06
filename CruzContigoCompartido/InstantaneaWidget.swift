import Foundation

nonisolated struct InstantaneaWidget: Codable, Equatable, Sendable {
    nonisolated struct Toma: Codable, Equatable, Hashable, Sendable {
        var nombre: String
        var dosis: String
        var fecha: Date
    }

    nonisolated struct Aviso: Codable, Equatable, Hashable, Sendable {
        var titulo: String
        var fecha: Date
    }

    var persona: String
    var tomas: [Toma]
    var recordatorios: [Aviso]
    var actualizadoEn: Date

    func tomas(desde fecha: Date) -> [Toma] {
        tomas.filter { $0.fecha >= fecha }.sorted { $0.fecha < $1.fecha }
    }

    func recordatorios(desde fecha: Date) -> [Aviso] {
        recordatorios.filter { $0.fecha >= fecha }.sorted { $0.fecha < $1.fecha }
    }

    func tomasJuntas(desde fecha: Date) -> [Toma] {
        guard let primera = tomas(desde: fecha).first else { return [] }
        return tomas(desde: fecha).filter { $0.fecha == primera.fecha }
    }
}

nonisolated enum AlmacenWidget {
    static let grupo = "group.com.bushbeck.CruzContigo"
    static let medicamentos = "MedicamentosWidget"
    static let accesos = "AccesosWidget"

    private static var archivo: URL? {
        FileManager.default
            .containerURL(forSecurityApplicationGroupIdentifier: grupo)?
            .appendingPathComponent("widget.json")
    }

    static func leer() -> InstantaneaWidget? {
        guard let archivo, let datos = try? Data(contentsOf: archivo) else { return nil }
        return try? JSONDecoder().decode(InstantaneaWidget.self, from: datos)
    }

    static func guardar(_ instantanea: InstantaneaWidget) {
        guard let archivo, let datos = try? JSONEncoder().encode(instantanea) else { return }
        try? datos.write(to: archivo, options: [.atomic, .completeFileProtectionUntilFirstUserAuthentication])
    }

    static func borrar() {
        guard let archivo else { return }
        try? FileManager.default.removeItem(at: archivo)
    }
}

nonisolated enum EnlaceWidget: String, CaseIterable, Sendable {
    case medicamentos, recordatorios, emergencia, frida

    var url: URL {
        URL(string: "cruzcontigo://widget/\(rawValue)") ?? URL(fileURLWithPath: "/")
    }

    init?(url: URL) {
        guard url.scheme?.lowercased() == "cruzcontigo", url.host()?.lowercased() == "widget" else { return nil }
        self.init(rawValue: url.lastPathComponent.lowercased())
    }
}
