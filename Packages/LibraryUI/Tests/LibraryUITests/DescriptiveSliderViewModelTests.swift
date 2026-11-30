import XCTest
import SwiftUI

@testable import LibraryUI

final class DescriptiveSliderViewModelTests: XCTestCase {

    let range: ClosedRange<UInt> = ClosedRange(uncheckedBounds: (lower: 2, upper: 10))
    var wrappedValue: UInt = 2
    var value: Binding<UInt>!

    override func setUp() {
        super.setUp()

        wrappedValue = 2
        value = Binding(
            get: {
                self.wrappedValue
            }, set: {
                self.wrappedValue = $0
            })
    }

    private func makeViewModel(selectedValue: UInt) -> DescriptiveSlider.ViewModel {
        wrappedValue = selectedValue

        return DescriptiveSlider.ViewModel(title: "", description: "", bundle: nil,
                                           selectedValue: value, in: range)
    }

    func testRelativeValueFromValue() {
        let viewModel = makeViewModel(selectedValue: 2)

        XCTAssertEqual(0, viewModel.relativeValue(from: 2, in: range))
        XCTAssertEqual(0.125, viewModel.relativeValue(from: 3, in: range))
        XCTAssertEqual(0.5, viewModel.relativeValue(from: 6, in: range))
        XCTAssertEqual(1, viewModel.relativeValue(from: 10, in: range))
    }

    func testValueFromRelativeValue() {
        let viewModel = makeViewModel(selectedValue: 2)

        XCTAssertEqual(2, viewModel.value(from: 0, in: range))
        XCTAssertEqual(3, viewModel.value(from: 0.125, in: range))
        XCTAssertEqual(6, viewModel.value(from: 0.5, in: range))
        XCTAssertEqual(10, viewModel.value(from: 1, in: range))
    }

    func testDaysStartAtTheSelectedValue() {
        let viewModel = makeViewModel(selectedValue: 3)

        XCTAssertEqual(viewModel.days, 3)
    }

    func testAdjustingUpMovesOneDayAndSaves() {
        let viewModel = makeViewModel(selectedValue: 3)

        viewModel.adjust(by: 1)

        XCTAssertEqual(viewModel.days, 4)
        XCTAssertEqual(wrappedValue, 4)
        XCTAssertEqual(viewModel.relativeValue, 0.25)
    }

    func testAdjustingDownMovesOneDayAndSaves() {
        let viewModel = makeViewModel(selectedValue: 3)

        viewModel.adjust(by: -1)

        XCTAssertEqual(viewModel.days, 2)
        XCTAssertEqual(wrappedValue, 2)
        XCTAssertEqual(viewModel.relativeValue, 0)
    }

    func testAdjustingStopsAtTheUpperBound() {
        let viewModel = makeViewModel(selectedValue: 10)

        viewModel.adjust(by: 1)

        XCTAssertEqual(viewModel.days, 10)
        XCTAssertEqual(wrappedValue, 10)
        XCTAssertEqual(viewModel.relativeValue, 1)
    }

    func testAdjustingStopsAtTheLowerBound() {
        let viewModel = makeViewModel(selectedValue: 2)

        viewModel.adjust(by: -1)

        XCTAssertEqual(viewModel.days, 2)
        XCTAssertEqual(wrappedValue, 2)
        XCTAssertEqual(viewModel.relativeValue, 0)
    }

    func testAdjustingSnapsAnInBetweenPositionToWholeDays() {
        let viewModel = makeViewModel(selectedValue: 3)
        viewModel.relativeValue = 0.3 // between 4 and 5 days, closer to 4

        viewModel.adjust(by: 1)

        XCTAssertEqual(wrappedValue, 5)
        XCTAssertEqual(viewModel.relativeValue, 0.375)
    }

    func testAccessibilityValueInEnglish() throws {
        try XCTSkipUnless(Locale.current.language.languageCode == .english, "The value is only checked in English")

        XCTAssertEqual(makeViewModel(selectedValue: 3).accessibilityValue, "3 days")
    }
}
