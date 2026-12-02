# BTLB for Android

> keep track of your library accounts on your Android device

The Android app of BTLB. It doesn't exist yet: this folder holds the plan for building it and the decisions behind it.

- [`PLAN.md`](PLAN.md): the iOS feature inventory, the feature coverage table, and the steps that port the app, grouped into milestones: each step goes to testers, each milestone is a release on Google Play.
- [`adr/`](adr/): architecture decision records (Kotlin and Compose, paper through uniffi, persistence, credentials, background work, distribution, ...).

The app talks to libraries only through [paper](https://github.com/q231950/paper), the Rust library the iOS app uses too, built from the `Packages/shared/paper` submodule (see [ADR 0005](adr/0005-paper-through-uniffi-from-shared-submodule.md)). The iOS app at the root of this repository is not affected by anything in this folder.
