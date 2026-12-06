import Foundation
import Testing
@testable import CruzContigo

struct DirectorioCruzRojaTests {
    private func digitos(_ telefono: String) -> Int { telefono.filter(\.isNumber).count }

    @Test("Cada sede tiene dirección y al menos un teléfono de 10 dígitos")
    func sedesCompletas() {
        #expect(!DirectorioCruzRoja.sedes.isEmpty)
        for sede in DirectorioCruzRoja.sedes {
            #expect(!sede.direccion.isEmpty, "\(sede.nombre) sin dirección")
            let telefonos = [sede.telefono, sede.urgencias].compactMap { $0 }
            #expect(!telefonos.isEmpty, "\(sede.nombre) sin teléfono")
            let validos = telefonos.filter { digitos($0) == 10 }
            #expect(validos.count == telefonos.count, "\(sede.nombre) con teléfono inválido")
        }
        #expect(Set(DirectorioCruzRoja.sedes.map(\.id)).count == DirectorioCruzRoja.sedes.count)
    }

    @Test("Hay cursos de primeros auxilios y uno para personas cuidadoras")
    func cursos() {
        let cursos = DirectorioCruzRoja.cursos
        let deAuxilios = cursos.filter { $0.nombre.localizedCaseInsensitiveContains("primeros auxilios") }
        let paraCuidadores = cursos.filter(\.paraCuidadores)
        let incompletos = cursos.filter { $0.duracion.isEmpty || $0.detalle.isEmpty }
        #expect(!deAuxilios.isEmpty)
        #expect(!paraCuidadores.isEmpty)
        #expect(incompletos.isEmpty)
        #expect(digitos(DirectorioCruzRoja.telefonoCursos) == 10)
    }

    @Test("Sin validación de Cruz Roja la información se marca como ilustrativa")
    func verificacion() {
        let verificacion = DirectorioCruzRoja.verificacion
        #expect(!verificacion.esValidada)
        #expect(verificacion.titulo == "Información ilustrativa")
        #expect(verificacion.detalle.contains("cruzrojanuevoleon.org"))

        let validada = VerificacionCruzRoja.validada(por: "Cruz Roja Nuevo León", fecha: Date())
        #expect(validada.esValidada)
        #expect(validada.titulo == "Información validada")
    }

    @Test("El directorio y los avisos de Cruz Roja ya no están pendientes")
    func modulosDisponibles() {
        #expect(Modulo.ayuda.disponible)
        #expect(Modulo.comunidad.disponible)
    }

    @Test("La línea de urgencias es la misma del botón de emergencia")
    func urgencias() {
        #expect(DirectorioCruzRoja.urgencias.filter(\.isNumber) == "8114771477")
        #expect(DirectorioCruzRoja.sitio != nil && DirectorioCruzRoja.donativos != nil && DirectorioCruzRoja.whatsAppCursos != nil)
    }
}
