// swift-tools-version: 6.2

import PackageDescription

let package = Package(
    name: "Bookmarks",
    platforms: [.iOS(.v17)],
    products: [
        .library(
            name: "Bookmarks",
            targets: ["Bookmarks"]),
    ],
    dependencies: [
        .package(url: "https://github.com/q231950/architecture-x", .upToNextMajor(from: "0.0.3")),
        .package(path: "../AccessibilityIdentifiers"),
        .package(path: "../BTLBSettings"),
        .package(path: "../LibraryCore"),
        .package(path: "../Libraries"),
        .package(path: "../LibraryUI"),
        .package(path: "../Localization"),
        .package(path: "../Persistence")
    ],
    targets: [
        .target(
            name: "Bookmarks",
            dependencies: [
                .product(name: "ArchitectureX", package: "architecture-x"),
                "AccessibilityIdentifiers",
                "BTLBSettings",
                "LibraryCore",
                "Libraries",
                "LibraryUI",
                "Localization",
                "Persistence"
            ],
            resources: [.process("Resources")]),
        .testTarget(
            name: "BookmarksTests",
            dependencies: ["Bookmarks"]),
    ]
)
