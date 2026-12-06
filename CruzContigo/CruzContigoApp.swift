//
//  CruzContigoApp.swift
//  CruzContigo
//


import SwiftUI
import UserNotifications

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
    }
}
