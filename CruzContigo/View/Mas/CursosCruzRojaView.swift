//
//  CursosCruzRojaView.swift
//  CruzContigo
//

import SwiftUI

struct CursosCruzRojaView: View {
    @Environment(\.openURL) private var openURL
    @State private var llamada: LlamadaCruzRoja?

    var body: some View {
        PantallaCruzRoja(etiqueta: "AVISOS DE CRUZ ROJA", llamada: $llamada) {
            VStack(alignment: .leading, spacing: 6) {
                Text("Cursos de primeros auxilios")
                    .font(.app(.title2).weight(.bold))
                Text("Impartidos por instructores certificados de Cruz Roja. Las fechas y los costos se confirman al inscribirte.")
                    .font(.app(.subheadline))
                    .foregroundColor(.textoSuave)
            }

            TarjetaCruzRoja {
                VStack(alignment: .leading, spacing: 10) {
                    Text("Inscripciones")
                        .font(.app(.headline))
                    HStack(spacing: 10) {
                        if let whatsApp = DirectorioCruzRoja.whatsAppCursos {
                            BotonContactoCruzRoja(titulo: "WhatsApp", icono: "message") { openURL(whatsApp) }
                        }
                        BotonContactoCruzRoja(titulo: DirectorioCruzRoja.telefonoCursos, icono: "phone") {
                            llamada = LlamadaCruzRoja(nombre: "Cursos de Cruz Roja", telefono: DirectorioCruzRoja.telefonoCursos)
                        }
                    }
                }
            }

            VStack(spacing: 12) {
                ForEach(DirectorioCruzRoja.cursos) { curso in
                    TarjetaCruzRoja {
                        VStack(alignment: .leading, spacing: 6) {
                            if curso.paraCuidadores {
                                InfoChip(texto: "Para personas cuidadoras", icono: "heart.fill")
                            }
                            Text(curso.nombre)
                                .font(.app(.headline))
                            Label(curso.duracion, systemImage: "clock")
                                .font(.app(.caption).weight(.semibold))
                                .foregroundColor(.brandRed)
                            Text(curso.detalle)
                                .font(.app(.subheadline))
                                .foregroundColor(.textoSuave)
                        }
                    }
                }
            }
        }
    }
}
