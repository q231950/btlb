// swift-tools-version: 6.0

import PackageDescription

let package = Package(
    name: "Accounts",
    defaultLocalization: "en",
    platforms: [.iOS(.v17)],
    products: [
        .library(
            name: "Accounts",
            targets: ["Accounts"]),
    ],
    dependencies: [
        .package(url: "https://github.com/q231950/architecture-x", .upToNextMajor(from: "0.0.3")),
        .package(path: "../AccessibilityIdentifiers"),
        .package(path: "../Charges"),
        .package(path: "../Libraries"),
        .package(path: "../LibraryCore"),
        .package(path: "../LibraryUI"),
        .package(path: "../Loans"),
        .package(path: "../Localization"),
        .package(path: "../Persistence"),
        .package(path: "../Mocks")
    ],
    targets: [
        .target(
            name: "Accounts",
            dependencies: [
                .product(name: "ArchitectureX", package: "architecture-x"),
                "AccessibilityIdentifiers",
                "Charges",
                "Libraries",
                "LibraryCore",
                "LibraryUI",
                "Loans",
                "Localization",
                "Mocks",
                "Persistence"
            ]),
        .testTarget(
            name: "AccountsTests",
            dependencies: ["Accounts", "LibraryCore", "LibraryUI", "Mocks", "Persistence"]),
    ]
)
