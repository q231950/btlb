import XCTest

@testable import Accounts

final class AccountTemplateTests: XCTestCase {

    func testEveryAvatarHasALocalizedName() {
        for template in AccountTemplate.allCases {
            let name = AccountTemplate.avatarName(imageName: template.avatar.imageName)

            XCTAssertNotNil(name, "\(template)")
            XCTAssertFalse(name?.hasPrefix("account creation") ?? true, "\(template) isn't localized: \(name ?? "")")
        }
    }

    func testUnknownAvatarHasNoName() {
        XCTAssertNil(AccountTemplate.avatarName(imageName: "avatar-unicorn"))
    }

    func testAvatarNameInEnglish() throws {
        try XCTSkipUnless(Locale.current.language.languageCode == .english, "The names are only checked in English")

        XCTAssertEqual(AccountTemplate.avatarName(imageName: "avatar-cat"), "Reading Cat")
    }
}
