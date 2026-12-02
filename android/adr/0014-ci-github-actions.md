# 14. CI on GitHub Actions

Date: 2026-12-02

## Status

Rejected

The person decided against Android CI. There is no Android workflow in btlb or in paper: builds and tests are run locally by the person (see "How a step ships" in [`../PLAN.md`](../PLAN.md)), and release bundles are built and signed locally with the upload key (ADR 0015). The proposal is kept below for the record.

## Context

The iOS app is built by Xcode Cloud (`ci_scripts/`). btlb has no GitHub Actions workflows. paper has one (`cargo build`, `cargo test`). Android builds need Linux runners with the JDK, Android SDK and NDK, Rust and `cargo-ndk`, and an emulator for instrumented tests.

## Decision

- One workflow, `.github/workflows/android.yml` in btlb, triggered by pushes and pull requests that touch `android/**`, `Packages/shared/paper` (the submodule pointer) or the workflow itself. It doesn't run for iOS-only changes, and Xcode Cloud is untouched.
- Jobs: checkout with submodules; set up JDK, Android SDK and NDK, Rust with the Android targets and `cargo-ndk`; cache Gradle and paper's `target/`; `./gradlew lint testDebugUnitTest assembleRelease`; instrumented tests on an emulator (minSdk and latest API, x86_64, KVM-enabled runner).
- Release bundles are built in CI from tags, `android-vX.Y.Z-beta.N` for testing builds of a step and `android-vX.Y.Z` for a milestone release, signed with the upload key from repository secrets and uploaded to Play's internal track with the Gradle Play Publisher or the Play Developer API. Promotion to closed testing and production is done in Play Console (ADR 0015). Secrets never appear in the repository.

## Consequences

- Android pull requests get the same checks every time; the iOS side sees no new checks on pull requests that touch only iOS code. Bumps of the paper submodule, including ones made for iOS, run the Android checks too (ADR 0005).
- Free runner minutes are spent on the Rust build; caching matters.
- The workflow is the one file of the port outside `android/`.

## Alternatives considered

- **Xcode Cloud:** builds Apple platforms only.
- **Bitrise, CircleCI:** another service and account for no gain over GitHub Actions, where the code already lives.
