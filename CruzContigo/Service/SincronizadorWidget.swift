import Foundation
import WidgetKit

enum SincronizadorWidget {
    static let diasAdelante = 3
    static let maximoTomas = 24
    static let maximoRecordatorios = 10
    private static let ultimaPersona = "widget.personaID"

    static func instantanea(
        persona: String, medicamentos: [Medication], recordatorios: [Recordatorio],
        ahora: Date = .now, calendario: Calendar = .current
    ) -> InstantaneaWidget {
        let inicio = calendario.startOfDay(for: ahora)
        var tomas: [InstantaneaWidget.Toma] = []
        for desplazamiento in 0..<diasAdelante {
            guard let dia = calendario.date(byAdding: .day, value: desplazamiento, to: inicio) else { continue }
            let texto = MedicationDay.string(from: dia)
            for medicamento in medicamentos where medicamento.startDate <= texto {
                if let fin = medicamento.endDate, fin < texto { continue }
                for horario in medicamento.horarios {
                    guard let fecha = fecha(horario, en: dia, calendario: calendario), fecha >= ahora else { continue }
                    tomas.append(.init(nombre: medicamento.name, dosis: medicamento.doseLabel, fecha: fecha))
                }
            }
        }
        let avisos = recordatorios
            .filter { !$0.completado && $0.fecha >= ahora }
            .sorted { $0.fecha < $1.fecha }
            .prefix(maximoRecordatorios)
            .map { InstantaneaWidget.Aviso(titulo: $0.titulo, fecha: $0.fecha) }
        return InstantaneaWidget(
            persona: persona,
            tomas: Array(tomas.sorted { $0.fecha < $1.fecha }.prefix(maximoTomas)),
            recordatorios: Array(avisos),
            actualizadoEn: ahora
        )
    }

    static func fecha(_ horario: String, en dia: Date, calendario: Calendar = .current) -> Date? {
        let partes = horario.split(separator: ":").compactMap { Int($0) }
        guard partes.count >= 2, (0..<24).contains(partes[0]), (0..<60).contains(partes[1]) else { return nil }
        return calendario.date(bySettingHour: partes[0], minute: partes[1], second: 0, of: dia)
    }

    static func actualizar(persona: Familiar?) async {
        guard let persona else {
            borrar()
            return
        }
        UserDefaults.standard.set(persona.id.uuidString, forKey: ultimaPersona)
        await guardar(familiarID: persona.id, nombre: persona.nombre)
    }

    static func actualizarSiEsLaMisma(_ familiarID: UUID) async {
        guard UserDefaults.standard.string(forKey: ultimaPersona) == familiarID.uuidString else { return }
        await guardar(familiarID: familiarID, nombre: AlmacenWidget.leer()?.persona ?? "")
    }

    private static func guardar(familiarID: UUID, nombre: String) async {
        guard let medicamentos = try? await MedicationServices.live().fetchMedications(for: familiarID) else { return }
        let recordatorios = (try? await RecordatoriosService().listar()) ?? []
        AlmacenWidget.guardar(instantanea(
            persona: nombre,
            medicamentos: medicamentos,
            recordatorios: recordatorios.filter { $0.familiarID == familiarID }
        ))
        WidgetCenter.shared.reloadAllTimelines()
    }

    static func borrar() {
        UserDefaults.standard.removeObject(forKey: ultimaPersona)
        AlmacenWidget.borrar()
        WidgetCenter.shared.reloadAllTimelines()
    }
}
