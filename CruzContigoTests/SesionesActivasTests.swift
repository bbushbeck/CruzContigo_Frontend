import Foundation
import Testing
@testable import CruzContigo

@MainActor
struct SesionesActivasTests {
    @MainActor
    private final class ServicioFalso: ServicioSesiones {
        var lista: [SesionActiva]
        var cerradas: [UUID] = []
        var cerroLasDemas = false

        init(_ lista: [SesionActiva]) { self.lista = lista }

        func sesiones() async throws -> [SesionActiva] { lista }
        func cerrarSesion(_ id: UUID) async throws { cerradas.append(id) }
        func cerrarLasDemas() async throws { cerroLasDemas = true }
    }

    private static func sesion(_ dispositivo: String?, esEsta: Bool = false) -> SesionActiva {
        SesionActiva(id: UUID(), dispositivo: dispositivo, plataforma: "ios", ultimoAcceso: Date(), esEsta: esEsta)
    }

    @Test("Decodifica la lista del servidor")
    func decodifica() throws {
        let json = """
        [{"id":"\(UUID().uuidString.lowercased())","dispositivo":"iPhone · iOS 27.0","plataforma":"ios","ultimoAcceso":"2026-12-06T18:00:00Z","esEsta":true},
         {"id":"\(UUID().uuidString.lowercased())","dispositivo":null,"plataforma":"android","ultimoAcceso":null,"esEsta":false}]
        """
        let sesiones = try APIClient.decoder.decode([SesionActiva].self, from: Data(json.utf8))
        #expect(sesiones[0].nombreVisible == "iPhone · iOS 27.0")
        #expect(sesiones[0].detalle() == "Este teléfono")
        #expect(sesiones[1].nombreVisible == "Teléfono Android")
        #expect(sesiones[1].detalle() == "Sin uso registrado")
    }

    @Test("Un User-Agent del sistema no se muestra como nombre")
    func nombreGenerico() {
        #expect(Self.sesion("CruzContigo/1 CFNetwork/3860 Darwin/25.0").nombreVisible == "iPhone")
        #expect(Self.sesion("").nombreVisible == "iPhone")
    }

    @Test("Cerrar la sesión de un teléfono perdido la quita de la lista")
    func cerrarUna() async {
        let actual = Self.sesion("iPhone · iOS 27.0", esEsta: true)
        let perdido = Self.sesion("iPhone · iOS 18.6")
        let servicio = ServicioFalso([actual, perdido])
        let viewModel = SesionesActivasViewModel(servicio: servicio)
        await viewModel.cargar()
        await viewModel.cerrar(perdido)
        #expect(servicio.cerradas == [perdido.id])
        #expect(viewModel.sesiones == [actual])

        await viewModel.cerrar(actual)
        #expect(servicio.cerradas == [perdido.id])
    }

    @Test("Cerrar las demás conserva solo este teléfono")
    func cerrarLasDemas() async {
        let actual = Self.sesion("iPhone · iOS 27.0", esEsta: true)
        let servicio = ServicioFalso([actual, Self.sesion("iPad"), Self.sesion(nil)])
        let viewModel = SesionesActivasViewModel(servicio: servicio)
        await viewModel.cargar()
        #expect(viewModel.otras.count == 2)
        await viewModel.cerrarLasDemas()
        #expect(servicio.cerroLasDemas)
        #expect(viewModel.sesiones == [actual])
    }
}
