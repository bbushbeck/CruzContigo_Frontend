import Foundation
import Testing
@testable import CruzContigo

final class ServidorFridaSimulado: URLProtocol {
    enum Respuesta {
        case http(Int, String)
        case falla(URLError.Code)
        case silencio
    }

    nonisolated(unsafe) static var respuesta: Respuesta = .silencio
    nonisolated(unsafe) static var pedidos: [URLRequest] = []
    nonisolated(unsafe) static var cuerpos: [Data] = []

    override class func canInit(with request: URLRequest) -> Bool { true }
    override class func canonicalRequest(for request: URLRequest) -> URLRequest { request }

    override func startLoading() {
        Self.pedidos.append(request)
        Self.cuerpos.append(Self.leerCuerpo(request))
        switch Self.respuesta {
        case .http(let codigo, let cuerpo):
            let http = HTTPURLResponse(url: request.url!, statusCode: codigo, httpVersion: "HTTP/1.1", headerFields: nil)!
            client?.urlProtocol(self, didReceive: http, cacheStoragePolicy: .notAllowed)
            client?.urlProtocol(self, didLoad: Data(cuerpo.utf8))
            client?.urlProtocolDidFinishLoading(self)
        case .falla(let codigo):
            client?.urlProtocol(self, didFailWithError: URLError(codigo))
        case .silencio:
            break
        }
    }

    override func stopLoading() {}

    private static func leerCuerpo(_ request: URLRequest) -> Data {
        if let cuerpo = request.httpBody { return cuerpo }
        guard let flujo = request.httpBodyStream else { return Data() }
        flujo.open()
        defer { flujo.close() }
        var datos = Data()
        var bufer = [UInt8](repeating: 0, count: 4096)
        while flujo.hasBytesAvailable {
            let leidos = flujo.read(&bufer, maxLength: bufer.count)
            guard leidos > 0 else { break }
            datos.append(bufer, count: leidos)
        }
        return datos
    }
}

@MainActor
@Suite(.serialized)
struct FridaServidorTests {
    static let interpretacionReal = """
        {"intencion":"medicamentos","periodo":"hoy","pendientes":false,"accion":"consultar","familiar":"mi mamá","orientacion":{"categoria":"ninguno","detalle":"ninguno","tono":"neutral","tema":"ninguno","enfoque":"normal"}}
        """

    @discardableResult
    private func conServidor<T>(_ respuesta: ServidorFridaSimulado.Respuesta, _ prueba: () async throws -> T) async rethrows -> T {
        let tokenPrevio = AuthTokenStore.shared.cargar()
        try? AuthTokenStore.shared.guardar("token-de-prueba")
        ServidorFridaSimulado.respuesta = respuesta
        ServidorFridaSimulado.pedidos = []
        ServidorFridaSimulado.cuerpos = []
        FridaServidor.protocolosAdicionales = [ServidorFridaSimulado.self]
        FridaServidor.fallaReciente = nil
        defer {
            FridaServidor.protocolosAdicionales = []
            FridaServidor.fallaReciente = nil
            if let tokenPrevio {
                try? AuthTokenStore.shared.guardar(tokenPrevio)
            } else {
                AuthTokenStore.shared.eliminar()
            }
        }
        return try await prueba()
    }

    private func interpretar() async throws -> FridaServidor.Interpretacion {
        try await FridaServidor.interpretar(
            ultimoMensaje: "¿Qué medicamentos toma mi mamá hoy?", detallesCubiertos: [],
            respuestasRecientes: [], relatoPrevio: nil
        )
    }

    @Test func decodificaLaInterpretacionRealYEnviaElToken() async throws {
        let respuesta = try await conServidor(.http(200, Self.interpretacionReal)) { try await interpretar() }
        #expect(respuesta.intencion == "medicamentos")
        #expect(respuesta.periodo == "hoy")
        #expect(!respuesta.pendientes)
        #expect(respuesta.accion == "consultar")
        #expect(respuesta.familiar == "mi mamá")
        #expect(respuesta.orientacion.enfoque == "normal")

        let pedido = try #require(ServidorFridaSimulado.pedidos.first)
        #expect(pedido.httpMethod == "POST")
        #expect(pedido.url?.path().hasSuffix("/frida/interpretar") == true)
        #expect(pedido.value(forHTTPHeaderField: "Authorization") == "Bearer token-de-prueba")
        let cuerpo = try #require(ServidorFridaSimulado.cuerpos.first)
        let json = try #require(JSONSerialization.jsonObject(with: cuerpo) as? [String: Any])
        #expect(json["ultimoMensaje"] as? String == "¿Qué medicamentos toma mi mamá hoy?")
    }

