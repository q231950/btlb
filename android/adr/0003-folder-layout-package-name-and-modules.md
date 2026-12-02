# 3. Folder layout, package name and modules

Date: 2026-12-02

## Status

Proposed

## Context

The Android app lives in this repository next to the iOS app, which occupies the root (`Classes/`, `Packages/`, `BTLB.xcodeproj`, ...). The iOS code must not move. paper is the `Packages/shared/paper` submodule. The iOS app is split into Swift packages by feature (`Accounts`, `Loans`, `Search`, `Bookmarks`, ...).

## Decision

Everything Android lives in `android/`, a self-contained Gradle project:

```
android/
  PLAN.md, README.md, adr/
  settings.gradle.kts, build.gradle.kts, gradle.properties, gradlew, gradle/libs.versions.toml
  app/                 application, MainActivity, navigation, theme, manifest, backup rules
  core/model/          plain Kotlin models and pure logic (due status, reminder rules, export writers)
  core/paper/          builds and wraps paper: generated bindings, jniLibs, PaperGateway
  core/data/           Room, DataStore, repositories, credential store, demo account
  core/ui/             shared Compose components (avatar, progress button, pair row, ...)
  core/testing/        fakes and test rules shared by tests
  feature/accounts/    sign in, accounts list, edit account, charges
  feature/loans/       loan rows, loan detail, renewal, renew several
  feature/search/      search, result detail, availability, history
  feature/bookmarks/   bookmarks, recommender
  feature/more/        settings, about, open source
  widget/              Glance widgets
  tools/               scripts, e.g. string import from the iOS catalogues
```

Modules are added when the step that needs them is built, not all in Step 1.

The only file outside `android/` the port adds is `.github/workflows/android.yml` (ADR 0014). paper is used from `../Packages/shared/paper` (ADR 0005).

The application ID and the root Kotlin package are `dev.neoneon.btlb` (modules use `dev.neoneon.btlb.<module>`), subject to open question 1 of the plan. The generated paper bindings use the package `dev.neoneon.paper`.

## Consequences

- Android and iOS reviews don't touch each other's files. The iOS Xcode project ignores `android/`.
- Only `core/paper` sees uniffi types. Everything else uses `core/model`, so paper changes are absorbed in one place and the app can be tested with a fake gateway.
- Feature modules mirror the Swift packages, so a feature can be compared across platforms.
- The application ID can never change once the app is on Play.

## Alternatives considered

- **A separate repository:** loses the shared submodule pointer and makes cross-platform changes two pull requests in two repositories.
- **A single `app` module:** simpler at first, but slower builds and no enforced boundary around paper.
- **`com.elbedev.sync` as application ID:** matches the iOS bundle ID, but the iOS code already uses `dev.neoneon.btlb.*` for its own identifiers, and the name says nothing about BTLB.
