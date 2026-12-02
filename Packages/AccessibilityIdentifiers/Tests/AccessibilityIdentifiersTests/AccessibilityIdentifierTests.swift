//
//  AccessibilityIdentifierTests.swift
//  AccessibilityIdentifiersTests
//
//  Created on 01.12.26.
//

import XCTest

import AccessibilityIdentifiers

final class AccessibilityIdentifierTests: XCTestCase {

    func test_identifiersOfRepeatingRows_haveTheirSuffix() {
        XCTAssertEqual(AccessibilityIdentifier.Accounts.loanRow(barcode: "DEMO-0001"), "accounts.loan.row.DEMO-0001")
        XCTAssertEqual(AccessibilityIdentifier.Libraries.listItem(identifier: "HAMBURGPUBLIC"), "libraries.list.item.HAMBURGPUBLIC")
        XCTAssertEqual(AccessibilityIdentifier.Avatars.item(imageName: "avatar-cat"), "avatars.item.avatar-cat")
    }

    func test_identifiersOfRepeatingRows_startWithTheirPrefix() {
        XCTAssertTrue(AccessibilityIdentifier.Accounts.loanRow(barcode: "x").hasPrefix(AccessibilityIdentifier.Accounts.loanRowPrefix))
        XCTAssertTrue(AccessibilityIdentifier.Libraries.listItem(identifier: "x").hasPrefix(AccessibilityIdentifier.Libraries.listItemPrefix))
        XCTAssertTrue(AccessibilityIdentifier.Avatars.item(imageName: "x").hasPrefix(AccessibilityIdentifier.Avatars.itemPrefix))
    }

    func test_launchKeys_haveTheUITestPrefixAndDiffer() {
        let keys = [UITestLaunch.Key.reset, UITestLaunch.Key.seed, UITestLaunch.Key.search, UITestLaunch.Key.notifications]

        XCTAssertTrue(keys.allSatisfy { $0.hasPrefix("BTLB_UI_TEST_") })
        XCTAssertEqual(Set(keys).count, keys.count)
    }

    func test_searchStub_hasASecondPageAndDistinctTerms() {
        XCTAssertGreaterThan(UITestLaunch.SearchStub.resultCount, UITestLaunch.SearchStub.pageSize)
        XCTAssertEqual(Set([UITestLaunch.SearchStub.term,
                            UITestLaunch.SearchStub.noMatchesTerm,
                            UITestLaunch.SearchStub.errorTerm]).count, 3)
        XCTAssertNotEqual(UITestLaunch.SearchStub.title(ofResult: 1), UITestLaunch.SearchStub.title(ofResult: 2))
    }
}
