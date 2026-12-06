//
//  Ruta.swift
//  CruzContigo
//

import SwiftUI

enum Ruta: Hashable {
    case agregarFamiliar
    case familiar(UUID)
    case elegirFamiliar(Modulo)
    case modulo(Modulo, familiarID: UUID?)
}

extension View {
    func conDestinos() -> some View {
        navigationDestination(for: Ruta.self) { ruta in
            Group {
                switch ruta {
                case .agregarFamiliar:
                    AltaPersonaView()
                case .familiar(let id):
                    FamiliarDetailView(familiarID: id)
                case .elegirFamiliar(let modulo):
                    ElegirFamiliarView(modulo: modulo)
                case .modulo(let modulo, let familiarID):
                    ModuloDestino(modulo: modulo, familiarID: familiarID)
                }
            }
            .toolbar(.hidden, for: .navigationBar)
            .toolbar(.hidden, for: .tabBar)
        }
    }
}

struct ModuloDestino: View {
    let modulo: Modulo
    let familiarID: UUID?

    @Environment(FamiliaresStore.self) private var store

    var body: some View {
        switch modulo {
        case .fichaMedica:
            if let familiarID {
                FichaMedicaView(familiarID: familiarID)
            } else {
                ModuloPendienteView(
                    modulo: modulo,
                    familiarID: nil
                )
            }

        case .medicamentos:
            let recipients = store.familiares.map { CareRecipient(familiar: $0) }
            MedicationsView(
                recipients: recipients,
                selectedRecipient: recipients.first { $0.id == familiarID },
                service: MedicationServices.live()
            )

        case .emergencia:
            if let familiarID {
                FichaEmergenciaView(familiarID: familiarID)
            } else {
                ModuloPendienteView(modulo: modulo, familiarID: nil)
            }

        case .redCuidado:
            RedCuidadoView(familiarID: familiarID)

        case .diario:
            if let familiarID {
                DiarioView(familiarID: familiarID)
            } else {
                ModuloPendienteView(modulo: modulo, familiarID: nil)
            }

        case .citas:
            if let familiarID {
                CitasView(
                    familiarID: familiarID,
                    nombreFamiliar: store.familiares.first { $0.id == familiarID }?.nombreCompleto ?? "Familiar"
                )
            } else {
                ModuloPendienteView(modulo: modulo, familiarID: nil)
            }

        case .tareas:
            if let familiarID {
                TareasView(
                    familiarID: familiarID,
                    nombreFamiliar: store.familiares.first { $0.id == familiarID }?.nombreCompleto ?? "Familiar"
                )
            } else {
                ModuloPendienteView(modulo: modulo, familiarID: nil)
            }

        case .alertas:
            if let familiarID {
                AlertasView(
                    familiarID: familiarID,
                    nombreFamiliar: store.familiares.first { $0.id == familiarID }?.nombreCompleto ?? "Familiar"
                )
            } else {
                ModuloPendienteView(modulo: modulo, familiarID: nil)
            }

        case .recordatorios:
            RecordatoriosView(familiarID: familiarID)

        case .accesibilidad:
            AccesibilidadView()

        case .ayuda:
            DirectorioCruzRojaView()

        case .comunidad:
            CursosCruzRojaView()
        default:
            ModuloPendienteView(
                modulo: modulo,
                familiarID: familiarID
            )
        }
    }
}
