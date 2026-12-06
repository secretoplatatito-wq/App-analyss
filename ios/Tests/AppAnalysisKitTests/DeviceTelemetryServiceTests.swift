import XCTest
@testable import AppAnalysisKit

final class DeviceTelemetryServiceTests: XCTestCase {
    func testCaptureSnapshotReturnsValidMemoryAndStorage() {
        let service = DeviceTelemetryService()
        let snapshot = service.captureSnapshot(networkInterface: "Wi-Fi")

        XCTAssertGreaterThan(snapshot.totalMemoryBytes, 0)
        XCTAssertGreaterThan(snapshot.totalStorageBytes, 0)
        XCTAssertFalse(snapshot.thermalStateLabel.isEmpty)
        XCTAssertEqual(snapshot.networkInterface, "Wi-Fi")
    }
}
