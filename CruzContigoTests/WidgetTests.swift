import Foundation
import Testing
@testable import CruzContigo

@MainActor
struct WidgetTests {
    private let calendario = Calendar.current
    private let familiarID = UUID()

    private func fecha(_ dia: Int, _ hora: Int, _ minuto: Int = 0) -> Date {
        calendario.date(from: DateComponents(year: 2026, month: 12, day: dia, hour: hora, minute: minuto))!
    }

    private func medicamento(_ nombre: String, horarios: [String], inicio: String = "2026-01-01", fin: String? = nil) -> Medication {
        Medication(recipientID: familiarID, name: nombre, dose: "500", unit: "mg", scheduleTimes: horarios, startDate: inicio, endDate: fin)
    }

    @Test("Solo incluye tomas futuras y ordenadas")
    func tomasFuturas() {
        let instantanea = SincronizadorWidget.instantanea(
            persona: "María",
            medicamentos: [medicamento("Paracetamol", horarios: ["08:00", "20:00"]), medicamento("Losartán", horarios: ["12:00"])],
            recordatorios: [],
            ahora: fecha(6, 10),
            calendario: calendario
        )
        #expect(instantanea.tomas.first?.nombre == "Losartán")
        #expect(instantanea.tomas.first?.fecha == fecha(6, 12))
        #expect(instantanea.tomas.allSatisfy { $0.fecha >= fecha(6, 10) })
        #expect(instantanea.tomas.map(\.fecha) == instantanea.tomas.map(\.fecha).sorted())
        #expect(instantanea.tomas.count == 3 * SincronizadorWidget.diasAdelante - 1)
        #expect(instantanea.tomas.first?.dosis == "500 mg")
    }

    @Test("Respeta las fechas de inicio y fin del tratamiento")
    func vigencia() {
        let instantanea = SincronizadorWidget.instantanea(
            persona: "María",
            medicamentos: [
                medicamento("Terminado", horarios: ["12:00"], fin: "2026-12-05"),
                medicamento("Futuro", horarios: ["12:00"], inicio: "2026-12-07"),
                medicamento("Hoy", horarios: ["12:00"], fin: "2026-12-06")
            ],
            recordatorios: [],
            ahora: fecha(6, 10),
            calendario: calendario
        )
        #expect(!instantanea.tomas.contains { $0.nombre == "Terminado" })
        #expect(instantanea.tomas.filter { $0.nombre == "Hoy" }.map(\.fecha) == [fecha(6, 12)])
        #expect(instantanea.tomas.first { $0.nombre == "Futuro" }?.fecha == fecha(7, 12))
    }

    @Test("Ignora horarios inválidos")
    func horariosInvalidos() {
        #expect(SincronizadorWidget.fecha("25:00", en: fecha(6, 0), calendario: calendario) == nil)
        #expect(SincronizadorWidget.fecha("abc", en: fecha(6, 0), calendario: calendario) == nil)
        #expect(SincronizadorWidget.fecha("07:30", en: fecha(6, 0), calendario: calendario) == fecha(6, 7, 30))
    }

    @Test("Solo guarda recordatorios pendientes y futuros")
    func recordatorios() {
        let lista = [
            Recordatorio(id: UUID(), titulo: "Pasado", familiarID: familiarID, fecha: fecha(6, 9), completado: false),
            Recordatorio(id: UUID(), titulo: "Hecho", familiarID: familiarID, fecha: fecha(6, 15), completado: true),
            Recordatorio(id: UUID(), titulo: "Caminar", familiarID: familiarID, fecha: fecha(6, 18), completado: false),
            Recordatorio(id: UUID(), titulo: "Cita", familiarID: familiarID, fecha: fecha(6, 11), completado: false)
        ]
        let instantanea = SincronizadorWidget.instantanea(persona: "María", medicamentos: [], recordatorios: lista, ahora: fecha(6, 10), calendario: calendario)
        #expect(instantanea.recordatorios.map(\.titulo) == ["Cita", "Caminar"])
        #expect(instantanea.recordatorios(desde: fecha(6, 12)).map(\.titulo) == ["Caminar"])
    }

    @Test("Agrupa las tomas de la misma hora")
    func tomasJuntas() {
        let instantanea = SincronizadorWidget.instantanea(
            persona: "María",
            medicamentos: [medicamento("A", horarios: ["12:00"]), medicamento("B", horarios: ["12:00"]), medicamento("C", horarios: ["14:00"])],
            recordatorios: [],
            ahora: fecha(6, 10),
            calendario: calendario
        )
        #expect(Set(instantanea.tomasJuntas(desde: fecha(6, 10)).map(\.nombre)) == ["A", "B"])
        #expect(instantanea.tomasJuntas(desde: fecha(6, 13)).map(\.nombre) == ["C"])
    }

    @Test("Los enlaces del widget no se confunden con invitaciones")
    func enlaces() throws {
        for enlace in EnlaceWidget.allCases {
            #expect(EnlaceWidget(url: enlace.url) == enlace)
        }
        let invitacion = try #require(URL(string: "cruzcontigo://invitacion/ABC123"))
        #expect(EnlaceWidget(url: invitacion) == nil)
        #expect(CodigoInvitacion.desdeEnlace(EnlaceWidget.medicamentos.url) == nil)
        #expect(EnlaceWidget(url: try #require(URL(string: "cruzcontigo://widget/otro"))) == nil)
    }

    @Test("La instantánea se codifica y decodifica sin perder datos")
    func codificacion() throws {
        let instantanea = SincronizadorWidget.instantanea(
            persona: "María",
            medicamentos: [medicamento("Paracetamol", horarios: ["12:00"])],
            recordatorios: [Recordatorio(id: UUID(), titulo: "Caminar", familiarID: familiarID, fecha: fecha(6, 18), completado: false)],
            ahora: fecha(6, 10),
            calendario: calendario
        )
        let datos = try JSONEncoder().encode(instantanea)
        #expect(try JSONDecoder().decode(InstantaneaWidget.self, from: datos) == instantanea)
    }
}
