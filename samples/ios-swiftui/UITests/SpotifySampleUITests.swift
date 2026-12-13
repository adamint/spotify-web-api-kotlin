import XCTest

final class SpotifySampleUITests: XCTestCase {
    @MainActor
    func testOfflineScreensRefreshRestoreAndSignOut() {
        continueAfterFailure = false
        let app = launchFixture()

        let signIn = app.buttons["Sign in to fixture"]
        XCTAssertTrue(signIn.waitForExistence(timeout: 10))
        signIn.tap()
        visible("Offline Spotify Listener", in: app)
        visible("Fixture mode", in: app)

        let expiry = app.staticTexts["token-expiry"]
        XCTAssertTrue(expiry.waitForExistence(timeout: 10))
        let previousExpiry = expiry.label
        app.buttons["Force token refresh"].tap()
        let refreshed = XCTNSPredicateExpectation(predicate: NSPredicate(format: "label != %@", previousExpiry), object: expiry)
        XCTAssertEqual(XCTWaiter.wait(for: [refreshed], timeout: 10), .completed)
        XCTAssertTrue(expiry.label.hasPrefix("Expires "))

        let screenshot = XCTAttachment(screenshot: app.screenshot())
        screenshot.name = "fixture-signed-in"
        screenshot.lifetime = .keepAlways
        add(screenshot)

        app.tabBars.buttons["Library"].tap()
        app.buttons["Saved tracks"].tap()
        visible("Offline Saved Track", in: app)
        app.buttons["Load more"].tap()
        visible("Offline Second Saved Track", in: app)
        XCTAssertFalse(app.buttons["Load more"].exists)
        app.navigationBars["Saved tracks"].buttons.firstMatch.tap()

        app.buttons["Top artists"].tap()
        visible("Offline Sample Artist", in: app)
        app.navigationBars["Top artists"].buttons.firstMatch.tap()
        app.buttons["Playlists"].tap()
        visible("Offline Playlist", in: app)

        app.tabBars.buttons["Search"].tap()
        let search = app.textFields["Search tracks"]
        XCTAssertTrue(search.waitForExistence(timeout: 10))
        search.tap()
        search.typeText("offline")
        app.buttons["Search tracks"].tap()
        visible("Offline Catalog Track", in: app)

        app.tabBars.buttons["Player"].tap()
        visible("Offline Saved Track", in: app)
        app.buttons["Pause"].tap()
        visible("Not playing", in: app)
        app.buttons["Play"].tap()
        visible("Playing", in: app)
        app.buttons["Next track"].tap()
        visible("Offline Second Saved Track", in: app)

        app.terminate()
        app.launch()
        visible("Offline Spotify Listener", in: app)
        app.buttons["Sign out"].tap()
        XCTAssertTrue(signIn.waitForExistence(timeout: 10))
        app.terminate()
        app.launch()
        XCTAssertTrue(signIn.waitForExistence(timeout: 10))
    }

    @MainActor
    func testRevokedFixtureShowsSignInError() {
        continueAfterFailure = false
        let app = launchFixture(grant: "fixture-revoked")
        let signIn = app.buttons["Sign in to fixture"]
        XCTAssertTrue(signIn.waitForExistence(timeout: 10))
        signIn.tap()

        let alert = app.alerts.firstMatch
        XCTAssertTrue(alert.staticTexts["Your Spotify session expired. Sign in again."].waitForExistence(timeout: 10))
        alert.buttons["OK"].tap()
        XCTAssertTrue(signIn.waitForExistence(timeout: 10))
        app.terminate()
        app.launch()
        XCTAssertTrue(signIn.waitForExistence(timeout: 10))
        XCTAssertFalse(app.alerts.firstMatch.exists)
    }

    @MainActor
    private func launchFixture(grant: String = "fixture-normal") -> XCUIApplication {
        let app = XCUIApplication()
        app.launchArguments = ["-spotify-fixture"]
        app.launchEnvironment = [
            "SPOTIFY_FIXTURE_SESSION": UUID().uuidString,
            "SPOTIFY_FIXTURE_PORT": ProcessInfo.processInfo.environment["SPOTIFY_FIXTURE_PORT"] ?? "18765",
            "SPOTIFY_FIXTURE_GRANT": grant
        ]
        app.launch()
        return app
    }

    @MainActor
    private func visible(_ text: String, in app: XCUIApplication, file: StaticString = #filePath, line: UInt = #line) {
        XCTAssertTrue(app.staticTexts[text].waitForExistence(timeout: 10), "Missing: \(text)", file: file, line: line)
    }
}
