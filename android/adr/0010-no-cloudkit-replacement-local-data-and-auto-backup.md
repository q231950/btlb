# 10. No CloudKit replacement: local data and Auto Backup

Date: 2026-12-02

## Status

Proposed

## Context

The port was expected to need a replacement for CloudKit. Reading the code shows that the iOS app doesn't sync its data through CloudKit: `com.apple.developer.icloud-container-identifiers` in `Entitlements/BTLB.entitlements` is empty, `CKDataModel.xcdatamodeld` is not part of the Xcode project, and Core Data uses a plain `NSPersistentContainer`. The only iCloud use is `NSUbiquitousKeyValueStore` for the last 15 searches (`Packages/Search/.../SearchHistoryController.swift`), which the App Store text describes as "Your search history syncs across all your devices". Accounts and passwords stay on each device.

## Decision

- No sync service on Android. All data stays on the device.
- **Android Auto Backup** (Google's backup of app data, restored when setting up a new device) includes settings, search history, the chosen search library and the Room database (accounts, loans, bookmarks), and **excludes** the credential store and Tink keyset (ADR 0008). Device-to-device transfer uses the same rules (`dataExtractionRules`).
- After a restore, accounts appear and ask for their passwords once.
- Cross-platform sync between iOS and Android is out of scope.

## Consequences

- Search history doesn't sync live between two Android devices; it moves with a backup to a new phone. The Play store text must not claim sync.
- No server, no account system, no extra data in the Data safety form.

## Alternatives considered

- **Own sync through neoneon.dev (via paper):** live sync and even iOS–Android sync, but needs a user identity, server storage and privacy work, for 15 search terms.
- **Firebase or Google Drive app data:** Google sign-in and dependencies for little benefit.
- **Block Store:** limited to small credential-like data, meant for sign-in tokens.
