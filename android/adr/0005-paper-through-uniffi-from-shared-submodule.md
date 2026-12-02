# 5. paper through uniffi, built from the shared submodule

Date: 2026-12-02

## Status

Accepted

## Context

All library communication (sign-in, accounts, loans, renewals, fees, search, details, availability) lives in paper, a Rust crate with uniffi 0.29.4 proc-macro exports. The iOS app consumes it as a Swift package built locally and in Xcode Cloud from the `Packages/shared/paper` submodule (`make apple`, `make apple-release`, `ci_scripts/ci_post_clone.sh`); the generated `Paper.swift` and the XCFramework are not committed. The Android app must use paper and never re-implement it.

uniffi generates Kotlin that loads a native library through JNA. Android needs `libpaper.so` for each ABI it supports.

The person decided that iOS and Android always build paper from the same submodule pointer: no separate Android pin and no published paper AAR.

## Decision

- The Android build compiles paper from the **same submodule pointer** the iOS app uses, `../Packages/shared/paper`. There is no second copy, pin or branch of paper for Android.
- `core/paper` has a Gradle task that runs paper's `make android` (debug) or `make android-release` (release) (added in Step 0, ADR 0006), with the submodule's sources and `Cargo.lock` as task inputs and the outputs as cacheable task outputs. It produces:
  - `libpaper.so` for `arm64-v8a`, `armeabi-v7a`, `x86_64`, added as `jniLibs`,
  - the Kotlin bindings (package `dev.neoneon.paper`), added as generated sources,
  - for JVM tests, `libpaper` for the build machine, put on `jna.library.path`.
- Generated files are not committed, as on iOS.
- Dependencies: `net.java.dev.jna:jna` (AAR on Android, JAR in JVM tests) and kotlinx-coroutines.
- Only `core/paper` imports `dev.neoneon.paper`. It wraps every call in `PaperGateway`, maps records to `core/model` and closes paper objects after use.
- A Gradle property `paper.prebuiltDir` lets developers without Rust use `.so` files and bindings built elsewhere (for example on another machine with `make android-release`), as an escape hatch, not the default. The prebuilt files must come from the commit the submodule points at; the task checks a commit stamp written next to them and fails otherwise.
- Developers need rustup, the Android NDK (r28 or later) and `cargo-ndk` (`make prepare-android` in paper).

**A paper bump is a bump for both apps.** Changing paper is a paper pull request first, then a bump of the submodule pointer in btlb. Whichever app drives it, the bump must keep both apps building and passing their tests before it is merged:

- Android: the Android build and tests of "How a step ships" in the plan are run locally for every change to the submodule pointer, including bumps made for iOS. There is no Android CI (ADR 0014).
- iOS: `make apple`, an Xcode build and the iOS tests on a Mac, by the person or the iOS agent, for bumps made for Android.

If a bump breaks the other app, the fix goes into paper or into that app in the same piece of work, never into a diverging paper version.

## Consequences

- Android and iOS always use the same paper commit, the same library list and the same scraping fixes.
- No artefact publishing, no registry credentials, no paper versioning.
- Every clean Android build compiles Rust for three ABIs, which is slow; Gradle's build cache and paper's `target/` kept between local builds reduce it.
- Android contributors need a Rust toolchain.
- An Android-driven paper change can wait on an iOS check on a Mac, and an iOS-driven one on a local Android build and test run.

## Alternatives considered

- **Published AAR** (GitHub Packages or Maven Central, built by paper's CI): fastest app builds and no Rust for app developers, but needs a release process and versioning in paper, a token even for public GitHub Packages, two releases per cross-cutting change, and lets the apps drift onto different paper versions. Rejected.
- **AAR committed to btlb:** binary blobs in git and easy to drift from the submodule pointer.
- **A separate submodule or pin for Android:** decouples the two apps' paper versions, but lets the library lists and fixes diverge. Rejected.
- **The Mozilla rust-android-gradle plugin:** works, but is lightly maintained; calling the Makefile keeps one build definition in paper for both platforms.
