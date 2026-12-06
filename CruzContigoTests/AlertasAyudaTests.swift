import Foundation
import Testing
@testable import CruzContigo

@MainActor
struct AlertasAyudaTests {
    @Test("Sin permiso de ubicación la solicitud no incluye coordenadas")
    func sinUbicacion() throws {
        let datos = try APIClient.encoder.encode(DatosAlerta(destino: .emergencias))
        let json = try #require(JSONSerialization.jsonObject(with: datos) as? [String: Any])
        #expect(json["destino"] as? String == "emergencias")
        #expect(json["ubicacion"] == nil)
    }

    @Test("Con permiso se envían latitud, longitud y precisión")
    func conUbicacion() throws {
        let ubicacion = UbicacionAlerta(latitud: 25.6866, longitud: -100.3161, precision: 12)
        let datos = try APIClient.encoder.encode(DatosAlerta(destino: .cruzRoja, ubicacion: ubicacion))
        let json = try #require(JSONSerialization.jsonObject(with: datos) as? [String: Any])
        let enviada = try #require(json["ubicacion"] as? [String: Any])
        #expect(json["destino"] as? String == "cruz_roja")
        #expect(enviada["latitud"] as? Double == 25.6866)
        #expect(enviada["precision"] as? Int == 12)
    }

    @Test("La respuesta indica cuántas personas de la red fueron avisadas")
    func respuesta() throws {
        let json = Data("""
        {"notificados":2,"alerta":{"id":"\(UUID().uuidString)","familiarID":"\(UUID().uuidString)","destino":"emergencias","detalle":null,"creadaPor":"Rosa","esTuya":true,"ubicacion":null,"estado":"enviada","atendidaPor":null,"atendidaEn":null,"creadaEn":"2026-12-06T14:00:00Z"}}
        """.utf8)
        let enviada = try APIClient.decoder.decode(AlertaEnviada.self, from: json)
        #expect(enviada.notificados == 2)
        #expect(enviada.alerta.estado == .enviada)
        #expect(enviada.alerta.destino == .emergencias)
    }

    @Test("El historial muestra quién atendió la alerta y su ubicación")
    func historial() throws {
        let json = Data("""
        [{"id":"\(UUID().uuidString)","familiarID":"\(UUID().uuidString)","destino":"contacto","detalle":"Ana","creadaPor":"Rosa","esTuya":false,"ubicacion":{"latitud":25.68,"longitud":-100.31,"precision":10},"estado":"atendida","atendidaPor":"Luis","atendidaEn":"2026-12-06T14:10:00Z","creadaEn":"2026-12-06T14:00:00Z"}]
        """.utf8)
        let alertas = try APIClient.decoder.decode([AlertaAyuda].self, from: json)
        #expect(alertas.first?.estado == .atendida)
        #expect(alertas.first?.atendidaPor == "Luis")
        #expect(alertas.first?.ubicacion?.enlaceMapa != nil)
        #expect(Modulo.delPerfil.contains(.alertas))
        #expect(TipoAviso.alertaAyuda.modulo == .alertas)
    }
}
