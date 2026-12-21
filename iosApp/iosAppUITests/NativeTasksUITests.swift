import XCTest

/// UI tests for the SwiftUI tab (`NativeTasksView`): the message banner and the keyboard.
/// The logic behind the screen is covered by `iosAppTests/TasksObservableTests`.
final class NativeTasksUITests: XCTestCase {

    private var app: XCUIApplication!

    override func setUpWithError() throws {
        continueAfterFailure = false
        app = XCUIApplication()
        app.launch()
        app.tabBars.buttons["SwiftUI"].tap()
        XCTAssertTrue(field.waitForExistence(timeout: 10))
    }

    private var field: XCUIElement { app.textFields["newTaskField"] }
    private var banner: XCUIElement { app.descendants(matching: .any)["messageBanner"] }

    func testBlankAddShowsBannerThatGoesAwayByItself() {
        app.buttons["addTaskButton"].tap()

        XCTAssertTrue(banner.waitForExistence(timeout: 5))
        XCTAssertEqual(banner.label, "Please enter a task title.")
        XCTAssertTrue(waitForDisappearance(of: banner, timeout: 6), "the banner hides itself after about 3 s")
    }

    func testTappingBannerDismissesIt() {
        app.buttons["addTaskButton"].tap()
        XCTAssertTrue(banner.waitForExistence(timeout: 5))

        banner.tap()

        XCTAssertTrue(waitForDisappearance(of: banner, timeout: 2), "a tap hides the banner straight away")
    }

    func testKeyboardDoneButtonHidesKeyboardAndKeepsText() {
        field.tap()
        field.typeText("Draft")
        XCTAssertTrue(hasKeyboardFocus(field))

        let done = app.buttons["keyboardDoneButton"]
        XCTAssertTrue(done.waitForExistence(timeout: 5), "Done appears above the keyboard")
        done.tap()

        XCTAssertTrue(waitUntil(timeout: 3) { !self.hasKeyboardFocus(self.field) }, "Done ends editing")
        XCTAssertTrue(waitUntil(timeout: 3) { self.app.keyboards.count == 0 }, "the keyboard is gone")
        XCTAssertEqual(field.value as? String, "Draft", "Done hides the keyboard without adding or clearing")
    }

    func testReturnAddsTaskAndClearsField() {
        let title = "UI test \(UUID().uuidString.prefix(6))"
        field.tap()
        field.typeText(title + "\n")

        XCTAssertTrue(app.staticTexts[title].waitForExistence(timeout: 5))
        XCTAssertTrue(waitUntil(timeout: 3) { (self.field.value as? String) == "New task" || (self.field.value as? String) == "" },
                      "the field is cleared after a successful add")
    }

    func testDeletingTaskShowsBanner() {
        let title = "UI delete \(UUID().uuidString.prefix(6))"
        field.tap()
        field.typeText(title + "\n")
        let row = app.staticTexts[title]
        XCTAssertTrue(row.waitForExistence(timeout: 5))

        row.swipeLeft()
        app.buttons["Delete"].firstMatch.tap()

        XCTAssertTrue(banner.waitForExistence(timeout: 5))
        XCTAssertEqual(banner.label, "Task deleted")
        XCTAssertTrue(waitForDisappearance(of: row, timeout: 5))
    }

    // MARK: - Helpers

    private func hasKeyboardFocus(_ element: XCUIElement) -> Bool {
        (element.value(forKey: "hasKeyboardFocus") as? Bool) ?? false
    }

    private func waitForDisappearance(of element: XCUIElement, timeout: TimeInterval) -> Bool {
        waitUntil(timeout: timeout) { !element.exists }
    }

    private func waitUntil(timeout: TimeInterval, _ condition: @escaping () -> Bool) -> Bool {
        let deadline = Date().addingTimeInterval(timeout)
        while Date() < deadline {
            if condition() { return true }
            RunLoop.current.run(until: Date().addingTimeInterval(0.1))
        }
        return condition()
    }
}
