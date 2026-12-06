import Foundation
import Testing
@testable import CruzContigo

@MainActor
struct HorariosMedicamentoTests {
    @Test("El formulario envía los horarios ordenados y sin repetir")
    func horariosDelFormulario() throws {
        var draft = MedicationDraft()
        draft.name = "Metformina"
        draft.dose = "850"
        let noche = try #require(MedicationDraft.formateadorHora.date(from: "20:00"))
        let manana = try #require(MedicationDraft.formateadorHora.date(from: "08:00"))
        draft.horarios = [HorarioToma(hora: noche), HorarioToma(hora: manana), HorarioToma(hora: noche)]
        let medicamento = draft.medication(id: UUID(), recipientID: UUID())
        #expect(medicamento.scheduleTimes == ["08:00", "20:00"])
        #expect(medicamento.scheduleTime == "08:00")
        #expect(medicamento.timeZone == TimeZone.current.identifier)
        #expect(MedicationDraft(medication: medicamento).horariosTexto == ["08:00", "20:00"])
    }

    @Test("Un medicamento con un solo horario anterior sigue funcionando")
    func horarioAnterior() {
        let medicamento = Medication(recipientID: UUID(), name: "Losartán", dose: "50", scheduleTime: "09:30", startDate: "2026-01-01")
        #expect(medicamento.horarios == ["09:30"])
        #expect(MedicationDraft(medication: medicamento).horariosTexto == ["09:30"])
    }

    @Test("Sin horarios no se envía zona horaria")
    func sinHorarios() {
        var draft = MedicationDraft()
        draft.name = "Paracetamol"
        draft.dose = "500"
        let medicamento = draft.medication(id: UUID(), recipientID: UUID())
        #expect(medicamento.scheduleTimes == [])
        #expect(medicamento.scheduleTime == nil)
        #expect(medicamento.timeZone == nil)
    }

    @Test("No se agregan más de doce horarios")
    func maximo() {
        var draft = MedicationDraft()
        for _ in 0..<20 { draft.agregarHorario() }
        #expect(draft.horarios.count == MedicationDraft.maximoHorarios)
    }

    @Test("Se programa un recordatorio diario por cada horario de los tratamientos activos")
    func recordatorios() {
        let familiarID = UUID()
        let activo = Medication(recipientID: familiarID, name: "Metformina", dose: "850", unit: "mg", scheduleTimes: ["08:00", "20:00"], startDate: "2020-01-01")
        let terminado = Medication(recipientID: familiarID, name: "Amoxicilina", dose: "500", scheduleTimes: ["09:00"], startDate: "2020-01-01", endDate: "2020-01-10")
        let futuro = Medication(recipientID: familiarID, name: "Vitamina D", dose: "1", scheduleTimes: ["10:00"], startDate: "2999-01-01")
        let programados = RecordatoriosMedicamentos.programados([activo, terminado, futuro], familiarID: familiarID, nombre: "Rosa")
        #expect(programados.map(\.hora) == [8, 20])
        #expect(programados.first?.cuerpo == "Rosa: Metformina 850 mg · 08:00")
        #expect(programados.allSatisfy { $0.id.hasPrefix(RecordatoriosMedicamentos.prefijo(de: familiarID)) })
    }
}
