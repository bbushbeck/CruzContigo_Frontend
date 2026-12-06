//
//  DirectorioCruzRoja.swift
//  CruzContigo
//

import Foundation

struct SedeCruzRoja: Identifiable, Hashable {
    let nombre: String
    let direccion: String
    let telefono: String?
    let urgencias: String?
    let horario: String

    var id: String { nombre }
}

struct ServicioCruzRoja: Identifiable, Hashable {
    let nombre: String
    let detalle: String
    let icono: String

    var id: String { nombre }
}

struct CursoCruzRoja: Identifiable, Hashable {
    let nombre: String
    let duracion: String
    let detalle: String
    var paraCuidadores = false

    var id: String { nombre }
}

enum VerificacionCruzRoja: Equatable {
    case validada(por: String, fecha: Date)
    case ilustrativa(fuente: String, consultada: Date)

    var titulo: String {
        switch self {
        case .validada: "Información validada"
        case .ilustrativa: "Información ilustrativa"
        }
    }

    var detalle: String {
        switch self {
        case .validada(let por, let fecha):
            "Validada por \(por) el \(fecha.formatted(date: .long, time: .omitted))."
        case .ilustrativa(let fuente, let consultada):
            "Tomada de \(fuente) el \(consultada.formatted(date: .long, time: .omitted)). Aún no la confirma Cruz Roja: llama antes de acudir."
        }
    }

    var esValidada: Bool {
        if case .validada = self { return true }
        return false
    }
}

enum DirectorioCruzRoja {
    static let verificacion = VerificacionCruzRoja.ilustrativa(
        fuente: "cruzrojanuevoleon.org",
        consultada: ISO8601DateFormatter().date(from: "2026-12-06T18:00:00Z") ?? .distantPast
    )

    static let urgencias = "(81) 1477 1477"
    static let telefonoCursos = "(81) 1477 1464"
    static let whatsAppCursos = URL(string: "https://wa.me/5218118284460")
    static let sitio = URL(string: "https://cruzrojanuevoleon.org")
    static let donativos = URL(string: "https://cruzrojanuevoleon.org/donativos")

    static let sedes: [SedeCruzRoja] = [
        SedeCruzRoja(
            nombre: "Monterrey · Delegación",
            direccion: "Av. Alfonso Reyes 2503 Nte., Col. Del Prado, Monterrey, C.P. 64410",
            telefono: "(81) 1477 1482",
            urgencias: "(81) 1477 1477",
            horario: "Unidad médica de 8:00 a 20:00 · Ambulancias las 24 horas"
        ),
        SedeCruzRoja(
            nombre: "San Pedro · Unidad Corregidora",
            direccion: "Corregidora 521 Nte., Centro, San Pedro Garza García, C.P. 66200",
            telefono: "(81) 1477 1921",
            urgencias: nil,
            horario: "Todos los días, las 24 horas"
        ),
        SedeCruzRoja(
            nombre: "Monterrey · Unidad Lincoln",
            direccion: "Av. Lincoln 4001, Col. Puerta de Hierro, Monterrey, C.P. 64346",
            telefono: "(81) 1493 2732",
            urgencias: nil,
            horario: "Lunes a viernes de 14:00 a 20:00 · Sábado de 8:00 a 20:00"
        ),
        SedeCruzRoja(
            nombre: "Escobedo",
            direccion: "Av. Benito Juárez S/N, Col. Las Encinas, Escobedo, C.P. 66050",
            telefono: "(81) 1493 2730",
            urgencias: nil,
            horario: "Todos los días de 8:00 a 20:00"
        ),
        SedeCruzRoja(
            nombre: "Santa Catarina",
            direccion: "Av. Luis Donaldo Colosio 150, Col. San Francisco, Santa Catarina, C.P. 66368",
            telefono: "(81) 1477 1927",
            urgencias: nil,
            horario: "Lunes a viernes de 14:00 a 20:00 · Sábado de 8:00 a 20:00"
        ),
        SedeCruzRoja(
            nombre: "Linares",
            direccion: "Av. Jesús Ramal Garza 101, Col. Centro, Linares, C.P. 67700",
            telefono: "(82) 6268 1772",
            urgencias: "(82) 1212 1515",
            horario: "Base: lunes a viernes de 12:00 a 20:00, sábado de 8:00 a 16:00 · Ambulancias las 24 horas"
        ),
        SedeCruzRoja(
            nombre: "Allende",
            direccion: "Niño Artillero 106 Ote., Centro, Allende",
            telefono: "(82) 6268 1772",
            urgencias: "(82) 6268 1771",
            horario: "Ambulancias las 24 horas"
        ),
        SedeCruzRoja(
            nombre: "General Terán",
            direccion: "C. Reforma 1325, Centro, General Terán, C.P. 67400",
            telefono: nil,
            urgencias: "(82) 6267 1177",
            horario: "Ambulancias las 24 horas"
        ),
        SedeCruzRoja(
            nombre: "Montemorelos",
            direccion: "Manuel Acuña S/N, Gil de Leyva, Montemorelos",
            telefono: "(82) 6268 1772",
            urgencias: "(82) 6263 3305",
            horario: "Ambulancias las 24 horas"
        ),
        SedeCruzRoja(
            nombre: "Sabinas Hidalgo",
            direccion: "Lázaro Cárdenas 200, Col. Francisco Villa, Sabinas Hidalgo",
            telefono: "(82) 4102 6144",
            urgencias: "(82) 4242 0917",
            horario: "Ambulancias las 24 horas"
        ),
    ]

