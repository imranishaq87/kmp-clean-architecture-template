import SwiftUI
import UIKit
import ComposeApp

/// Two front-ends over the same shared Kotlin code:
///  - "Shared UI": the Compose Multiplatform screen (`App()`), hosted in SwiftUI.
///  - "SwiftUI": a native SwiftUI screen driven by the same shared `TasksViewModel`.
/// Both resolve the same Koin singleton repository, so edits in one tab show up in the other.
struct ContentView: View {
    var body: some View {
        TabView {
            ComposeView()
                .ignoresSafeArea(.keyboard) // Compose handles the keyboard itself
                .tabItem { Label("Shared UI", systemImage: "square.stack.3d.up") }

            NativeTasksView()
                .tabItem { Label("SwiftUI", systemImage: "swift") }
        }
    }
}

/// Hosts the Compose Multiplatform UI (`MainViewController.kt`).
struct ComposeView: UIViewControllerRepresentable {
    func makeUIViewController(context: Context) -> UIViewController {
        MainViewControllerKt.MainViewController()
    }

    func updateUIViewController(_ uiViewController: UIViewController, context: Context) {}
}
