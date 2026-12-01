// swift-tools-version: 5.10
// The swift-tools-version declares the minimum version of Swift required to build this package.

import PackageDescription

let package = Package(
    name: "Search",
    // searchFocused(_:) needs iOS 18. The tools version predates `.v18`, hence the version string.
    platforms: [.iOS("18.0")],
    products: [
        .library(
            name: "Search",
            targets: ["Search"]),
    ],
    dependencies: [
        .package(url: "https://github.com/q231950/architecture-x", .upToNextMajor(from: "0.0.3")),
        .package(path: "../AccessibilityIdentifiers"),
        .package(path: "../LibraryCore"),
        .package(path: "../Persistence"),
        .package(path: "../Libraries"),
        .package(path: "../LibraryUI"),
        .package(path: "../Localization"),
        .package(path: "../Mocks"),
        .package(path: "../TestUtilitiesCore")
    ],
    targets: [
        .target(
            name: "Search",
            dependencies: [
                .product(name: "ArchitectureX", package: "architecture-x"),
                "AccessibilityIdentifiers",
                "LibraryCore",
                "Libraries",
                "LibraryUI",
                "Localization",
                "Persistence"
            ]),
        .testTarget(
            name: "SearchTests",
            dependencies: ["Search", "Mocks", "TestUtilitiesCore"]),
    ]
)
