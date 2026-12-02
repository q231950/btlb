# 7. Persistence with Room and DataStore

Date: 2026-12-02

## Status

Proposed

## Context

iOS stores accounts, libraries, loans, charges and bookmarks in Core Data (`Packages/Persistence`, model version 29, with many legacy entities such as `SubLibrary`, `EDProxyObject` and `EDHistoryObject` that are no longer used) and settings, counters and dates in `UserDefaults` of the app group `group.com.elbedev.sync`. The widget reads the same store. There is no data to migrate from iOS to Android.

## Decision

- **Room** (with KSP) for structured data: `account`, `loan`, `charge`, `bookmark`, `bookmark_info`, added in the steps that need them. Only the fields the app uses are modelled; legacy entities are not ported.
- Libraries are **not stored**: they come from paper's `LibraryList` at runtime. Accounts store the library identifier; an account whose library has disappeared from paper is shown with a "library no longer supported" state instead of crashing (iOS removes such libraries in `LibraryManager.removeLibraries(notIn:)`).
- Every schema change ships with a Room migration and a migration test from the previous released version. Schemas are exported to `core/data/schemas/` and committed.
- **DataStore (Preferences)** for settings (notifications, reminder days, AI recommender, app icon), dates of the last updates, search history, chosen search library, app review counters and debug counters.
- Widgets, workers and the app run in one process and share the same database and DataStore; there is no app group equivalent to set up.

## Consequences

- Flows from Room drive the UI (ADR 0004).
- Room's compile-time checked queries and migration tests replace Core Data's mapping models.
- The database and DataStore files stay on the device only; nothing is backed up (ADR 0010).

## Alternatives considered

- **SQLDelight:** good, and multiplatform, which isn't needed here; Room is the platform default with first-party testing support.
- **Plain files or DataStore for everything:** loses queries across accounts and loans that the accounts list, reminders and widgets need.
