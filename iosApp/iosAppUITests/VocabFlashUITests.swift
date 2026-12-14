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