    @Test func aceptaFamiliarNulo() async throws {
        let cuerpo = Self.interpretacionReal.replacingOccurrences(of: "\"mi mamá\"", with: "null")
        let respuesta = try await conServidor(.http(200, cuerpo)) { try await interpretar() }
        #expect(respuesta.familiar == nil)
        #expect(FridaServidor.fallaReciente == nil)
    }

    @Test func decodificaLaSeleccionDelResumen() async throws {
        let seleccion = try await conServidor(.http(200, #"{"seleccion":[2,3,5]}"#)) {
            try await FridaServidor.seleccionarResumen(["uno", "dos", "tres", "cuatro", "cinco"])
        }
        #expect(seleccion == [2, 3, 5])
        #expect(ServidorFridaSimulado.pedidos.first?.url?.path().hasSuffix("/frida/resumen") == true)
    }

    @Test func decodificaLaRedaccion() async throws {
        let sugerencia = SugerenciaNotaFrida(categoria: "ninguno", detalle: "ninguno", tono: "dificil", yaPreguntados: [])
        let texto = try await conServidor(.http(200, #"{"respuesta":"  Gracias por contármelo.  "}"#)) {
            try await FridaServidor.redactar(
                ultimoMensaje: "Hoy fue un día pesado", historial: [], sugerencia: sugerencia,
                pregunta: nil, respuestaGuia: "Te leo.", recibeCuidados: false
            )
        }
        #expect(texto == "Gracias por contármelo.")
        #expect(ServidorFridaSimulado.pedidos.first?.url?.path().hasSuffix("/frida/redactar") == true)
    }

    @Test func unErrorJSONDelServidorSeLeeComoMensaje() async {
        await conServidor(.http(503, #"{"error":"El modelo no está disponible"}"#)) {
            await #expect {
                try await interpretar()
            } throws: { error in
                guard case APIError.servidor(let mensaje) = error else { return false }
                return mensaje == "El modelo no está disponible"
            }
        }
    }

    @Test(.timeLimit(.minutes(1)))
    func un502DeCloudflareEnTextoPlanoLanzaErrorSinColgarse() async {
        await conServidor(.http(502, "error code: 502")) {
            await #expect {
                try await interpretar()
            } throws: { error in
                guard case APIError.http(502) = error else { return false }
                return true
            }
            #expect(FridaServidor.fallaReciente == nil)
        }
    }

    @Test func unTiempoAgotadoLanzaErrorDeRedYPausaLosIntentos() async {
        await conServidor(.falla(.timedOut)) {
            await #expect {
                try await interpretar()
            } throws: { error in
                guard case APIError.red(let causa) = error else { return false }
                return (causa as? URLError)?.code == .timedOut
            }
            #expect(FridaServidor.fallaReciente.map { Date.now.timeIntervalSince($0) < 1 } == true)
            #expect(FridaServidor.pausaTrasFalla == 60)

            await #expect {
                try await interpretar()
            } throws: { error in
                guard case FridaServidor.Falla.enPausa = error else { return false }
                return true
            }
            #expect(ServidorFridaSimulado.pedidos.count == 1)
        }
    }

    @Test(.timeLimit(.minutes(1)))
    func unServidorQueNoContestaSeCortaALosSeisSegundos() async {
        let inicio = Date.now
        await conServidor(.silencio) {
            await #expect {
                try await interpretar()
            } throws: { error in
                guard case APIError.red = error else { return false }
                return true
            }
            #expect(FridaServidor.fallaReciente != nil)
        }
        let duracion = Date.now.timeIntervalSince(inicio)
        #expect(duracion >= 5.5 && duracion < 9)
    }

    @Test func unExitoLimpiaLaFallaPasadaLaPausa() async throws {
        try await conServidor(.http(200, Self.interpretacionReal)) {
            FridaServidor.fallaReciente = Date.now.addingTimeInterval(-(FridaServidor.pausaTrasFalla + 1))
            _ = try await interpretar()
            #expect(FridaServidor.fallaReciente == nil)
        }
    }

    @Test func dentroDeLaPausaNoSeHaceNingunPedido() async {
        await conServidor(.http(200, Self.interpretacionReal)) {
            FridaServidor.fallaReciente = Date.now.addingTimeInterval(-(FridaServidor.pausaTrasFalla - 5))
            await #expect(throws: FridaServidor.Falla.self) { try await interpretar() }
            #expect(ServidorFridaSimulado.pedidos.isEmpty)
        }
    }
}
