//
//  BitacoraFichaView.swift
//  CruzContigo
//

import SwiftUI

struct BitacoraFichaView: View {
    let nombre: String

    @Environment(\.dismiss) private var dismiss
    @State private var viewModel: BitacoraFichaViewModel

    init(familiarID: UUID, nombre: String) {
        self.nombre = nombre
        _viewModel = State(initialValue: BitacoraFichaViewModel(familiarID: familiarID))
    }

    var body: some View {
        VStack(spacing: 0) {
            HStack {
                Button("Cerrar") { dismiss() }
                    .foregroundColor(.brandRed)
                    .frame(minHeight: 44)
                Spacer()
                Text("Bitácora").font(.app(.headline))
                Spacer()
                Button("Cerrar") {}.hidden()
            }
            .padding(.horizontal, 24)
            .padding(.vertical, 12)

            switch viewModel.estado {
            case .cargando:
                Spacer()
                ProgressView("Cargando bitácora…")
                Spacer()
            case .error(let mensaje):
                Spacer()
                EstadoErrorView(mensaje: mensaje) {
                    Task { await viewModel.cargar() }
                }
                Spacer()
            case .listo:
                contenido
            }
        }
        .tint(.brandRed)
        .task { await viewModel.cargar() }
    }

    private var contenido: some View {
        ScrollView {
            VStack(alignment: .leading, spacing: 24) {
                VStack(alignment: .leading, spacing: 6) {
                    Text("¿Quién vio o cambió la ficha de \(nombre)?")
                        .font(.app(.title2).weight(.bold))
                    Text("Cada consulta y cada cambio queda registrado con la fecha y el dispositivo. Nadie puede borrar este registro.")
                        .font(.app(.subheadline))
                        .foregroundColor(.textoSuave)
                }

                SeccionFicha(titulo: "Movimientos recientes", icono: "list.bullet.clipboard.fill", vacio: "Aún no hay movimientos") {
                    ForEach(Array(viewModel.registros.enumerated()), id: \.element.id) { indice, registro in
                        if indice > 0 { Divider() }
                        FilaBitacora(registro: registro)
                    }
                } esVacio: { viewModel.registros.isEmpty }
            }
            .padding(.horizontal, 24)
            .padding(.bottom, 32)
        }
        .refreshable { await viewModel.cargar() }
    }
}

private struct FilaBitacora: View {
    let registro: RegistroBitacora

    var body: some View {
        HStack(alignment: .top, spacing: 12) {
            Image(systemName: registro.esCambio ? "pencil.circle.fill" : "eye.circle.fill")
                .foregroundColor(registro.esCambio ? .brandRed : .textoSuave)
                .accessibilityHidden(true)
            VStack(alignment: .leading, spacing: 2) {
                Text(registro.descripcion)
                    .font(.app(.subheadline))
                Text(registro.detalle)
                    .font(.app(.caption))
                    .foregroundColor(.textoSuave)
            }
            Spacer(minLength: 0)
        }
        .padding(.vertical, 8)
        .accessibilityElement(children: .combine)
    }
}
