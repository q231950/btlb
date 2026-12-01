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
}
