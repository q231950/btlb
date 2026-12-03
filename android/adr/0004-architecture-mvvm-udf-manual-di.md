# 4. Architecture: MVVM with unidirectional data flow and manual dependency injection

Date: 2026-12-02

## Status

Proposed

## Context

The iOS app uses view models (`ObservableObject`) with coordinators, services and repositories, and passes dependencies through the SwiftUI environment. The Android app needs the same separation, plus access to the same repositories from workers, notification actions and widgets, which run without UI.

## Decision

- **Layers:** Compose screen → `ViewModel` (Jetpack) exposing one immutable `UiState` as `StateFlow` and taking events as function calls → repositories in `core/data` → `PaperGateway`, Room, DataStore.
- **Single source of truth:** Room holds accounts, loans, charges and bookmarks. Screens observe Flows from Room; refreshes and renewals write into Room and the UI follows. Search results are not stored.
- **Errors:** paper errors are mapped once in `core/paper` to a sealed `LibraryError` (incorrect credentials, library unavailable, not supported, network, unknown with message), mirroring `PaperErrorInternal` on iOS.
- **Dependency injection:** by hand. `BtlbApplication` owns an `AppContainer` that creates repositories, the gateway and the credential store; view models get them through `ViewModelProvider.Factory`, workers through a custom `WorkerFactory`, widgets through the application.
- **Navigation:** Navigation 3 (added in Step 2). The back stack is a list of `@Serializable` keys that the app module owns and changes itself, like any other state; features take callbacks such as `onLoanClick` and don't know the keys. Each entry has its own `ViewModelStore`. Navigation 3 also brings the list-detail scenes the adaptive layouts of Step 13 need. Navigation Compose with type-safe routes was the alternative; it keeps the back stack inside a `NavController` instead of in app state.
- **Concurrency:** coroutines with injected dispatchers; work that must outlive a screen (renewal from a notification, background refresh) runs in WorkManager.

## Consequences

- View models are tested with fakes and `runTest`, without Android.
- Workers, widgets and notification actions use the same repositories as screens, so behaviour stays the same everywhere, as `AccountUpdater` is shared on iOS.
- Manual DI is a little more wiring code but needs no annotation processing and is easy to read. If wiring grows painful, moving to Hilt or Koin is a later ADR.

## Alternatives considered

- **Hilt:** standard and powerful, but adds kapt or KSP processing, Gradle plugins and generated code for an app with a handful of dependencies.
- **MVI frameworks:** more ceremony than the screens need; plain `StateFlow` state is enough.
