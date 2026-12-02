# 11. minSdk 28 to start, raised when a newer API gives a better experience

Date: 2026-12-02

## Status

Accepted

## Context

The iOS app targets iOS 26 only. Android devices stay in use much longer. Compose requires API 23 or later, Play requires the target SDK to be at most one year behind the latest Android release, and each supported API level adds test cost. Features used by the plan: WorkManager, Glance, Keystore, notification permission (33+), AppSearch platform storage (31+), per-app language preferences (33+, with AppCompat back-port).

The person decided: start at minSdk 28, but user experience comes first. If a feature is better with a newer API, raise minSdk rather than ship a degraded fallback.

## Decision

- `minSdk = 28` (Android 9) as the starting point.
- `targetSdk` and `compileSdk` at the latest API level Play requires at the time of each release (36 or later at the time of writing).
- **Experience first:** when a step needs an API above minSdk for the experience it promises, minSdk is raised in that step rather than building a reduced version for older devices. Version checks remain fine where the older path gives the same experience (a back-port library, or behaviour that only exists on newer Android, such as the notification permission dialog on 33+).
- Raising minSdk updates this ADR, is mentioned in the release notes of the milestone, and moves the lower test emulator to the new minSdk. Play keeps serving the last compatible version to older devices.
- Known candidate: device search (Step 14) needs AppSearch platform storage, API 31. Following this decision the default is to raise minSdk to 31 with that step; when it starts, the Play Console's share of active installs on Android 9 to 11 is looked at and the choice is confirmed with the person.
- Instrumented tests run locally on emulators at minSdk and at the latest API (there is no Android CI, ADR 0014).

## Consequences

- Covers the large majority of active devices at the start while avoiding the oldest Keystore and background quirks.
- No feature on Android behaves worse on some supported versions than on others; there is less code with version branches to test.
- Raising minSdk drops devices from future updates. The release that does it must say so, and Play Console's device statistics help judge it.

## Alternatives considered

- **26 (Android 8):** a few more old devices, more emulator runs and more background-behaviour differences.
- **31 (Android 12) from the start:** simpler code (AppSearch, splash screen API), but excludes devices before any feature actually needs it.
- **Keep minSdk fixed and degrade quietly on old versions** (the earlier proposal): reaches the most devices, but gives part of the users a lesser app.