    static let servicios: [ServicioCruzRoja] = [
        ServicioCruzRoja(
            nombre: "Ambulancias y rescate",
            detalle: "Atención prehospitalaria las 24 horas, rescate urbano, vehicular, en alturas y en estructuras colapsadas.",
            icono: "cross.case.fill"
        ),
        ServicioCruzRoja(
            nombre: "Unidades de atención médica",
            detalle: "Urgencias, consulta general, observación, curaciones, suturas menores, retiro de puntos, nebulizaciones, glucosa capilar, signos vitales y certificados de salud.",
            icono: "stethoscope"
        ),
        ServicioCruzRoja(
            nombre: "Atención psicológica",
            detalle: "Para mayores de 18 años en las unidades de Monterrey y San Pedro. Citas por WhatsApp al 81 1591 2458.",
            icono: "brain.head.profile"
        ),
        ServicioCruzRoja(
            nombre: "Atención a desastres",
            detalle: "Rescate, evaluación de daños, centros de acopio y entrega de ayuda humanitaria.",
            icono: "house.and.flag.fill"
        ),
        ServicioCruzRoja(
            nombre: "Brigadas de salud",
            detalle: "Asistencia médica y prevención en comunidades vulnerables.",
            icono: "person.3.fill"
        ),
        ServicioCruzRoja(
            nombre: "Escuela de Cruz Roja",
            detalle: "Bachillerato en Enfermería General, Bachillerato en Urgencias Médicas y Técnico en Urgencias Médicas.",
            icono: "graduationcap.fill"
        ),
    ]

    static let cursos: [CursoCruzRoja] = [
        CursoCruzRoja(
            nombre: "Primeros auxilios para cuidadores de la tercera edad",
            duracion: "7 horas",
            detalle: "Una sesión de 9:00 a 13:00. Desde 18 años.",
            paraCuidadores: true
        ),
        CursoCruzRoja(
            nombre: "Diplomado de atención al adulto mayor",
            duracion: "88 horas",
            detalle: "Un semestre, sábados de 9:00 a 13:00. Requiere el curso completo de primeros auxilios.",
            paraCuidadores: true
        ),
        CursoCruzRoja(
            nombre: "Primeros auxilios entre semana",
            duracion: "30 horas",
            detalle: "12 sesiones: lunes, miércoles y viernes por la mañana o por la noche. Desde 18 años, o de 15 a 17 con carta responsiva."
        ),
        CursoCruzRoja(
            nombre: "Primeros auxilios completo sabatino",
            duracion: "28 horas",
            detalle: "4 sábados de 9:00 a 16:00. Desde 18 años."
        ),
        CursoCruzRoja(
            nombre: "Primeros auxilios intensivo",
            duracion: "7 horas",
            detalle: "Un sábado de 9:00 a 16:00."
        ),
        CursoCruzRoja(
            nombre: "Primeros auxilios en niños y bebés",
            duracion: "7 horas",
            detalle: "Una sesión de 9:00 a 16:00. Desde 18 años."
        ),
        CursoCruzRoja(
            nombre: "Reanimación cardiopulmonar (RCP) y DEA",
            duracion: "4 horas",
            detalle: "Sábados de 9:00 a 13:00."
        ),
        CursoCruzRoja(
            nombre: "Soporte vital básico (BLS)",
            duracion: "4 horas",
            detalle: "Certificación de la American Heart Association, de 8:00 a 12:00. Regístrate al menos 15 días antes."
        ),
        CursoCruzRoja(
            nombre: "Curso infantil de primera respuesta",
            duracion: "59 horas",
            detalle: "Sábados de 9:00 a 13:00. Inicia en marzo y en agosto."
        ),
        CursoCruzRoja(
            nombre: "Brigadas de evacuación, extintores y búsqueda y rescate",
            duracion: "4 horas cada una",
            detalle: "Para el público y para empresas, de 9:00 a 13:00."
        ),
    ]
}
