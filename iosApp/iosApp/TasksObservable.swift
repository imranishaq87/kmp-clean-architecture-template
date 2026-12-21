import Foundation
import ComposeApp

/// SwiftUI-facing wrapper around the shared Kotlin `TasksViewModel` (via `TasksViewModelBridge`).
///
/// It republishes the Kotlin `TasksState` and forwards user actions as intents.
/// No business logic lives here; Kotlin delivers callbacks on the main thread.
@MainActor
final class TasksObservable: ObservableObject {
    /// A one-off message from the shared ViewModel. Each one gets its own id, so the same text
    /// arriving twice (two deletes in a row, say) is still shown twice.
    struct Message: Identifiable, Equatable {
        let id = UUID()
        let text: String
    }

    @Published private(set) var state: TasksState?
    @Published var message: Message?

    private let owner = BridgeOwner()
    private var bridge: TasksViewModelBridge { owner.bridge }

    /// An add that has been sent but not yet seen in the state.
    private struct PendingAdd {
        /// The title the new task will carry: the use case stores it trimmed. This is only used
        /// to recognise the new task; validation stays in the shared use case.
        let expectedTitle: String
        let knownIds: Set<String>
        let onAdded: () -> Void
    }

    private var pendingAdd: PendingAdd?

    init() {
        // Kotlin calls back on the main thread (see TasksViewModelBridge), which is what
        // `assumeIsolated` states; it would stop the app if that ever stopped being true.
        bridge.observeState { [weak self] state in
            MainActor.assumeIsolated {
                self?.state = state
                self?.resolvePendingAdd()
            }
        }
        bridge.observeEffects { [weak self] text in
            MainActor.assumeIsolated {
                self?.message = Message(text: text)
            }
        }
        // The shared ViewModel starts loading by itself when it is created.
    }

    var tasks: [ComposeApp.Task] { state?.tasks ?? [] }
    var isLoading: Bool { state?.isLoading ?? true }
    var error: String? { state?.error }

    /// Sends the user's text as an add intent, unchanged: the shared use case trims and validates
    /// it. `onAdded` runs only once the new task appears in the shared state, so the caller can
    /// keep the text when the add fails (the failure arrives as `message`).
    func add(_ title: String, onAdded: @escaping () -> Void) {
        pendingAdd = PendingAdd(
            expectedTitle: title.trimmingCharacters(in: .whitespacesAndNewlines),
            knownIds: Set(tasks.map(\.id)),
            onAdded: onAdded
        )
        bridge.add(title: title)
    }

    func toggle(_ task: ComposeApp.Task) { bridge.toggle(id: task.id) }
    func delete(_ task: ComposeApp.Task) { bridge.delete(id: task.id) }
    /// Loads the tasks again, e.g. after an error. The first load happens automatically.
    func retry() { bridge.load() }

    private func resolvePendingAdd() {
        guard let pending = pendingAdd,
              tasks.contains(where: { !pending.knownIds.contains($0.id) && $0.title == pending.expectedTitle })
        else { return }
        pendingAdd = nil
        pending.onAdded()
    }
}

/// Owns the Kotlin bridge and closes it when released.
///
/// It is deliberately not main-actor isolated: a `@MainActor` class's `deinit` can't touch its
/// stored properties under Swift 6, so the cleanup lives here instead. It is released together
/// with `TasksObservable`, which SwiftUI does on the main thread.
private final class BridgeOwner {
    let bridge = TasksViewModelBridge()

    deinit {
        bridge.close()
    }
}
