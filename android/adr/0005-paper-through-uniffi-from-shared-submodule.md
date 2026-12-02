# 5. paper through uniffi, built from the shared submodule

Date: 2026-12-02

## Status

Proposed

## Context

All library communication (sign-in, accounts, loans, renewals, fees, search, details, availability) lives in paper, a Rust crate with uniffi 0.29.4 proc-macro exports. The iOS app consumes it as a Swift package built locally and in Xcode Cloud from the `Packages/shared/paper` submodule (`make apple`, `make apple-release`, `ci_scripts/ci_post_clone.sh`); the generated `Paper.swift` and the XCFramework are not committed. The Android app must use paper and never re-implement it.

uniffi generates Kotlin that loads a native library through JNA. Android needs `libpaper.so` for each ABI it supports.

## Decision

- The Android build compiles paper from the **same submodule** the iOS app uses, `../Packages/shared/paper`.
- `core/paper` has a Gradle task that runs paper's `make android` (debug) or `make android-release` (release) (added in Step 0, ADR 0006), with the submodule's sources and `Cargo.lock` as task inputs and the outputs as cacheable task outputs. It produces:
  - `libpaper.so` for `arm64-v8a`, `armeabi-v7a`, `x86_64`, added as `jniLibs`,
  - the Kotlin bindings (package `dev.neoneon.paper`), added as generated sources,
  - for JVM tests, `libpaper` for the build machine, put on `jna.library.path`.
- Generated files are not committed, as on iOS.
- Dependencies: `net.java.dev.jna:jna` (AAR on Android, JAR in JVM tests) and kotlinx-coroutines.
- Only `core/paper` imports `dev.neoneon.paper`. It wraps every call in `PaperGateway`, maps records to `core/model` and closes paper objects after use.
- A Gradle property `paper.prebuiltDir` lets CI jobs or developers without Rust use `.so` files and bindings built elsewhere (for example by the paper CI job), as an escape hatch, not the default.
- Developers need rustup, the Android NDK (r28 or later) and `cargo-ndk` (`make prepare-android` in paper).

Changing paper for Android is a paper pull request first, then a bump of the submodule pointer in btlb in the Android step's pull request. Because the pointer is shared, the bump also changes what iOS builds: such a bump needs an iOS build check on a Mac before merging (by the person or the iOS agent).

## Consequences

- Android and iOS always use the same paper commit, the same library list and the same scraping fixes.
- No artefact publishing, no registry credentials.
- Every clean Android build compiles Rust for three ABIs, which is slow; Gradle's build cache and CI caching of paper's `target/` reduce it.
- Android contributors need a Rust toolchain.
- An Android-driven paper change can block on an iOS check (plan, open question 5).

## Alternatives considered

- **Published AAR** (GitHub Packages or Maven Central, built by paper's CI): fastest app builds and no Rust for app developers, but needs a release process and versioning in paper, a token even for public GitHub Packages, and two releases per cross-cutting change. Worth revisiting once paper changes slow down.
- **AAR committed to btlb:** binary blobs in git and easy to drift from the submodule pointer.
- **A separate submodule for Android:** decouples the two apps' paper versions, but lets the library lists and fixes diverge.
- **The Mozilla rust-android-gradle plugin:** works, but is lightly maintained; calling the Makefile keeps one build definition in paper for both platforms.
