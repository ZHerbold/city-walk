import XCTest
import CoreLocation

final class TourUITests: XCTestCase {
    private func capture(_ app: XCUIApplication, _ name: String) {
        let shot = XCTAttachment(screenshot: app.screenshot())
        shot.name = name
        shot.lifetime = .keepAlways
        add(shot)
    }

    func testWalkArrivesInOrder() {
        continueAfterFailure = false
        let app = XCUIApplication()
        app.launch()
        app.buttons["Walk"].tap()
        let permission = XCUIApplication(bundleIdentifier: "com.apple.springboard").buttons["Allow While Using App"]
        if permission.waitForExistence(timeout: 3) { permission.tap() }
        let coordinates = [(40.699405, -73.991413), (40.699385, -73.992407), (40.700119, -73.992199),
                           (40.700088, -73.995653), (40.700223, -73.994524), (40.703664, -73.991649)]
        let titles = ["Subway Plaza", "Bodega Corner", "Firehouse", "Pocket Park", "Brownstone Row", "Rooftop View"]
        func sendFix(_ pair: (Double, Double), offset: Double = 0) {
            let fix = CLLocation(coordinate: .init(latitude: pair.0, longitude: pair.1 + offset), altitude: 0,
                                 horizontalAccuracy: 4, verticalAccuracy: 4, timestamp: Date())
            XCUIDevice.shared.location = XCUILocation(location: fix)
        }
        sendFix(coordinates[5])
        XCTAssertFalse(app.buttons["dismissStop"].waitForExistence(timeout: 3), "Skipped to a later stop")
        for (index, pair) in coordinates.enumerated() {
            XCTAssertTrue(app.staticTexts["Next · \(titles[index])"].waitForExistence(timeout: 15))
            let close = app.buttons["dismissStop"]
            for offset in [0.0, 0.00006, -0.00006, 0.0] {
                sendFix(pair, offset: offset)
                if close.waitForExistence(timeout: 5) { break }
            }
            XCTAssertTrue(close.exists, "Expected arrival at stop \(index+1)")
            if index == 0 { capture(app, "iOS GPS arrival") }
            close.tap()
        }
        XCTAssertTrue(app.staticTexts["Walk complete"].waitForExistence(timeout: 5))
    }

    func testExploreAndOverview() {
        let app = XCUIApplication()
        app.launch()
        XCTAssertTrue(app.buttons["routeList"].waitForExistence(timeout: 60))
        let opened = NSPredicate(format: "exists == false")
        let loaded = expectation(for: opened, evaluatedWith: app.staticTexts["Opening the city…"])
        XCTAssertEqual(XCTWaiter.wait(for: [loaded], timeout: 40), .completed)
        capture(app, "iOS city overview")
        app.buttons["Map"].tap()
        capture(app, "iOS route diagram")
        app.buttons["3D city"].tap()
        app.buttons["routeList"].tap()
        for number in 1...6 {
            let stop = app.buttons["stop-\(number)"]
            if !stop.isHittable { app.swipeUp() }
            XCTAssertTrue(stop.exists)
            stop.tap()
            XCTAssertTrue(app.buttons["narration"].waitForExistence(timeout: 5))
            if number == 6 {
                XCTAssertTrue(app.buttons["shareRoute"].exists)
                if !app.buttons["overview"].isHittable { app.swipeUp() }
                app.buttons["overview"].tap()
            } else {
                if number == 1 { capture(app, "iOS Subway Plaza") }
                app.buttons["dismissStop"].tap()
                app.buttons["routeList"].tap()
            }
        }
    }
}
