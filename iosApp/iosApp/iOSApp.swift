import SwiftUI
import ComposeApp

@main
struct iOSApp: App {
    init() {
        // Start Koin once, before any shared ViewModel is resolved.
        KoinIosKt.doInitKoin()
    }

    var body: some Scene {
        WindowGroup {
            ContentView()
        }
    }
}
