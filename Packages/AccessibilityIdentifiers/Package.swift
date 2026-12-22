// swift-tools-version: 5.9

import PackageDescription

/// The accessibility identifiers that the app sets and the UI tests look up, and the launch environment of the
/// app's UI test hooks. No dependencies, so the UI test bundle can link it without linking app code.
let package = Package(
    name: "AccessibilityIdentifiers",
    platforms: [.iOS(.v17), .macOS(.v14)],
    products: [
        .library(
            name: "AccessibilityIdentifiers",
            targets: ["AccessibilityIdentifiers"]),
    ],
    dependencies: [
    ],
    targets: [
        .target(
            name: "AccessibilityIdentifiers",
            dependencies: []),
        .testTarget(
            name: "AccessibilityIdentifiersTests",
            dependencies: ["AccessibilityIdentifiers"]),
    ]
)
