import Foundation
import Testing
@testable import CruzContigo

@MainActor
struct AlertasAyudaTests {
    @Test("La respuesta de una alerta enviada se lee con los avisados")
    func enviada() throws {
        let json = Data("""
        {"alerta":{"id":"\(UUID().uuidString.lowercased())","familiarID":"\(UUID().uuidString.lowercased())","canal":"emergencias","creadaPor":"Rosa","esTuya":true,"estado":"enviada","atendidaPor":null,"atendidaEn":null,"creadaEn":"2026-12-06T18:00:00Z"},"notificados":2}
        """.utf8)
        let enviada = try APIClient.decoder.decode(AlertaEnviada.self, from: json)
        #expect(enviada.notificados == 2)
        #expect(enviada.alerta.canal == .emergencias)
        #expect(enviada.alerta.estado == .enviada)
        #expect(enviada.alerta.atendidaPor == nil)
    }

    @Test("El canal se envía como lo espera la API")
    func cuerpo() throws {
        let json = try #require(JSONSerialization.jsonObject(with: APIClient.encoder.encode(DatosAlerta(canal: .contactoEmergencia))) as? [String: Any])
        #expect(json["canal"] as? String == "contacto_emergencia")
    }

    @Test("El aviso de ayuda se reconoce")
    func aviso() throws {
        let json = Data("""
        {"id":"alerta-1","tipo":"alerta_ayuda","familiarID":"\(UUID().uuidString)","familiarNombre":"Rosa","medicamentoID":null,"titulo":"Solicitud de ayuda: Rosa","mensaje":"Ana pidió ayuda.","fecha":"2026-12-06T18:00:00Z"}
        """.utf8)
        #expect(try APIClient.decoder.decode(AvisoRed.self, from: json).tipo == .alertaAyuda)
    }
}

@MainActor
struct HistorialAlertasTests {
    @Test("El historial está en el perfil y el aviso de ayuda lleva a él")
    func modulo() {
        var familiar = Familiar(nombre: "Rosa", apellidos: "López", fechaNacimiento: Date(), parentesco: .madre, tipoCuidado: .adultoMayor)
        familiar.rol = "temporal"
        #expect(familiar.modulosVisibles.contains(.alertas))
        familiar.rol = "profesional"
        #expect(!familiar.modulosVisibles.contains(.alertas))
        #expect(TipoAviso.alertaAyuda.modulo == .alertas)
        #expect(Modulo.alertas.esPorFamiliar)
    }
}
