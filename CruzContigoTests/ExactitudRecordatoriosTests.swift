import Foundation
import Testing
@testable import CruzContigo

/// RNF-11 · Exactitud temporal de recordatorios.
/// Verifica que los componentes de calendario usados por
/// UNCalendarNotificationTrigger coinciden con la hora de pared local,
/// con tolerancia de ±1 minuto (KPI-05).
struct ExactitudRecordatoriosTests {
    private let handler = NotificationHandler()

    private func calendario(_ zona: String) -> Calendar {
        var calendar = Calendar(identifier: .gregorian)
        calendar.timeZone = TimeZone(identifier: zona)!
        return calendar
    }

    /// Prueba automatizada de 48 h: un recordatorio por minuto durante
    /// dos días completos; cada uno debe quedar dentro de ±1 min.
    @Test("48 h de recordatorios caen dentro de ±1 minuto")
    func cuarentaYOchoHoras() {
        let calendar = calendario("America/Mexico_City")
        let inicio = calendar.date(from: DateComponents(
            year: 2026, month: 12, day: 5, hour: 0, minute: 0
        ))!

        for minuto in 0..<(48 * 60) {
            let fecha = inicio.addingTimeInterval(TimeInterval(minuto * 60))
            let componentes = handler.componentes(para: fecha, en: calendar)
            guard let reconstruida = calendar.date(from: componentes) else {
                Issue.record("No se reconstruyó la fecha del minuto \(minuto)")
                return
            }
            #expect(abs(reconstruida.timeIntervalSince(fecha)) <= 60)
        }
    }

    @Test("Los componentes siguen la hora de pared al cambiar de zona horaria")
    func cambioDeZonaHoraria() {
        let monterrey = calendario("America/Mexico_City")
        let tokio = calendario("Asia/Tokyo")

        // Un recordatorio instantáneo cualquiera.
        let fecha = monterrey.date(from: DateComponents(
            year: 2026, month: 12, day: 10, hour: 8, minute: 30
        ))!

        // En Monterrey debe sonar a las 8:30 locales.
        let componentesMX = handler.componentes(para: fecha, en: monterrey)
        #expect(componentesMX.hour == 8 && componentesMX.minute == 30)

        // Al viajar a Tokio, el mismo instante es 23:30 del día siguiente;
        // el trigger por calendario se recalcula a la nueva hora de pared.
        let componentesJP = handler.componentes(para: fecha, en: tokio)
        #expect(componentesJP.hour == 23 && componentesJP.minute == 30)
        #expect(componentesJP.day == 11)
    }

    @Test("Los componentes respetan la hora local en el cambio de horario de verano")
    func cambioHorarioVerano() {
        let nuevaYork = calendario("America/New_York")

        // 1 de noviembre de 2026 termina el horario de verano en EE. UU.
        let manana = nuevaYork.date(from: DateComponents(
            year: 2026, month: 11, day: 1, hour: 9, minute: 0
        ))!
        let componentes = handler.componentes(para: manana, en: nuevaYork)
        #expect(componentes.hour == 9 && componentes.minute == 0)
        guard let reconstruida = nuevaYork.date(from: componentes) else {
            Issue.record("No se reconstruyó la fecha del cambio de horario")
            return
        }
        #expect(abs(reconstruida.timeIntervalSince(manana)) <= 60)
    }
}
