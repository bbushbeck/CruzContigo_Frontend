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


private final class RespuestasAlertaRNF09: URLProtocol, @unchecked Sendable {
    override class func canInit(with request: URLRequest) -> Bool { true }

    override class func canonicalRequest(for request: URLRequest) -> URLRequest { request }

    override func startLoading() {
        guard let url = request.url else { return }
        if url.host == "sin-red.test" {
            client?.urlProtocol(self, didFailWithError: URLError(.notConnectedToInternet))
            return
        }
        let status = url.host == "servidor.test" ? 503 : 201
        let body = status == 503 ? #"{"error":"Servicio no disponible"}"# : #"{"alerta":null,"notificados":2}"#
        let response = HTTPURLResponse(url: url, statusCode: status, httpVersion: "HTTP/1.1", headerFields: ["Content-Type": "application/json"])!
        client?.urlProtocol(self, didReceive: response, cacheStoragePolicy: .notAllowed)
        client?.urlProtocol(self, didLoad: Data(body.utf8))
        client?.urlProtocolDidFinishLoading(self)
    }

    override func stopLoading() {}
}

@MainActor
struct ConfiabilidadAlertasTests {
    private func servicio(_ host: String) -> AlertasAyudaService {
        let config = URLSessionConfiguration.ephemeral
        config.protocolClasses = [RespuestasAlertaRNF09.self]
        let cliente = APIClient(baseURL: URL(string: "https://\(host)")!, session: URLSession(configuration: config), token: "token-de-prueba")
        return AlertasAyudaService(clienteConfigurado: cliente)
    }

    @Test("RNF-09: perder conexión no confirma registro")
    func sinConexion() async {
        do {
            _ = try await servicio("sin-red.test").enviar(.redCuidado, familiarID: UUID(), id: UUID())
            Issue.record("Se devolvió éxito sin conexión")
        } catch APIError.red {
        } catch {
            Issue.record("Error inesperado: \(error)")
        }
    }

    @Test("RNF-09: HTTP 503 no confirma registro")
    func servidorCaido() async {
        do {
            _ = try await servicio("servidor.test").enviar(.redCuidado, familiarID: UUID(), id: UUID())
            Issue.record("Se devolvió éxito con HTTP 503")
        } catch APIError.servidor {
        } catch {
            Issue.record("Error inesperado: \(error)")
        }
    }

    @Test("RNF-09: respuesta 2xx inválida no confirma registro")
    func respuestaInvalida() async {
        do {
            _ = try await servicio("respuesta-invalida.test").enviar(.redCuidado, familiarID: UUID(), id: UUID())
            Issue.record("Se devolvió éxito sin una alerta válida")
        } catch APIError.decodificacion {
        } catch {
            Issue.record("Error inesperado: \(error)")
        }
    }

    @Test("RNF-09: reintentos conservan el identificador de la solicitud")
    func reintento() throws {
        let id = UUID()
        let datos = DatosAlerta(canal: .redCuidado, id: id)
        for _ in 0..<2 {
            let json = try #require(JSONSerialization.jsonObject(with: APIClient.encoder.encode(datos)) as? [String: Any])
            #expect((json["id"] as? String).flatMap { UUID(uuidString: $0) } == id)
        }
    }

    @Test("RNF-09: una confirmación sin autor ni fecha es inválida")
    func confirmacionIncompleta() throws {
        let json = Data("""
        {"id":"\(UUID())","familiarID":"\(UUID())","canal":"red_cuidado","creadaPor":"Rosa","esTuya":true,"estado":"atendida","estadoReal":"confirmada","atendidaPor":null,"atendidaEn":null,"creadaEn":"2026-12-06T18:00:00Z"}
        """.utf8)
        let alerta = try APIClient.decoder.decode(AlertaAyuda.self, from: json)
        #expect(!alerta.estadoVerificado)
    }

    @Test("RNF-09: HTTP 503 al confirmar no devuelve una alerta atendida")
    func falloConfirmacion() async throws {
        let json = Data("""
        {"id":"\(UUID())","familiarID":"\(UUID())","canal":"red_cuidado","creadaPor":"Rosa","esTuya":false,"estado":"enviada","estadoReal":"registrada","atendidaPor":null,"atendidaEn":null,"creadaEn":"2026-12-06T18:00:00Z"}
        """.utf8)
        let alerta = try APIClient.decoder.decode(AlertaAyuda.self, from: json)
        do {
            _ = try await servicio("servidor.test").atender(alerta)
            Issue.record("Se devolvió confirmación con HTTP 503")
        } catch APIError.servidor {
        } catch {
            Issue.record("Error inesperado: \(error)")
        }
    }
}
