import XCTest

/// Smoke test: does the Compose UI actually respond to taps on iOS?
/// Run with: xcodebuild test -project iosApp.xcodeproj -scheme iosApp \
///           -destination 'platform=iOS Simulator,name=iPhone 18 Pro'
final class VocabFlashUITests: XCTestCase {

    func testHomeScreenRespondsToTap() throws {
        let app = XCUIApplication()
        app.launch()

        XCTAssertTrue(app.wait(for: .runningForeground, timeout: 30), "app did not reach foreground")
        // Let Compose/Metal finish first-frame setup.
        sleep(6)

        print("=== UI TREE BEFORE TAP ===")
        print(app.debugDescription)

        let startButton = app.buttons["Start study"]
        if startButton.waitForExistence(timeout: 5) {
            print("=== tapping accessibility element: Start study ===")
            startButton.tap()
        } else {
            print("=== no accessibility button found, tapping by coordinate (center of Start study) ===")
            app.coordinate(withNormalizedOffset: CGVector(dx: 0.5, dy: 0.33)).tap()
        }

        sleep(4)

        print("=== UI TREE AFTER TAP ===")
        print(app.debugDescription)

        let shot = XCTAttachment(screenshot: XCUIScreen.main.screenshot())
        shot.name = "after-tap"
        shot.lifetime = .keepAlways
        add(shot)

        // If the tap worked we are no longer on the home screen.
        let stillOnHome = app.staticTexts["Today"].exists
        print("=== still on home screen after tap: \(stillOnHome) ===")
        XCTAssertFalse(stillOnHome, "UI did not react to the tap - Compose received no touch events")
    }
}

/// Design-tour tests (D68/D69). Each test starts with a fresh launch (home screen) so no
/// fragile back-navigation is needed. Screenshots land in /tmp/vf_shots for review.
final class DesignTourTests: XCTestCase {

    private func shot(_ app: XCUIApplication, _ name: String, sleepAfter: UInt32 = 2) {
        sleep(sleepAfter)
        let png = XCUIScreen.main.screenshot().pngRepresentation
        try? FileManager.default.createDirectory(atPath: "/tmp/vf_shots", withIntermediateDirectories: true)
        try? png.write(to: URL(fileURLWithPath: "/tmp/vf_shots/\(name).png"))
    }

    private func dump(_ app: XCUIApplication, name: String) {
        try? app.debugDescription.write(
            toFile: "/tmp/vf_shots/\(name).txt", atomically: true, encoding: .utf8,
        )
    }

    private func launch() -> XCUIApplication {
        let app = XCUIApplication()
        app.launch()
        XCTAssertTrue(app.wait(for: .runningForeground, timeout: 30))
        sleep(6)
        return app
    }

    func test01StudyScreens() {
        let app = launch()
        dump(app, name: "tree-home")
        shot(app, "01-home")

        // Open the vocab deck via its unique subtitle text.
        let vocab = app.staticTexts["Vocabulary for everyday confidence"]
        if vocab.waitForExistence(timeout: 5) {
            vocab.tap()
        } else {
            app.coordinate(withNormalizedOffset: CGVector(dx: 0.5, dy: 0.62)).tap()
        }
        shot(app, "02-study-front")

        // Flip: tap the hint text on the card.
        let hint = app.staticTexts["Tap or press the card to reveal"]
        if hint.waitForExistence(timeout: 5) {
            hint.tap()
        } else {
            app.coordinate(withNormalizedOffset: CGVector(dx: 0.5, dy: 0.5)).tap()
        }
        shot(app, "03-study-back")
        dump(app, name: "tree-study")
    }

    func test02QuizzesAndDrill() {
        let app = launch()
        app.swipeUp()
        sleep(1)
        shot(app, "04-home-scrolled")

        // Quizzes card via its subtitle.
        let quizzes = app.staticTexts["Train all four language skills"]
        if quizzes.waitForExistence(timeout: 5) {
            quizzes.tap()
        } else {
            app.coordinate(withNormalizedOffset: CGVector(dx: 0.5, dy: 0.8)).tap()
        }
        shot(app, "05-quizzes")
        dump(app, name: "tree-quizzes")

        // Der Die Das via its subtitle.
        let drill = app.staticTexts["Every noun, one article. Pick the right one."]
        if drill.waitForExistence(timeout: 5) {
            drill.tap()
        } else {
            app.coordinate(withNormalizedOffset: CGVector(dx: 0.5, dy: 0.55)).tap()
        }
        shot(app, "06-derdiedas")
    }

    func test03MockTests() {
        let app = launch()
        app.swipeUp()
        sleep(1)
        let quizzes = app.staticTexts["Train all four language skills"]
        if quizzes.waitForExistence(timeout: 5) {
            quizzes.tap()
        }
        sleep(2)
        let mock = app.staticTexts["Telc & Goethe practice papers"]
        if mock.waitForExistence(timeout: 5) {
            mock.tap()
        } else {
            app.coordinate(withNormalizedOffset: CGVector(dx: 0.5, dy: 0.78)).tap()
        }
        shot(app, "07-mocktests")
        dump(app, name: "tree-mocktests")
    }

    func test04Handsfree() {
        // NOTE: the Handsfree setting is pre-enabled in the app's SQLite DB by the host
        // (sqlite3 … vocab.db "INSERT OR REPLACE INTO settings VALUES ('handsfree','1')")
        // before this test runs; Compose switch values aren't reliably readable from XCUITest.
        let app = launch()

        // Into the vocab deck.
        let vocab = app.staticTexts["Vocabulary for everyday confidence"]
        if vocab.waitForExistence(timeout: 5) {
            vocab.tap()
        } else {
            app.coordinate(withNormalizedOffset: CGVector(dx: 0.5, dy: 0.62)).tap()
        }
        sleep(2)
        shot(app, "13-handsfree-front")

        // Handsfree should read, flip and advance unattended: wait long enough for one cycle.
        sleep(25)
        shot(app, "14-handsfree-later")
        dump(app, name: "tree-handsfree")
    }
}
