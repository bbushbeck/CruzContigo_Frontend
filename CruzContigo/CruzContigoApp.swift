//
//  CruzContigoApp.swift
//  CruzContigo
//


import SwiftUI
import UserNotifications

final class PresentadorNotificaciones: NSObject, UNUserNotificationCenterDelegate {
    static let compartido = PresentadorNotificaciones()

    nonisolated func userNotificationCenter(
        _ center: UNUserNotificationCenter,
        willPresent notification: UNNotification
    ) async -> UNNotificationPresentationOptions {
        [.banner, .list, .sound]
    }
}

@main
struct CruzContigoApp: App {
    init() {
        Tipografia.registrar()
        UNUserNotificationCenter.current().delegate = PresentadorNotificaciones.compartido
    }

    var body: some Scene {
        WindowGroup {
            ContentView()
        }
        .backgroundTask(.appRefresh(AvisosRed.tareaSegundoPlano)) {
            await AvisosRed.compartidos.revisarEnSegundoPlano()
        }
    }
}
