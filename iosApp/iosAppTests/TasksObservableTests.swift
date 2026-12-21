import Combine
import XCTest
import ComposeApp
@testable import iosApp

/// Tests for `TasksObservable`, the SwiftUI wrapper around the shared `TasksViewModel`.
///
/// They run inside the app (it is the test host), so Koin is already started by `iOSApp` and the
/// real shared code is used: use cases, the in-memory repository and the ViewModel. The repository
/// is shared with the app's own screens and with other tests, so each test uses unique titles and
/// only checks the tasks it created.
@MainActor
final class TasksObservableTests: XCTestCase {

    // Texts from the shared `TaskMessages` (internal to Kotlin, so repeated here).
    private let tooLongMessage = "Task titles can be at most 200 characters."
    private let blankMessage = "Please enter a task title."
    private let deletedMessage = "Task deleted"

    private var cancellables: Set<AnyCancellable> = []

    override func tearDown() async throws {
        cancellables.removeAll()
        try await super.tearDown()
    }

    func testLoadsTasksWhenCreated() async {
        let model = TasksObservable()

        await waitUntil { !model.isLoading }

        XCTAssertNil(model.error)
        XCTAssertNotNil(model.state)
    }

    func testValidAddStoresTrimmedTitleAndCallsOnAdded() async {
        let model = await loadedModel()
        let title = uniqueTitle()
        var added = false

        model.add("  \(title)  ") { added = true }

        await waitUntil { added }
        XCTAssertTrue(model.tasks.contains { $0.title == title }, "the shared use case stores the trimmed title")
        XCTAssertNil(model.message, "a successful add shows no message")
    }

    func testTooLongTitleShowsMessageAndNeverCallsOnAdded() async {
        let model = await loadedModel()
        var added = false

        model.add(String(repeating: "x", count: 201)) { added = true }

        await waitUntil { model.message != nil }
        XCTAssertEqual(model.message?.text, tooLongMessage)
        await settle()
        XCTAssertFalse(added, "the field must keep its text when the add fails")
    }

    func testBlankTitleIsRejectedBySharedCode() async {
        let model = await loadedModel()
        var added = false

        model.add("   ") { added = true }

        await waitUntil { model.message != nil }
        XCTAssertEqual(model.message?.text, blankMessage)
        XCTAssertFalse(added)
    }

    func testAnotherNewTaskDoesNotCompleteAPendingAdd() async {
        let model = await loadedModel()
        let other = await loadedModel()
        var added = false

        // This add fails, so it stays pending in `model`...
        model.add(String(repeating: "y", count: 201)) { added = true }
        await waitUntil { model.message != nil }

        // ...and a different task arriving in the shared list must not be mistaken for it.
        let otherTitle = uniqueTitle()
        var otherAdded = false
        other.add(otherTitle) { otherAdded = true }
        await waitUntil { otherAdded && model.tasks.contains { $0.title == otherTitle } }

        await settle()
        XCTAssertFalse(added)
    }

    func testToggleUpdatesState() async throws {
        let model = await loadedModel()
        let title = uniqueTitle()
        var added = false
        model.add(title) { added = true }
        await waitUntil { added }
        let task = try XCTUnwrap(model.tasks.first { $0.title == title })
        XCTAssertFalse(task.isCompleted)

        model.toggle(task)

        await waitUntil { model.tasks.first { $0.id == task.id }?.isCompleted == true }
    }

    func testEveryDeleteShowsItsOwnMessage() async {
        let model = await loadedModel()
        var received: [TasksObservable.Message] = []
        model.$message.compactMap { $0 }.sink { received.append($0) }.store(in: &cancellables)

        let first = await addedTask(to: model)
        let second = await addedTask(to: model)
        model.delete(first)
        await waitUntil { received.count == 1 }
        model.delete(second)
        await waitUntil { received.count == 2 }

        XCTAssertEqual(received.map(\.text), [deletedMessage, deletedMessage])
        XCTAssertNotEqual(received[0].id, received[1].id, "the same text twice must still be shown twice")
        XCTAssertFalse(model.tasks.contains { $0.id == first.id || $0.id == second.id })
    }

    // MARK: - Helpers

    private func loadedModel() async -> TasksObservable {
        let model = TasksObservable()
        await waitUntil { !model.isLoading }
        return model
    }

    private func addedTask(to model: TasksObservable) async -> ComposeApp.Task {
        let title = uniqueTitle()
        var added = false
        model.add(title) { added = true }
        await waitUntil { added }
        return model.tasks.first { $0.title == title }!
    }

    private func uniqueTitle() -> String {
        "Test \(UUID().uuidString.prefix(8))"
    }

    /// Waits for `condition`, letting the main queue run so Kotlin can deliver its callbacks.
    private func waitUntil(
        timeout: TimeInterval = 5,
        file: StaticString = #filePath,
        line: UInt = #line,
        _ condition: () -> Bool
    ) async {
        let deadline = Date().addingTimeInterval(timeout)
        while !condition() {
            if Date() > deadline {
                XCTFail("Timed out after \(timeout) s", file: file, line: line)
                return
            }
            try? await _Concurrency.Task.sleep(nanoseconds: 20_000_000)
        }
    }

    /// Gives pending callbacks a moment to arrive before checking that something did NOT happen.
    private func settle() async {
        try? await _Concurrency.Task.sleep(nanoseconds: 300_000_000)
    }
}
