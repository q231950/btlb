# 2. Kotlin and Jetpack Compose

Date: 2026-12-02

## Status

Proposed

## Context

The iOS app is SwiftUI with Swift concurrency. The Android app should be a native app that feels at home on Android, is accessible, and is easy to keep in step with the iOS app. paper's uniffi bindings exist for Kotlin, with `async` Rust functions becoming `suspend` functions.

## Decision

- Kotlin only, with coroutines and Flow. No Java sources.
- Jetpack Compose with Material 3 for all UI, Navigation Compose for navigation, Jetpack Glance for widgets (ADR 0017), Coil for images.
- One activity (`MainActivity`), edge to edge, light and dark theme with BTLB's colours.
- Versions of Kotlin, the Android Gradle Plugin, the Compose BOM and libraries are the latest stable ones when Step 1 starts, pinned in `gradle/libs.versions.toml` and updated by Renovate or Dependabot.

## Consequences

- SwiftUI screens map closely to Compose screens, which keeps the port readable side by side.
- Compose's semantics tree gives TalkBack labels, headings, live regions and custom actions, the counterparts of the iOS accessibility work.
- No View-based UI code to maintain. Third-party UI libraries are avoided where Material 3 is enough.

## Alternatives considered

- **Kotlin Multiplatform or Compose Multiplatform shared with iOS:** would mean rewriting the working SwiftUI app. paper already shares the backend logic, which is the part worth sharing.
- **Flutter or React Native:** a second language and runtime next to Rust and Swift, and uniffi has no first-class bindings for them.
- **Android Views (XML):** legacy for new apps; Compose is Google's recommended toolkit.
