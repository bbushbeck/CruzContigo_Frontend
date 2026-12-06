import Foundation
import Testing
@testable import CruzContigo

@MainActor
struct TareasTests {
    @Test("La lista de tareas se lee con responsable y estado")
    func lista() throws {
        let miembro = UUID()
        let json = Data("""
        {"puedeEditar":true,"responsables":[{"id":"\(miembro.uuidString.lowercased())","nombre":"Ana"}],
         "tareas":[{"id":"\(UUID().uuidString)","tipo":"acompanamiento","titulo":"Turno de noche","inicio":"2026-12-07T03:00:00Z","fin":"2026-12-07T11:00:00Z","estado":"en_curso","responsableID":"\(miembro.uuidString.lowercased())","responsable":"Ana","esMia":true}]}
        """.utf8)
        let lista = try APIClient.decoder.decode(ListaTareas.self, from: json)
        #expect(lista.puedeEditar)
        #expect(lista.tareas.first?.tipo == .acompanamiento)
        #expect(lista.tareas.first?.estado == .enCurso)
        #expect(lista.tareas.first?.responsableID == miembro)
        #expect(lista.responsables.first?.id == miembro)
    }

    @Test("Una tarea necesita título y un fin posterior al inicio")
    func validacion() {
        let inicio = Date()
        #expect(DatosTarea(titulo: "Baño", inicio: inicio).esValida)
        #expect(!DatosTarea(titulo: "  ", inicio: inicio).esValida)
        #expect(!DatosTarea(titulo: "Noche", inicio: inicio, fin: inicio.addingTimeInterval(-60)).esValida)
        #expect(DatosTarea(titulo: "Noche", inicio: inicio, fin: inicio.addingTimeInterval(3600)).esValida)
    }

    @Test("El estado avanza de pendiente a completada y una cancelada se reabre")
    func estados() {
        #expect(EstadoTarea.pendiente.siguiente == .enCurso)
        #expect(EstadoTarea.enCurso.siguiente == .completada)
        #expect(EstadoTarea.completada.siguiente == .pendiente)
        #expect(EstadoTarea.cancelada.siguiente == .pendiente)
        #expect(EstadoTarea.cancelada.cerrada)
        #expect(!EstadoTarea.enCurso.cerrada)
    }

    @Test("Solo se envían los campos que acepta la API")
    func cuerpo() throws {
        let datos = DatosTarea(tipo: .aseo, titulo: "Baño", inicio: Date(timeIntervalSince1970: 0))
        let json = try #require(JSONSerialization.jsonObject(with: APIClient.encoder.encode(datos)) as? [String: Any])
        #expect(Set(json.keys) == ["tipo", "titulo", "inicio"])
        #expect(json["tipo"] as? String == "aseo")
    }

    @Test("El acceso temporal ve sus tareas pero no la ficha sin permiso")
    func modulosTemporal() {
        var familiar = Familiar(nombre: "Ana", apellidos: "López", fechaNacimiento: Date(), parentesco: .madre, tipoCuidado: .adultoMayor)
        familiar.rol = "temporal"
        #expect(familiar.modulosVisibles.contains(.tareas))
        #expect(!familiar.modulosVisibles.contains(.fichaMedica))
        familiar.rol = "cocuidador"
        #expect(familiar.modulosVisibles.contains(.tareas))
    }
}
