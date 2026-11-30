import XCTest

@testable import BTLBIntents

final class RenewalDialogTests: XCTestCase {

    private struct RenewalError: Error {}

    func testNoRenewalSucceeded() {
        let viewModel = AppIntentRenewalResultView.ViewModel(results: [.failure(RenewalError()), .failure(RenewalError())])

        XCTAssertEqual(viewModel.dialog.key, "none of the %lld selected items have been renewed")
    }

    func testEmptyAndNoSelectionDialogsAreTheSnippetTitles() {
        XCTAssertEqual(AppIntentRenewalItemsEmptyView.dialog.key, "no items available for renewal")
        XCTAssertEqual(AppIntentRenewalNoSelectionView.dialog.key, "no items selected for renewal")
    }

    func testDialogsInEnglish() throws {
        try XCTSkipUnless(Locale.current.language.languageCode == .english, "The dialogs are only checked in English")

        let viewModel = AppIntentRenewalResultView.ViewModel(results: [.failure(RenewalError()), .failure(RenewalError())])

        XCTAssertEqual(String(localized: viewModel.dialog), "None of 2 selected items have been renewed.")
        XCTAssertEqual(String(localized: AppIntentRenewalItemsEmptyView.dialog), "No renewable items")
    }
}
