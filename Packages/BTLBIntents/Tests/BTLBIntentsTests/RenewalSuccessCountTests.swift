import XCTest

import LibraryCore
import Mocks

@testable import BTLBIntents

final class RenewalSuccessCountTests: XCTestCase {

    private struct RenewalError: Error {}

    func testSuccessCountCountsOnlySuccessfulRenewals() {
        let results: [Result<any Loan, Error>] = [
            .success(LoanMock()),
            .failure(RenewalError()),
            .success(LoanMock())
        ]

        XCTAssertEqual(results.successCount, 2)
        XCTAssertEqual(results.errorCount, 1)
    }

    func testSuccessCountIsZeroWithoutSuccesses() {
        let results: [Result<any Loan, Error>] = [.failure(RenewalError())]

        XCTAssertEqual(results.successCount, 0)
        XCTAssertEqual([Result<any Loan, Error>]().successCount, 0)
    }
}
