# 10. No sync and no backup: all data stays on the device

Date: 2026-12-02

## Status

Accepted

## Context

The port was expected to need a replacement for CloudKit. Reading the code shows that the iOS app doesn't sync its data through CloudKit: `com.apple.developer.icloud-container-identifiers` in `Entitlements/BTLB.entitlements` is empty, `CKDataModel.xcdatamodeld` is not part of the Xcode project, and Core Data uses a plain `NSPersistentContainer`. The only iCloud use is `NSUbiquitousKeyValueStore` for the last 15 searches (`Packages/Search/.../SearchHistoryController.swift`), which the App Store text describes as "Your search history syncs across all your devices". Accounts and passwords stay on each device.

Android offers Auto Backup (Google's backup of app data, restored when setting up a new device) and device-to-device transfer. Both are on by default for apps that don't opt out. The person decided that nothing of BTLB's is synced or backed up on Android.

## Decision

- No sync service on Android, for anything, search history included.
- **No backup:** Auto Backup is switched off with `android:allowBackup="false"` in the manifest. There are no `fullBackupContent` or `dataExtractionRules` files, because there is nothing to include or exclude.
- All data (accounts, loans, charges, bookmarks, settings, search history, the chosen search library, the credential store and its Tink keyset, ADR 0007, 0008) stays on the device only and is gone when the app is uninstalled or its data cleared.
- Cross-platform sync between iOS and Android is out of scope.

## Consequences

- After moving to a new phone or reinstalling the app, people add their library accounts again and start with empty bookmarks, settings and search history. The empty states and the sign-in screen are the first thing such a person sees, so they must make adding an account again obvious.
- Search history doesn't sync between devices; the Play store text must not claim sync or backup.
- No server, no account system, no extra data in the Data safety form.
- The credential store needs no backup exclusions of its own (ADR 0008).
- To check in Step 1: on Android 12 and later, for apps targeting API 31 or higher, `android:allowBackup="false"` is documented to stop cloud backups but not device-to-device transfer. If a device-to-device transfer still copies BTLB's data, keeping everything on the device needs a `dataExtractionRules` file that excludes every domain from `<device-transfer>`. That would be an addition to this decision and goes back to the person before it is made.

## Alternatives considered

- **Auto Backup without the credentials** (the earlier proposal): accounts and bookmarks come back on a new phone and only the passwords are asked for again, but app data would leave the device for Google's servers.
- **Own sync through neoneon.dev (via paper):** live sync and even iOS–Android sync, but needs a user identity, server storage and privacy work, for 15 search terms.
- **Firebase or Google Drive app data:** Google sign-in and dependencies for little benefit.
- **Block Store:** limited to small credential-like data, meant for sign-in tokens.
