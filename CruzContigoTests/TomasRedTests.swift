import Foundation
import Testing
@testable import CruzContigo

@MainActor
struct TomasRedTests {
    @Test("La agenda del día se decodifica con estado, autor y hora de registro")
    func agendaDelDia() throws {
        let json = Data("""
        [
          {"programadaPara":"2026-12-06T14:00:00Z","hora":"08:00","estado":"tomada","autor":"Ana","registradaEn":"2026-12-06T14:05:00Z"},
          {"programadaPara":"2026-12-07T02:00:00Z","hora":"20:00","estado":"sin_registrar","autor":null,"registradaEn":null}
        ]
        """.utf8)
        let tomas = try APIClient.decoder.decode([TomaDelDia].self, from: json)
        #expect(tomas.count == 2)
        #expect(tomas[0].estado.registrada)
        #expect(tomas[0].detalle?.hasPrefix("Tomada por Ana") == true)
        #expect(tomas[1].estado == .sinRegistrar)
        #expect(!tomas[1].estado.registrada)
        #expect(tomas[1].detalle == nil)
    }

    @Test("Una toma pospuesta sigue pendiente de registrar")
    func pospuesta() {
        #expect(!EstadoAgenda.pospuesta.registrada)
        #expect(!EstadoAgenda.pendiente.registrada)
        #expect(EstadoAgenda.omitida.registrada)
    }

    @Test("Los avisos se decodifican y un tipo desconocido no rompe la lista")
    func avisos() throws {
        let familiar = UUID()
        let json = Data("""
        [
          {"id":"toma-1","tipo":"toma_sin_registrar","familiarID":"\(familiar.uuidString)","familiarNombre":"Rosa","medicamentoID":"\(UUID().uuidString)","titulo":"Toma sin registrar","mensaje":"Nadie registró","fecha":"2026-12-06T14:00:00Z"},
          {"id":"x-2","tipo":"nuevo_tipo","familiarID":"\(familiar.uuidString)","familiarNombre":"Rosa","medicamentoID":null,"titulo":"Otro","mensaje":"Algo","fecha":"2026-12-06T15:00:00Z"}
        ]
        """.utf8)
        let lista = try APIClient.decoder.decode([AvisoRed].self, from: json)
        #expect(lista.map(\.tipo) == [.tomaSinRegistrar, .otro])
        #expect(lista[0].tipo.modulo == .medicamentos)
    }

    @Test("Cada aviso se notifica una sola vez")
    func notificaUnaVez() throws {
        let nombre = "TomasRedTests.\(UUID().uuidString)"
        let defaults = try #require(UserDefaults(suiteName: nombre))
        defer { defaults.removePersistentDomain(forName: nombre) }
        let store = AvisosRed(defaults: defaults)
        let aviso = AvisoRed(id: "toma-1", tipo: .tomaSinRegistrar, familiarID: UUID(), familiarNombre: "Rosa",
                             medicamentoID: nil, titulo: "Toma sin registrar", mensaje: "Nadie registró", fecha: .now)
        #expect(store.nuevos(en: [aviso]).count == 1)
        store.marcarNotificados([aviso])
        #expect(store.nuevos(en: [aviso]).isEmpty)
    }

    @Test("El inventario indica cuándo resurtir")
    func inventario() {
        var medicamento = Medication(recipientID: UUID(), name: "Metformina", dose: "850", startDate: "2026-01-01", refillThresholdDays: 3)
        #expect(!medicamento.necesitaResurtido)
        #expect(medicamento.diasRestantesTexto == nil)
        medicamento.daysLeft = 3
        #expect(medicamento.necesitaResurtido)
        #expect(medicamento.diasRestantesTexto == "Alcanza para 3 días")
        medicamento.daysLeft = 0
        #expect(medicamento.diasRestantesTexto == "Sin existencias")
        medicamento.daysLeft = 10
        #expect(!medicamento.necesitaResurtido)
    }
}
