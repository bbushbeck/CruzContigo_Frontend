import Foundation
import Testing
@testable import CruzContigo

@MainActor
struct TareasTests {
    private func familiar(rol: String, permisoFicha: Bool? = nil) -> Familiar {
        var familiar = Familiar(nombre: "Luis", apellidos: "Pérez", fechaNacimiento: Date(), parentesco: .padre, tipoCuidado: .adultoMayor)
        familiar.rol = rol
        familiar.permisoFicha = permisoFicha
        return familiar
    }

    @Test("Un acceso temporal ve tareas y recordatorios, pero no la ficha ni las citas sin permiso")
    func temporal() {
        let sinPermiso = familiar(rol: "temporal", permisoFicha: false)
        #expect(sinPermiso.modulosVisibles.contains(.tareas))
        #expect(sinPermiso.modulosVisibles.contains(.recordatorios))
        #expect(!sinPermiso.modulosVisibles.contains(.citas))
        #expect(!sinPermiso.modulosVisibles.contains(.fichaMedica))
        let conPermiso = familiar(rol: "temporal", permisoFicha: true)
        #expect(conPermiso.modulosVisibles.contains(.citas))
        #expect(familiar(rol: "cocuidador").modulosVisibles.contains(.tareas))
    }

    @Test("Un turno necesita hora de fin posterior al inicio")
    func validacion() {
        let inicio = Date()
        #expect(DatosTarea(titulo: "Bañar", inicio: inicio).esValida)
        #expect(!DatosTarea(titulo: "  ", inicio: inicio).esValida)
        #expect(!DatosTarea(tipo: .turno, titulo: "Noche", inicio: inicio).esValida)
        #expect(DatosTarea(tipo: .turno, titulo: "Noche", inicio: inicio, fin: inicio.addingTimeInterval(3600)).esValida)
        #expect(!DatosTarea(tipo: .turno, titulo: "Noche", inicio: inicio, fin: inicio.addingTimeInterval(-60)).esValida)
    }

    @Test("El estado avanza de pendiente a en curso a hecha")
    func estados() {
        #expect(EstadoTarea.pendiente.siguiente == .enCurso)
        #expect(EstadoTarea.enCurso.siguiente == .hecha)
        #expect(EstadoTarea.hecha.siguiente == .pendiente)
    }

    @Test("La lista de tareas se decodifica con responsable y estado")
    func decodifica() throws {
        let json = Data("""
        {"puedeEditar":false,"responsables":[],"tareas":[{"id":"\(UUID().uuidString)","familiarID":"\(UUID().uuidString)","tipo":"turno","titulo":"Noche","detalle":null,"responsableID":"\(UUID().uuidString)","responsableNombre":"Ana","inicio":"2026-12-06T02:00:00Z","fin":"2026-12-06T10:00:00Z","estado":"en_curso","esMia":true}]}
        """.utf8)
        let lista = try APIClient.decoder.decode(ListaTareas.self, from: json)
        #expect(lista.tareas.first?.estado == .enCurso)
        #expect(lista.tareas.first?.tipo == .turno)
        #expect(lista.tareas.first?.esMia == true)
    }
}
