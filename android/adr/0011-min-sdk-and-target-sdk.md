# 11. minSdk 28, target the latest SDK Play requires

Date: 2026-12-02

## Status

Proposed

## Context

The iOS app targets iOS 26 only. Android devices stay in use much longer. Compose requires API 23 or later, Play requires the target SDK to be at most one year behind the latest Android release, and each supported API level adds test cost. Features used by the plan: WorkManager, Glance, Keystore, notification permission (33+, handled conditionally), AppSearch platform storage (31+, optional), per-app language preferences (33+, with AppCompat back-port).

## Decision

- `minSdk = 28` (Android 9).
- `targetSdk` and `compileSdk` at the latest API level Play requires at the time of each release (36 or later at the time of writing).
- Features above minSdk are used with version checks and degrade quietly (no device search below 31).
- CI runs instrumented tests at API 28 and at the latest API.

## Consequences

- Covers the large majority of active devices while avoiding the oldest Keystore and background quirks.
- Raising minSdk later is a new ADR and a release note.

## Alternatives considered

- **26 (Android 8):** a few more old devices, more emulator runs and more background-behaviour differences.
- **31 (Android 12):** simpler code (AppSearch, splash screen API), but excludes too many devices that libraries' patrons, often students, still use.
