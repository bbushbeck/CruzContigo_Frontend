import Foundation
import Testing
@testable import CruzContigo

@MainActor
struct HorariosMedicamentoTests {
    private func hora(_ h: Int, _ m: Int) -> Date {
        Calendar.current.date(from: DateComponents(year: 2026, month: 1, day: 1, hour: h, minute: m)) ?? .now
    }

    @Test("El formulario guarda varios horarios ordenados y sin repetir")
    func variosHorarios() {
        var draft = MedicationDraft()
        draft.name = "Metformina"
        draft.dose = "850"
        draft.horarios = [HorarioToma(hora: hora(20, 0)), HorarioToma(hora: hora(8, 0)), HorarioToma(hora: hora(8, 0))]
        let medicamento = draft.medication(id: UUID(), recipientID: UUID())
        #expect(medicamento.scheduleTimes == ["08:00", "20:00"])
        #expect(medicamento.scheduleTime == "08:00")
        #expect(medicamento.timeZone == TimeZone.current.identifier)
    }

    @Test("Un medicamento anterior con un solo horario se edita sin perderlo")
    func horarioAnterior() {
        let medicamento = Medication(recipientID: UUID(), name: "Losartán", dose: "50", scheduleTime: "09:30", startDate: "2026-01-01")
        let draft = MedicationDraft(medication: medicamento)
        #expect(draft.horariosTexto == ["09:30"])
        #expect(medicamento.horarios == ["09:30"])
    }

    @Test("No se agregan más de 12 horarios")
    func maximo() {
        var draft = MedicationDraft()
        for _ in 0..<20 { draft.agregarHorario() }
        #expect(draft.horarios.count == MedicationDraft.maximoHorarios)
    }

    @Test("Cada horario de un tratamiento activo genera un recordatorio diario")
    func recordatoriosPorHorario() {
        let familiarID = UUID()
        let activo = Medication(recipientID: familiarID, name: "Metformina", dose: "850", unit: "mg",
                                scheduleTimes: ["08:00", "20:00"], startDate: "2026-01-01")
        let terminado = Medication(recipientID: familiarID, name: "Amoxicilina", dose: "500",
                                   scheduleTimes: ["07:00"], startDate: "2025-01-01", endDate: "2025-01-10")
        let futuro = Medication(recipientID: familiarID, name: "Vitamina D", dose: "1",
                                scheduleTimes: ["10:00"], startDate: "2999-01-01")
        let hoy = MedicationDay.date(from: "2026-06-01") ?? .now
        let programados = RecordatoriosMedicamentos.programados([activo, terminado, futuro], familiarID: familiarID, nombre: "Rosa", hoy: hoy)
        #expect(programados.count == 2)
        #expect(programados.map(\.hora) == [8, 20])
        #expect(programados.allSatisfy { $0.id.hasPrefix(RecordatoriosMedicamentos.prefijo(de: familiarID)) })
        #expect(programados.first?.cuerpo == "Rosa: Metformina 850 mg · 08:00")
    }
}
