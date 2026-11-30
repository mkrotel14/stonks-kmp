import StonksShared
import XCTest

final class StonksTests: XCTestCase {
    func testConsumesVersionedSharedLibrary() {
        XCTAssertEqual(SharedLibrary.shared.MAJOR_VERSION, 1)
    }
}
