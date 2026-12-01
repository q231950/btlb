//
//  EditAccountAccessibilityTests.swift
//  BTLBUITests
//
//  Created on 01.12.26.
//

import XCTest

import AccessibilityIdentifiers

/// T-A6: the editor of the seeded demo account, the avatar grid and the page-style avatar list.
/// See `Documentation/Accessibility-UI-tests-plan.md`, "Accounts tab".
final class EditAccountAccessibilityTests: AccessibilityUITestCase {

    /// The seeded account's avatar (`Avatar.cat`) and its German name
    private let catImageName = "avatar-cat"
    private let catName = "Lesekatze"
    /// The avatar the tests switch to, the third in the grid, and its German name
    private let foxImageName = "avatar-fox"
    private let foxName = "Lesefuchs"

    override func setUp() {
        super.setUp()

        app.tapTab(.accounts)
        // the header appears once the seed is saved
        waitForElement(app.buttons[AccessibilityIdentifier.Accounts.listItem], timeout: 20).tap()
        waitForElement(app.buttons[AccessibilityIdentifier.AccountEdit.delete])
    }

    // MARK: The editor

    func testEditor() throws {
        try audit("account editor")

        XCTAssertEqual(app.buttons[AccessibilityIdentifier.AccountEdit.delete].label, "Konto Löschen")

        // One button for the avatar, the pencil isn't a second one (A26)
        let changeAvatar = app.buttons.matching(identifier: AccessibilityIdentifier.AccountEdit.changeAvatar)
        XCTAssertEqual(changeAvatar.count, 1, "There's more than one button to change the avatar")
        XCTAssertEqual(changeAvatar.firstMatch.label, "Avatar ändern")
        let labelledChangeAvatar = app.buttons.matching(NSPredicate(format: "label == %@", "Avatar ändern"))
        XCTAssertEqual(labelledChangeAvatar.count, 1, "There's a second button labelled \"Avatar ändern\"")

        assertNoDecorativeImages([catImageName, "square.and.pencil", "building.columns.circle"])
    }

    /// The account's library is the selected row in the library selection (A32). The sign-in has no library selected
    /// when it opens the list, so this is checked from the editor, which opens the same list.
    func testSelectedLibraryInTheLibraryList() {
        // The editor's library button has no identifier, `signIn.library` is set in the sign-in only.
        let library = app.buttons.matching(NSPredicate(format: "label BEGINSWITH %@", TestLibrary.hamburgPublicName)).firstMatch
        scrollToElement(library)
        waitForElement(library).tap()

        let hamburg = waitForElement(app.buttons[AccessibilityIdentifier.Libraries.listItem(identifier: TestLibrary.hamburgPublic)])
        scrollToElement(hamburg)
        XCTAssertTrue(hamburg.isSelected, "The account's library isn't selected in the list")
    }

    // MARK: The avatars

    /// The grid items are buttons labelled with the avatars' names, exactly one of them selected, and the selection moves
    /// with a tap (A25). The buttons that switch between grid and list are labelled in German (A33).
    func testAvatarGrid() throws {
        openAvatarSelection()

        // The grid is the default, the reset deletes the stored choice.
        let listViewButton = waitForElement(app.buttons[AccessibilityIdentifier.Avatars.listView])
        XCTAssertEqual(listViewButton.label, "Horizontalen Listenansicht auswählen")

        let cat = waitForElement(app.buttons[AccessibilityIdentifier.Avatars.item(imageName: catImageName)])
        try audit("avatar grid")

        XCTAssertEqual(cat.label, catName)
        assertOnlySelectedAvatar(is: catImageName)
        assertNoDecorativeImages([catImageName, foxImageName, "checkmark.circle.fill"])

        // Choosing an avatar closes the selection. Opened again, the new avatar is the selected one.
        let fox = app.buttons[AccessibilityIdentifier.Avatars.item(imageName: foxImageName)]
        XCTAssertEqual(fox.label, foxName)
        XCTAssertFalse(fox.isSelected, "An avatar other than the account's is selected")
        scrollToElement(fox)
        fox.tap()
        waitFor(listViewButton, toMatch: NSPredicate(format: "exists == false"))

        openAvatarSelection()
        waitForElement(app.buttons[AccessibilityIdentifier.Avatars.item(imageName: foxImageName)])
        assertOnlySelectedAvatar(is: foxImageName)
    }

    func testAvatarList() throws {
        openAvatarSelection()
        waitForElement(app.buttons[AccessibilityIdentifier.Avatars.listView]).tap()

        let gridViewButton = waitForElement(app.buttons[AccessibilityIdentifier.Avatars.gridView])
        XCTAssertEqual(gridViewButton.label, "Rasteransicht auswählen")

        // The list opens on the account's avatar.
        let cat = waitForElement(app.buttons[AccessibilityIdentifier.Avatars.item(imageName: catImageName)])
        try audit("avatar list")

        XCTAssertEqual(cat.label, catName)
        XCTAssertTrue(cat.isSelected, "The account's avatar isn't selected in the list")
        assertNoDecorativeImages([catImageName])

        // Back to the grid, which leaves the stored choice as it was
        gridViewButton.tap()
        waitForElement(app.buttons[AccessibilityIdentifier.Avatars.listView])
    }

    // MARK: DT

    // TODO: chunk 5 (DT, Accessibility XXXL): every avatar in the grid can be hit after scrolling (`assertHittableAfterScrolling`),
    // and the editor's `account.edit.changeAvatar` and `account.edit.delete` can be hit.

    // MARK: Helpers

    private func openAvatarSelection() {
        waitForElement(app.buttons[AccessibilityIdentifier.AccountEdit.changeAvatar]).tap()
    }

    /// Fails unless the given avatar is selected and no other avatar on display is.
    /// The grid is lazy, so only the avatars it has loaded are checked.
    private func assertOnlySelectedAvatar(is imageName: String, file: StaticString = #filePath, line: UInt = #line) {
        let avatars = app.buttons.matching(NSPredicate(format: "identifier BEGINSWITH %@", AccessibilityIdentifier.Avatars.itemPrefix))
        let selected = avatars.allElementsBoundByIndex.filter { $0.isSelected }.map { $0.identifier }

        XCTAssertEqual(selected, [AccessibilityIdentifier.Avatars.item(imageName: imageName)],
                       "Not only \(imageName) is selected",
                       file: file,
                       line: line)
    }
}
