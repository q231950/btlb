# 14. CI on GitHub Actions

Date: 2026-12-02

## Status

Proposed

## Context

The iOS app is built by Xcode Cloud (`ci_scripts/`). btlb has no GitHub Actions workflows. paper has one (`cargo build`, `cargo test`). Android builds need Linux runners with the JDK, Android SDK and NDK, Rust and `cargo-ndk`, and an emulator for instrumented tests.

## Decision

- One workflow, `.github/workflows/android.yml` in btlb, triggered by pushes and pull requests that touch `android/**`, `Packages/shared/paper` (the submodule pointer) or the workflow itself. It doesn't run for iOS-only changes, and Xcode Cloud is untouched.
- Jobs: checkout with submodules; set up JDK, Android SDK and NDK, Rust with the Android targets and `cargo-ndk`; cache Gradle and paper's `target/`; `./gradlew lint testDebugUnitTest assembleRelease`; instrumented tests on an emulator (API 28 and latest, x86_64, KVM-enabled runner).
- Release bundles are built in CI from tags `android-vX.Y.Z`, signed with the upload key from repository secrets and uploaded to Play's internal track with the Gradle Play Publisher or the Play Developer API (ADR 0015). Secrets never appear in the repository.

## Consequences

- Android pull requests get the same checks every time; the iOS side sees no new checks on its pull requests.
- Free runner minutes are spent on the Rust build; caching matters.
- The workflow is the one file of the port outside `android/`.

## Alternatives considered

- **Xcode Cloud:** builds Apple platforms only.
- **Bitrise, CircleCI:** another service and account for no gain over GitHub Actions, where the code already lives.
