# Plan: BTLB for Android

Status: all of Milestone 1 is written. Step 0 is merged into q231950/paper `main` (paper#25 and paper#26), and the `Packages/shared/paper` submodule points at that `main`. Steps 1 to 5 are on one branch, `android-step1-foundation`, pull request #74; the pull requests of the single steps (#75 to #81) were merged into it. They await their first build and test run (see "Steps"); the steps after them are still a plan. There is no Android SDK, NDK, JDK or Rust toolchain on the planning machine, so nothing here was built or run there. The iOS feature inventory comes from reading the code on `main` (`4024fc4`), the paper facts from q231950/paper `main` (`2a31c75`, the commit the `Packages/shared/paper` submodule points at). Decisions are recorded as ADRs in [`adr/`](adr/). The person has answered all open questions of the first draft (see "Settled questions"); the ADRs those answers settle are Accepted, the others are still Proposed.

## Summary

The Android app is a native Kotlin and Jetpack Compose app in `android/` of this repository, with a standard Material 3 look that follows Android's conventions rather than copying iOS (ADR 0002). It talks to libraries only through paper, the Rust library the iOS app already uses, via Kotlin bindings that uniffi generates and a `libpaper.so` built for the Android ABIs from the existing `Packages/shared/paper` submodule, the same pointer iOS builds from (ADR 0005, 0006). Nothing in the iOS app is moved or changed by this plan.

The port is cut into 16 steps (Step 0 to Step 15), grouped into five milestones. Step 0 changes only paper, so that it builds for Android; it ships nothing to users. Every later step is a small increment that builds, is tested, has no half-finished screens or buttons that lead nowhere, and goes to Play's internal and closed testing tracks. Each milestone ends with a production release on Google Play with a staged rollout (ADR 0015). Step 1 is the person's example: a single screen to sign in, which then shows that one account and its loans. When Milestone 5 is done, every feature of the iOS app listed in the inventory below is on Android, or is listed there as deliberately not ported with a reason.

## Where things are

iOS (read only for this plan):
- App target at the root: `BTLBApp.swift`, `BTLBAppViewModel.swift`, `AppDelegate.swift`, and `PaperMapper.swift`, `Classes/RenewUseCase.swift`, `Classes/ValidateAccountUseCase.swift`, the only files that call paper.
- Swift packages in `Packages/`: `Accounts`, `Loans`, `Charges`, `Search`, `Bookmarks`, `BTLBSettings`, `More`, `Libraries`, `LibraryCore` (models, notification rules, RIS and bibliography export, demo account), `LibraryUI`, `Persistence` (Core Data), `Utilities` (credentials, notifications, widget state, background refresh, push), `BTLBIntents`, `Localization`.
- Extensions: `BTLBWidget/` (WidgetKit), `Intents/` (App Intents and App Shortcuts), `BTLBNotificationService/` (its only method is commented out).
- paper: `Packages/shared/paper` (git submodule of q231950/paper). Xcode Cloud builds it in `ci_scripts/ci_post_clone.sh` with `make prepare-apple` and `make apple-release`.

paper (q231950/paper):
- Crate `paper/` with uniffi 0.29.4 proc-macro exports (`paper/include/paper.udl` only declares the `Paper` namespace). Exported objects: `LibraryScraper` (`fetch_account`), `Authenticator` (`verify_credentials`), `RenewalService` (`renew`), `SearchScraper` (`search`), `SearchDetailScraper` (`details_for_url`, `status`), `LibraryList` (`libraries`, `library_for_identifier`), `Recommender` (an OpenAI-compatible client the iOS app does not use, behind the default cargo feature `openai-recommender`, left out of the Android build), and the function `library_search_api`. Records: `Account`, `Loans`, `Loan`, `Balance`, `Charge`, `Notification`, `Library`, `API`, `Configuration`, `SearchResultList`, `SearchResultDetail`, `ItemAvailability`, and the error `PaperError`.
- `LibraryList` holds 28 libraries (27 enabled for login, 27 for search). Library systems: `HamburgPublic` (Bücherhallen scraping), `Opc4v2_13Vzg6` (LBS OPAC scraping), `Paia` (GBV PAIA JSON), `VuFind` and `K10plusSru` (search only).
- `Makefile`: `prepare-apple`, `prepare-android` (adds the four Android Rust targets and `x86_64-unknown-linux-gnu`, installs cargo-ndk), `paper/Makefile`: `apple`, `apple-release` (via cargo-swift, with iOS 13 and macOS 10.15 as deployment targets), `android`, `android-release` (cargo-ndk), `host` and `kotlin-bindings` (Step 0, ADR 0006). `paper/uniffi.toml` puts the Kotlin bindings in `dev.neoneon.paper`; `kotlin-smoke-test/` loads the host library through JNA.
- `paper/Cargo.toml`: `crate-type = ["staticlib", "cdylib", "lib"]`, `reqwest` 0.11 with native-tls everywhere except Android, which gets rustls with bundled roots, `async-openai` (pulls `reqwest` 0.13 with `rustls-platform-verifier`) only with the `openai-recommender` feature.
- CI: `.github/workflows/rust.yml` runs `cargo build` and `cargo test` on Ubuntu. There is no Android CI, in paper or in btlb (ADR 0014): Android builds and tests are run locally.

## iOS feature inventory

Verified against the code. "Not ported" items are explained in the coverage table.

1. **Libraries**: the 28 libraries of paper's `LibraryList`, some for sign-in, some for search (`PaperMapper.swift` `LibraryList`, `Packages/Libraries`). The `Libraries/*.plist` files at the root are not referenced by any code.
2. **Sign in per library**: choose a library, username and password, success, failure and error screens (`Packages/Accounts/.../CreateAccount/`), checked with paper's `Authenticator` and `LibraryScraper`. New accounts get a random animal avatar and a matching name ("Reading Cat", 13 avatars in `LibraryUI` media).
3. **Demo account**: `demo`/`demo` signs in at any library with made-up loans and charges, never reaching a library (`LibraryCore/DemoAccount.swift`, checked in `PaperMapper.swift` before paper is called).
4. **Several accounts**: Accounts tab with every active account's loans and charges, account header (avatar, name, library, loan count), empty state, pull to refresh with a spoken summary, an errors sheet (`Packages/Accounts/.../Section/`).
5. **Edit account**: display name, avatar picker (grid or list), credentials and library, activate or deactivate, delete with confirmation (`EditAccount/`, `Avatars/`).
6. **Loans**: rows with title, due date and due status ("Due tomorrow", "Overdue by 3 days", `Loans/List/DueStatus.swift`), bookmark action on a row, loan detail with cover, due date, renewals, reservations (`locked_by_preorder`), volume, barcode, shelf mark, extra info pairs, and whether a reminder is scheduled (`LoanDetailView.swift`, `ExpirationNotificationView`).
7. **Renewal**: from the loan detail with confirmation, progress, haptics and a VoiceOver announcement (`LoanViewModel.swift`), through paper's `RenewalService`.
8. **Charges**: balance and charges per account in the Accounts tab (`Packages/Charges/AccountChargesRows.swift`).
9. **Launch refresh**: when the last successful update is older than 12 hours, a refreshing screen updates all active accounts at launch (`BTLBAppViewModel.refresh()`, `More/AppRefreshingView`).
10. **Background refresh**: `BGAppRefreshTask` `dev.neoneon.btlb.refresh`, at most hourly (`AppDelegate.swift`), and silent remote pushes with category `refresh` that trigger the same update; the device token is POSTed to `PUSH_NOTIFICATION_SERVER_URL` (`Utilities/Notifications/PushNotificationManager.swift`).
11. **Local notifications** (`LibraryCore/NotificationScheduler.swift`, `Utilities/Notifications/NotificationSynchronisation.swift`): reminders on each of the last N days before the due date (N from 2 to 7, set in Settings), "expires today", "expired" (repeating daily), renewal success and failure, "accounts updated" with or without changes, "no account active". Reminders fire at the preferred hour (`preferredNotificationHour`, 6 o'clock by default, no UI); N defaults to 3. Actions: Renew, Try to renew, Refresh accounts.
12. **Catalogue search**: Search tab, choice of library (starts with the Staatsbibliothek zu Berlin), results with paging, result detail with cover, data entries, availability per location, bookmark, export, a hint when a library doesn't support something (`Packages/Search`).
13. **Search history**: the last 15 searches as suggestions, deletable, synced through iCloud key-value storage (`SearchHistoryController.swift`, `NSUbiquitousKeyValueStore`).
14. **Bookmarks**: bookmark loans and search results, Bookmarks tab with filter, detail, delete (swipe and detail), haptics (`Packages/Bookmarks`, `Utilities/BookmarkService.swift`).
15. **Export**: one bookmark, all bookmarks or a search result as Text, Markdown or RIS (Citavi, Zotero) through the share sheet (`LibraryCore/Bibliography`, `Export`, `RIS`, `LibraryUI/BibliographyExportMenu.swift`).
16. **AI recommender**: off by default, switched on in Settings; choose up to 10 bookmarks, get up to three recommendations from neoneon.dev, requests signed with App Attest; info screen with a feedback mail to support (`Bookmarks/AI/`).
17. **Widgets**: lock screen inline, circular and rectangular, small, medium, large and extra large; next due date and loans, or a hint when no account is active (`BTLBWidget/`, `Utilities/Widget/`).
18. **App Intents and Shortcuts**: "Renew items" (choose renewable loans, renew, spoken result), "Perform search" and the system search intent; Siri phrases; a Siri tip in the Accounts tab; Shortcuts link in About (`Intents/`, `Packages/BTLBIntents`).
19. **Spotlight**: loans are indexed; opening one shows the loan detail (`CoreSpotlightSynchronisation.swift`, `BTLBApp.handleSpotlight`).
20. **URL scheme**: `btlb://search?query=...` opens the search with the query (`BTLBApp.handleIncomingURL`).
21. **More tab**: Settings, About, Open Source (`Packages/More`, `Packages/BTLBSettings`).
22. **Settings**: alternate app icon, notifications on/off (with a hint and a link to system settings when not allowed), reminder days, "accounts updated" notifications, last automatic and manual update, AI recommender, debug info (an alert with background refresh counts), version.
23. **About**: about text, Shortcuts link, how libraries work, privacy policy, supported libraries, security, "Write a review".
24. **Open Source**: description, licence, link to the GitHub repository.
25. **App review prompt**: after at least 2 renewals and 2 launches, then at most every 8 months (`BTLBSettings/AppReviewService.swift`).
26. **Accessibility**: labels, announcements, Dynamic Type, Reduce Motion, Voice Control input labels, a "Due soon" rotor (see `Documentation/Accessibility-plan.md`).
27. **Localisation**: English (source), German, Spanish, French, Turkish, Ukrainian in every string catalogue.
28. **Privacy and security**: passwords in the keychain only, file protection until first unlock, no tracking (`PrivacyInfo.xcprivacy`).

Not features, checked and left out: no onboarding flow (empty states explain the app instead); no CloudKit data sync (the iCloud container list in `Entitlements/BTLB.entitlements` is empty and `CKDataModel.xcdatamodeld` isn't in the Xcode project); universal links for `neoneon.dev` are declared but the handler only prints the URL; `SearchTip` (TipKit) is defined but never shown; the notification service extension does nothing.

## Feature coverage

| # | iOS feature | iOS mechanism | Android equivalent | Step |
|---|---|---|---|---|
| 1 | Libraries | paper `LibraryList` | paper `LibraryList` via uniffi | 1 |
| 2 | Sign in per library | SwiftUI flow, paper `Authenticator`/`LibraryScraper` | Compose flow, same paper calls | 1 |
| 3 | Demo account | `LibraryCore/DemoAccount` | Kotlin rewrite in `core/data`, not in paper (ADR 0016) | 1 |
| 4 | Accounts overview, several accounts | Core Data, `Accounts` package | Room, `feature/accounts` | 1 (one), 4 (several) |
| 5 | Edit account, avatars, activate, delete | `EditAccount`, `Avatars` | Compose screens | 4 |
| 6 | Loans list, due status | `Loans` package | `feature/loans` | 1 |
| 6 | Loan detail | `LoanDetailView` | Compose detail screen | 2 |
| 7 | Renewal | paper `RenewalService` | paper `RenewalService` | 2 |
| 8 | Charges | `Charges` package | Compose section | 3 |
| 9 | Launch refresh after 12 h | `AppRefreshingView` | Same rule at app start | 4 |
| 10 | Background refresh | `BGAppRefreshTask` | WorkManager periodic work every 12 hours, one run aimed at the early morning (ADR 0009) | 5 |
| 10 | Silent push refresh | APNs, token registered with neoneon | FCM data messages from neoneon, token registered with neoneon through paper; needs FCM support in neoneon (ADR 0009) | 12 |
| 11 | Due-date reminders and actions | `UNUserNotificationCenter`, categories | `NotificationManagerCompat`, channels, actions handled by a receiver and WorkManager | 5 |
| 12 | Catalogue search, detail, availability | `Search` package, paper scrapers | `feature/search`, same paper calls | 6 |
| 13 | Search history, synced | `NSUbiquitousKeyValueStore` | DataStore, on the device only: no sync, no backup (ADR 0010) | 6 |
| 14 | Bookmarks | Core Data `EDItem`, `Bookmarks` | Room, `feature/bookmarks` | 7 |
| 15 | Export Text, Markdown, RIS | `ShareLink`, `Transferable` | `ACTION_SEND` with `FileProvider` | 8 |
| 16 | AI recommender | neoneon.dev, App Attest | paper client for neoneon, Play Integrity verified by neoneon; needs Play Integrity support in neoneon | 11 |
| 17 | Widgets | WidgetKit, App Group | Jetpack Glance widgets (no lock screen widgets on Android phones) | 9 |
| 18 | Renew via Siri / Shortcuts | App Intents, App Shortcuts | Launcher app shortcuts, a "Renew items" screen, widget and notification actions (ADR 0017) | 10 |
| 18 | Search via Siri / Shortcuts | `PerformSearchIntent`, `SearchIntent` | Launcher shortcut "Search", `btlb://search` deep link | 10 |
| 18 | Siri tip, Shortcuts link | `SiriTipView`, `ShortcutsLink` | Hint card for the launcher shortcuts | 10 |
| 19 | Spotlight | Core Spotlight | AppSearch platform storage (API 31+, ADR 0011) | 14 |
| 20 | `btlb://search` | `onOpenURL` | Intent filter for `btlb://search` | 6 |
| 21 | More tab | `More` package | Navigation bar destination "More" | 5 |
| 22 | Settings: notifications | `SettingsSectionView` | Settings screen | 5 |
| 22 | Settings: AI recommender | same | Settings screen | 11 |
| 22 | Settings: alternate app icon | `setAlternateIconName` | `activity-alias` switch | 13 |
| 22 | Settings: debug info | `DebugCenter` | Debug info screen | 13 |
| 23 | About | `AboutSectionView` | About screen | 5 |
| 24 | Open Source | `OpenSourceSectionView` | Open Source screen with licences | 5 |
| 25 | App review prompt | `requestReview`, App Store link | Play In-App Review API, Play Store link | 5 |
| 26 | Accessibility | VoiceOver, Dynamic Type, ... | TalkBack, font scale, Switch Access, Voice Access, in every step; final pass in 15 | 1 to 15 |
| 27 | Localisation (6 languages) | String catalogues | `strings.xml`: English and German in every step from 1, Spanish, French, Turkish and Ukrainian from 15 (ADR 0012) | 1 to 15 |
| 28 | Credentials in keychain | Keychain | Android Keystore + Tink (ADR 0008) | 1 |
| 28 | Haptics | `FeedbackController` | Compose `HapticFeedback` | 2, 7 |
| — | Large screens (iPad) | SwiftUI adapts | Material 3 adaptive list-detail | 13 |
| — | Universal links, `SearchTip`, notification service extension | declared but without behaviour | Not ported | — |
| — | `Libraries/*.plist`, legacy Core Data entities | unused | Not ported | — |

## Decisions

See [`adr/`](adr/):

- [0001 Record architecture decisions](adr/0001-record-architecture-decisions.md)
- [0002 Kotlin and Jetpack Compose](adr/0002-kotlin-and-jetpack-compose.md)
- [0003 Folder layout, package name and modules](adr/0003-folder-layout-package-name-and-modules.md)
- [0004 Architecture: MVVM with unidirectional data flow and manual dependency injection](adr/0004-architecture-mvvm-udf-manual-di.md)
- [0005 paper through uniffi, built from the shared submodule](adr/0005-paper-through-uniffi-from-shared-submodule.md)
- [0006 paper changes for Android builds](adr/0006-paper-changes-for-android-builds.md)
- [0007 Persistence with Room and DataStore](adr/0007-persistence-room-and-datastore.md)
- [0008 Credential storage with Android Keystore and Tink](adr/0008-credential-storage-keystore-and-tink.md)
- [0009 Background refresh and notifications with WorkManager, push refresh through neoneon](adr/0009-background-refresh-and-notifications-workmanager.md)
- [0010 No sync and no backup: all data stays on the device](adr/0010-no-sync-and-no-backup-data-stays-on-the-device.md)
- [0011 minSdk 28 to start, raised when a newer API gives a better experience](adr/0011-min-sdk-and-target-sdk.md)
- [0012 Localisation: English and German first, four more languages later](adr/0012-localisation-english-and-german-first.md)
- [0013 Testing strategy](adr/0013-testing-strategy.md)
- [0014 CI on GitHub Actions](adr/0014-ci-github-actions.md) (Rejected: no Android CI, builds and tests run locally)
- [0015 Distribution through Google Play, one production release per milestone](adr/0015-distribution-play-one-production-release-per-milestone.md)
- [0016 What lives in paper and what in the app](adr/0016-what-lives-in-paper-and-what-in-the-app.md)
- [0017 Android counterparts of iOS system integrations](adr/0017-android-counterparts-of-ios-system-integrations.md)

## Milestones

Steps are small so that each can be built, reviewed and tested on its own; milestones are what the public gets. Each milestone is one production release with a staged rollout (ADR 0015). The steps inside it go to Play's internal and closed testing tracks as they are done.

| Milestone | Version | Steps | What people get |
|---|---|---|---|
| 1 | 1.0.0 | 0, 1, 2, 3, 4, 5 | Your loans, renewals and reminders |
| 2 | 1.1.0 | 6, 7, 8 | Search, bookmarks and export |
| 3 | 1.2.0 | 9, 10 | Widgets and launcher shortcuts |
| 4 | 1.3.0 | 11, 12 | AI recommender and push refresh (needs neoneon) |
| 5 | 1.4.0 | 13, 14, 15 | Large screens, device search, four more languages |

Why this grouping:

- **Milestone 1** is the smallest app that does what people use BTLB for: see every account's loans, renew them, and get reminded before they are due. A public version without reminders or with only one account would fall short of the iOS app's core. The closed test that a personal Play account needs before its first production release (12 testers for 14 days) starts after Step 1 and runs while Steps 2 to 5 are built, so it costs little extra time.
- **Milestone 2** adds the other half of the app, finding books: catalogue search, bookmarks and their export build on each other and are useful together.
- **Milestone 3** brings BTLB outside the app: home screen widgets, launcher shortcuts and renewing several loans at once. Device search is not in it, so these don't wait for it.
- **Milestone 4** holds the two steps that need server work in q231950/neoneon: Play Integrity verification for the recommender and FCM for push refresh. Their paper clients share the neoneon groundwork. If neoneon isn't ready when Milestone 5 is, Milestone 5 ships first and the versions follow the release order; if only one of the two server pieces is ready, its step may move into the milestone being built.
- **Milestone 5** completes the port: tablets and foldables, the alternate icon and debug info, device search as its own step, and Spanish, French, Turkish and Ukrainian, added once every screen exists (ADR 0012). It ends with the parity check against the inventory.

## How a step ships

Each step below starts with what people get, then how it is built, how it is tested and when it is done. On top of its own criteria, every step from Step 1 on reaches testers only when:

- These checks pass when run locally (there is no Android CI, ADR 0014): Gradle build of `debug` and `release`, unit tests, Robolectric and Compose UI tests, Android Lint without new warnings, instrumented tests on an emulator at minSdk and at the latest API (ADR 0013).
- The paper bindings smoke test passes on the JVM and on the emulator (the `.so` loads, `LibraryList().libraries()` returns the libraries).
- Every new string exists in English and German, and from Step 15 on in all six languages (ADR 0012).
- New screens use standard Material 3 components and patterns (ADR 0002), were checked with TalkBack, at font scale 200 % and in dark theme, and the Compose accessibility checks in the UI tests pass.
- There is no screen, button or setting that leads nowhere or says "coming soon", in testing builds too.
- A real device was used for a manual smoke test with the demo account and, where the step touches libraries, a real account (at least one PAIA library and Bücherhallen Hamburg, if a person with such an account can test).
- Any API above minSdk the step needs was handled as ADR 0011 says: minSdk raised, not a reduced fallback, unless the older path gives the same experience.
- Any paper bump in the step keeps the iOS app building and passing its tests, confirmed on a Mac (ADR 0005).
- `versionCode` is raised, `versionName` is the milestone's version with a testing suffix (`1.0.0-beta.N`), the bundle is signed (Play App Signing), uploaded to the internal testing track and, once checked there, promoted to closed testing (ADR 0015).
- Database changes come with a Room migration and a migration test from the previous build that reached testers (ADR 0007).
- The Status column of this plan's step list is updated.

## How a milestone ships

A milestone goes to production when all its steps are done and:

- Its last build has been on closed testing long enough for testers to use it day to day (at least a few days), without open crashes or regressions. For Milestone 1 additionally: the closed test with at least 12 testers for 14 days is complete and Play has granted production access (ADR 0015).
- An install of the previous production version (for Milestone 1: of the first testing build) upgrades to it and keeps its accounts, loans and settings.
- Release notes, the store listing and screenshots are up to date in the app's languages.
- The Data safety form in Play Console matches what the app now handles.
- It is tagged `android-vX.Y.Z`, passes Play review, and is rolled out in stages while Android vitals and reports are watched; the rollout is halted if they get worse.

## Steps

| Step | Milestone | Ships | Status |
|---|---|---|---|
| 0 | 1 | paper builds for Android (no app release) | merged into paper `main` (paper#25, paper#26), submodule at `2a31c75` |
| 1 | 1 | Sign in and see your loans | done, awaiting build and testing (#74, with #75 and #76 merged into it) |
| 2 | 1 | Loan details and renewal | done, awaiting build and testing (#74, with #77 merged into it) |
| 3 | 1 | Charges | done, awaiting build and testing (#74, with #78 merged into it) |
| 4 | 1 | Several accounts | done, awaiting build and testing (#74, with #79 merged into it) |
| 5 | 1 | Reminders, background refresh and the More tab | done, awaiting build and testing (#74, with #80 and #81 merged into it) |
| 6 | 2 | Catalogue search | done, awaiting build and testing (stacked PR, Milestone 2) |
| 7 | 2 | Bookmarks | done, awaiting build and testing (stacked PR, Milestone 2) |
| 8 | 2 | Export | done, awaiting build and testing (stacked PR, Milestone 2) |
| 9 | 3 | Home screen widgets | done, awaiting build and testing (stacked PR, Milestone 3) |
| 10 | 3 | Launcher shortcuts and renewing several loans | done, awaiting build and testing (stacked PR, Milestone 3) |
| 11 | 4 | AI recommender | not started |
| 12 | 4 | Push refresh through neoneon | not started |
| 13 | 5 | Large screens, app icon and debug info | not started |
| 14 | 5 | Device search | not started |
| 15 | 5 | Spanish, French, Turkish and Ukrainian, and the parity check | not started |

## Milestone 1: Your loans, renewals and reminders (1.0.0)

### Step 0: paper builds for Android

**What people get:** nothing visible. paper gains an Android build that later steps use. The iOS app keeps working unchanged.

**Implementation (q231950/paper only, ADR 0006):**
1. `paper/Cargo.toml`: `crate-type = ["staticlib", "cdylib", "lib"]`. `cdylib` gives `libpaper.so`; `staticlib` stays for cargo-swift.
2. TLS: turn off reqwest's default features and pick TLS per target: `native-tls` (today's default) for Apple and Linux, `rustls-tls` for Android, so that no OpenSSL has to be cross-compiled and iOS keeps exactly what it uses today.
3. Put `Recommender` and `async-openai` behind a cargo feature `openai-recommender`, on by default (Apple and the CLI are unchanged), off in the Android build. This keeps `reqwest` 0.13 and `rustls-platform-verifier` (which needs JNI set-up on Android) out of the `.so`.
4. `paper/uniffi.toml`: `[bindings.kotlin] package_name = "dev.neoneon.paper"`, `cdylib_name = "paper"`. Swift bindings don't read it.
5. Export `#[uniffi::export] fn library_search_api(library: Library) -> API`, so apps don't re-implement `Library::search_api()` (iOS does it in `PaperMapper.swift` `resolvedSearchApi` and can keep doing so).
6. `paper/Makefile`: `android` and `android-release` targets: `cargo ndk -t arm64-v8a -t armeabi-v7a -t x86_64 -o <out>/jniLibs build -p paper --no-default-features` (with the other default features listed), then `cargo run -p uniffi-bindgen generate --library <.so> --language kotlin --out-dir <out>/kotlin`. A `host` target builds `libpaper` for the build machine, for JVM tests. Native libraries are linked with 16 KB page alignment (NDK r28 or later does it by default; otherwise `-C link-arg=-Wl,-z,max-page-size=16384`), which Play requires.
7. Root `Makefile` `prepare-android`: add `cargo install cargo-ndk`.
8. README: an "Make Kotlin bindings" section next to "Make Swift Package".

**Tests:**
- `cargo test` as before.
- Run locally (there is no Android CI, ADR 0014): `make prepare-android`, `make android-release`, check that the three `.so` files exist and are 16 KB aligned (`llvm-readelf -l`), and that the Kotlin file was generated.
- Run locally: a small JVM test (Gradle project `kotlin-smoke-test/` at the root of the paper repository) that loads the host library through JNA and calls `LibraryList().libraries()`.
- iOS: `make apple`, an Xcode build of BTLB and the iOS tests on a Mac, to confirm nothing changed for iOS (the person or the iOS agent, not possible on Linux). The submodule pointer is shared, so this is required before the bump (ADR 0005).

**Done when:** the local checks above pass, the paper PR is merged, `make apple`, the iOS build and its tests were confirmed on a Mac, and the README explains the Android build.

**As built:** paper#25 (`c4224a1`) made the changes above, with paper's README section "Make Kotlin bindings". Its `paper/Makefile` has a `host` target for the build machine's `libpaper` and a `kotlin-bindings` target that generates the Kotlin from it, without the NDK; `android` and `android-release` build on `kotlin-bindings`. With the `cdylib`, `make apple` linked the iOS library for rustc's default iOS 10, which lacks a symbol aws-lc-sys needs, so paper#26 (`2a31c75`) sets the deployment targets of `Package.swift` (iOS 13, macOS 10.15) for `apple` and `apple-release`. Both are on paper's `main`, and the `Packages/shared/paper` submodule points at `2a31c75` for both apps.

### Step 1: Sign in and see your loans

**What people get:** the first BTLB for Android, for testers. On first launch a single screen asks for a library, username and password. After signing in, the same screen shows that account: name, library, and its loans with title, author, due date and due status ("Due in 3 days", "Overdue by 2 days"), soonest first. Pull down to update. A menu offers "Sign out", which removes the account and its password from the device. Wrong credentials, a library that is down, or no network show a clear message. Signing in with `demo`/`demo` shows a demo account, so anyone, including Play's reviewers, can try the app. The sign-in screen is also what people see after a reinstall or on a new phone, since nothing is backed up (ADR 0010).

**Implementation:**
- Gradle project in `android/` (ADR 0003): `app`, `core/model`, `core/paper`, `core/data`, `core/ui`, `core/testing`, `feature/accounts`, `feature/loans`; version catalogue `gradle/libs.versions.toml`; application ID and package `dev.neoneon.btlb`.
- `core/paper`: Gradle task that runs `make android` (or `android-release` for release builds) in `../Packages/shared/paper` and adds the generated Kotlin and `jniLibs` as generated sources (ADR 0005). JNA and kotlinx-coroutines dependencies. A `PaperGateway` interface with `signIn`, `fetchAccount`, `libraries`, and its implementation that maps paper records to `core/model` types and `PaperException` to app errors (the mapping that `PaperMapper.swift` does on iOS). paper objects are closed after use.
- `core/model`: `Library`, `Account`, `Loan`, `DueStatus` (port of `DueStatus.swift` with its tests), due date parsing of paper's `dd.MM.yyyy` strings.
- `core/data`: Room database with `account` and `loan` tables (ADR 0007), `AccountRepository` (sign in, refresh, sign out), credential store on Keystore and Tink (ADR 0008), `DemoAccount` (Kotlin rewrite of `LibraryCore/DemoAccount.swift`, ADR 0016).
- `feature/accounts`: sign-in form (library picker with the libraries enabled for login, username, password with show/hide, sign-in button with progress), account screen with loans. `feature/loans`: loan row.
- `app`: `MainActivity`, Material 3 theme (light and dark, dynamic colour on Android 12 and later with a BTLB colour scheme as fallback, ADR 0002), app icon from `app-icon/` as an adaptive icon, `android:allowBackup="false"` and no backup or data extraction rules (ADR 0010).
- Strings for these screens in English and German, taken from the iOS catalogues where the same text exists (ADR 0012).
- Play Console (ADR 0015): the person's existing personal developer account if Google hasn't closed it, otherwise a new personal account; app created, Play App Signing, internal and closed testing tracks, at least 12 testers recruited for the closed test, store listing draft in English and German, privacy policy URL, Data safety form ("no data collected": credentials stay on the device and are sent only to the library), demo credentials in the App access section.

**Tests:**
- Unit: `DueStatus` (all cases, like the iOS tests), date parsing, error mapping, `DemoAccount`, `AccountRepository` with a fake `PaperGateway` and an in-memory Room database, credential store round trip (Robolectric).
- Paper integration: JVM test against the host `libpaper` for `LibraryList` and the error mapping of a failed sign-in with empty credentials (`CredentialsBadInput`, no network needed).
- Compose UI tests with a fake gateway: sign in succeeds, wrong password, library down, no network, sign out, pull to refresh; accessibility checks on.
- Instrumented smoke test on the emulator: the app starts, the demo account signs in and shows loans, the `.so` loads on x86_64.
- Manual: a device-to-device transfer to a second phone (or `adb shell bmgr`) confirms that no BTLB data is copied with `allowBackup="false"` (ADR 0010).

**Done when:** the common criteria above hold, a real account at a PAIA library and one at Bücherhallen Hamburg were signed in on a real device, and the build is on the closed testing track with the 14-day closed test running.

### Step 2: Loan details and renewal

**What people get:** tapping a loan opens its details: cover image, title, author, due date with due status, number of renewals, whether it is reserved by someone else, volume, barcode, shelf mark and the extra information the library provides. A "Renew" button renews the loan after a confirmation; it shows progress, then the new due date or why the renewal failed, with a haptic and a TalkBack announcement. Loans that can't be renewed say so instead of offering the button.

**Implementation:**
- `PaperGateway.renew(loan, account)` through paper's `RenewalService.renew(item_number, renewal_token, configuration)`; the PAIA item URI and OPAC tokens travel in `renewal_token` as on iOS (`Classes/RenewUseCase.swift`).
- `loan` table gains the detail fields; the repository updates the loan with the renewed due date, count and renewability. Demo loans renew without change, as on iOS.
- Loan detail screen in `feature/loans`, cover via Coil. Renewal state machine in the view model (idle, confirming, renewing, renewed, failed).
- Navigation: Navigation 3, with the back stack as a list of `@Serializable` keys the app owns (ADR 0004). Database version 2 with a migration from version 1.
- As built: paper's loans have no volume (nor does iOS fill it), so the volume row shows only once paper sends one; renewal failures say why (the library's own reason where PAIA gives one), which iOS doesn't; the TalkBack announcement is a live region on the result.

**Tests:** view model tests for every renewal outcome and paper error; repository test that a renewal updates only that loan; Compose UI test of confirm, cancel, success, failure; demo renewal; manual renewal of a real loan on a device (only where a tester is happy to renew one).

**Done when:** the common criteria hold and a real renewal was seen to work on at least one library system.

### Step 3: Charges

**What people get:** the account screen shows the balance and every charge (reason, item, date, amount) when the library reports fees, and nothing extra when there are none.

**Implementation:** `charge` table and balance on the account, filled from paper's `Account.balance`; currency formatting per locale like `String+CurrencyConversion.swift`; section in `feature/accounts` (port of `AccountChargesRows`).

**As built:** database version 3 with a migration from version 2: a `charge` table (reason, item, day, amount owed in cents) and the library's total on the account. Amounts are kept in cents (`Euros`); paper's charge timestamps become days in Europe/Berlin. The section shows the sum of what is owed, like iOS, rather than the library's total, because libraries count it differently (PAIA sends the sum of the fees, `1.00 EUR`; Bücherhallen Hamburg the account balance, negative when fees are owed, `-2,00 €`); the total is stored for later use. Settled charges say "(settled)" after the reason, and when every charge is settled the section ends with iOS's congratulation instead of a sum. Each charge shows its item and day too, which iOS stores but doesn't show.

**Tests:** mapping and formatting unit tests (German and English amounts, `"1.00 EUR"` from PAIA, `"1,50 €"`), Compose test with and without charges, demo account shows its charge.

**Done when:** the common criteria hold.

### Step 4: Several accounts

**What people get:** more than one library account. An "Add account" button opens the sign-in flow again; new accounts get an animal avatar and name, which can be changed. The Accounts screen lists all active accounts with their loans and charges, each under a header with avatar, name, library and number of loans. An account can be edited (name, avatar, credentials, library), deactivated (kept but not updated or shown), activated again, or deleted after a confirmation. Pull to refresh updates all active accounts at once and says how it went; failures per account are listed. When the last update is older than 12 hours, the app updates all accounts at launch.

**Implementation:** account list, edit screen and avatar picker in `feature/accounts` (13 avatar images exported from `Packages/LibraryUI/.../Media.xcassets`); parallel refresh with structured concurrency, one failure doesn't cancel the others; last manual and automatic update dates in DataStore; Step 1's single-account screen becomes the list (sign out becomes "delete account" in the edit screen).

**As built:** database version 4 with a migration from version 3: accounts gain a display name, an avatar (stored as iOS's image name, `avatar-cat`) and whether they are active. An account from Step 3 keeps everything, goes by the account holder's name (what Step 3 showed above its loans), gets the cat, iOS's avatar for accounts without one, and stays active. The avatars are the 12 iOS offers, as JPEGs in `core/ui` (iOS leaves its chick out, so does Android); they are 1024 pixels wide and decoded at the size they are shown. Adding an account picks a random avatar and its name in the app's language ("Reading Cat", "Lesekatze"); adding the same account again keeps its name and avatar. "Add Account" in the top bar and in the empty state opens the sign-in form as its own screen. Tapping an account's header opens its settings, as on iOS: avatar picker, name, library, card number, a new password (the stored one isn't shown; empty keeps it), the active switch, and "Delete Account" in the top bar. A new library, card number or password is signed in to through paper before anything is stored; another account with the same card number at that library is refused. Activating an account updates it first, as iOS signs in to activate one; it stays inactive if that fails. Inactive accounts are listed below the active ones with "not activated" and an "activate" button, as on iOS, so they stay reachable without a separate screen. Updating all accounts runs each account in its own coroutine; failures are collected per account, listed in a dialog (iOS's `ErrorView`), and when nothing failed a snackbar, which TalkBack reads, says "Accounts updated." with the number of loans due within 3 days (iOS's default reminder threshold, a setting from Step 5). The last manual and automatic updates are kept in DataStore; adding an account counts as a manual update, since it loads the account, and an update counts as successful when at least one account was updated. At launch the app updates all active accounts with a refreshing screen when the later of the two is more than 12 hours ago (`LaunchRefreshRule`); unlike iOS, accounts that were never updated (as after upgrading from Step 3) are updated too, and the accounts that failed are listed instead of iOS's single "Refresh failed" alert.

**Tests:** repository tests for add, edit, (de)activate, delete (password removed too), parallel refresh with mixed results; launch refresh rule (older or younger than 12 hours, no active accounts); Compose tests of the list, edit and delete flows; migration test from Step 3's database version.

**Done when:** the common criteria hold, and an install of the Step 3 build upgraded to Step 4 kept its account.

### Step 5: Reminders, background refresh and the More tab

**What people get:** BTLB keeps accounts up to date in the background, twice a day with one update in the early morning, and reminds people before loans are due: on each of the last N days before the due date (N from 2 to 7, 3 by default), on the due date, and every day once overdue, at 6 in the morning like on iOS. Reminders for renewable loans have a "Renew" action, the due-date one also "Refresh accounts"; renewing from a notification confirms success or failure with another notification. A notification tells when a background update found changes. A navigation bar appears with "Accounts" and "More". More holds Settings (notifications on or off with a link to system settings when Android blocks them, reminder days, "accounts updated" notifications, last automatic and manual update), About (the iOS texts, supported libraries, privacy policy, a note that all data stays on this device and isn't backed up, "Rate BTLB"), and Open Source (licence, GitHub link, third-party licences). After a few renewals the app asks once for a Play rating, at most every 8 months.

**Implementation (ADR 0009):**
- `RefreshAccountsWorker`: unique periodic work every 12 hours, needs network, enqueued with an initial delay so that one run falls in the early morning, one hour before the preferred reminder hour (5 o'clock by default); re-anchored when it has drifted by more than about two hours. Updates all active accounts through the repository, then reschedules reminders. Ports the rules of `NotificationSynchronisation.swift` and `NotificationType` into a pure `ReminderPlanner` (input: loans, settings, now; output: notifications to post).
- `ReminderWorker`: one daily unique work at the preferred hour that posts what `ReminderPlanner` says is due today; no exact alarms.
- Notification channels (reminders, renewals, account updates), `POST_NOTIFICATIONS` request on Android 13+ when reminders are switched on, actions handled by a `BroadcastReceiver` that enqueues expedited work for renew and refresh.
- The loan detail says when the next reminder for the loan is due, like `ExpirationNotificationView` on iOS.
- `feature/more`: Settings, About, Open Source (OSS licences plugin or a generated list); Material 3 navigation bar in `app`; Play In-App Review.

**As built:** reminders and background refresh (#80), then the More tab (#81), both merged into #74. The reminder settings (notifications on by default, reminder days 3, account update notifications off, preferred hour 6 without a screen, as on iOS) are in DataStore, and "due soon" after updating follows the reminder days. `ReminderPlanner` and `BackgroundSchedule` are pure, in `core/model`; the workers, notifications and the receiver of their buttons are in `app/background`, as they need the container and the manifest. `RefreshAccountsWorker` and `ReminderWorker` are unique periodic work, 12 hours with a network and 24 hours, enqueued with a delay to the next 5:00 or 17:00 and 6:00; they are enqueued again at start when the next run is more than two hours off those times, measured on WorkManager's next scheduled run (the last automatic update can't tell, as the launch refresh records it at any time of day), or when they were scheduled for another hour (a tag on the work). The reminders of a day are posted once each: at the preferred hour, after a background update and whenever the loans or the settings change, so a loan due today is still reminded of after 6:00; reminders of loans that were renewed or returned meanwhile are taken away. Reminders, their notifications and their buttons know a loan by its barcode, as iOS's notification identifiers do, because every update stores loans again with new IDs; renewing from a notification finds the loan by barcode in an active account. "Account updated" is posted when a background update changed loans or charges and the setting allows it; iOS's "up to date" notification without changes isn't ported. Expedited work shows a small notification while it runs on Android 11 and earlier. Nothing is posted without Android's permission, which Settings asks for on Android 13 and later when notifications are switched on (or with "Allow notifications" while they are on), with a link to the system settings once it can't be asked for any more. The loan detail tells the next reminder with iOS's texts, and nothing when notifications are off or not allowed. iOS's emoji in notification titles are left out, as TalkBack reads them by name. A navigation bar with Accounts and More shows on those two screens. `feature/more` has Settings, About (iOS's texts without the Shortcuts link, which comes with Step 10; the supported libraries from paper; the note that all data stays on the device; a privacy policy in `android/PRIVACY.md`; "Rate BTLB" opening the Play Store) and Open Source (GPL-3.0, GitHub, third-party licences). The third-party licences come from the AboutLibraries Gradle plugin, which lists the Maven libraries of each variant when the app is built, shown by the app with `org.json`, so they work without Google Play services; paper is listed by hand, its Rust crates aren't listed yet. The Play rating follows `AppReviewService`: after 2 successful renewals in the loan detail and 2 launches, then at most every 8 months (Play In-App Review, which does nothing without Google Play). No database migration was needed.

**Tests:** `ReminderPlanner` unit tests ported from `NotificationSchedulerTests.swift` and extended (thresholds 2 and 7, due today before and after the preferred hour, overdue, not renewable, notifications off); tests of the initial-delay calculation (before and after the morning time, across a daylight saving change, a changed reminder hour) and of the re-anchoring rule; worker tests with `WorkManagerTestInitHelper`; receiver test for each action; settings view model tests; manual test on a device with Doze (`adb shell dumpsys deviceidle force-idle`) and with notifications denied.

**Done when:** the common criteria hold and a device left alone overnight refreshed in the early morning and reminded as expected.

**Milestone 1 is done when** Steps 0 to 5 are done and "How a milestone ships" holds, including the completed 14-day closed test and production access.

## Milestone 2: Search, bookmarks and export (1.1.0)

### Step 6: Catalogue search

**What people get:** a "Search" destination in the navigation bar. Search starts in the Staatsbibliothek zu Berlin; a library button switches to any library that supports search. Results load page by page while scrolling; a result opens its details with cover, all catalogue data and availability per location. The last 15 searches are offered as suggestions and can be deleted. `btlb://search?query=...` links open the search with that text. When a library can't search or something goes wrong, the screen says so.

**Implementation:** `feature/search` with a Material 3 search bar; `PaperGateway.search(text, nextPageUrl, library)` and `details(url, library)` through `SearchScraper` and `SearchDetailScraper` with `library_search_api(library)` (Step 0); availability status through `SearchDetailScraper.status`; search history and chosen library in DataStore, on the device only (ADR 0010); deep link intent filter.

**As built:** `feature/search` (new module) with the search destination and a result's details; Search is the second destination of the navigation bar, between Accounts and More. The search starts in BERLIN (`DEFAULT_SEARCH_LIBRARY_IDENTIFIER`, as iOS defaults to Berlin since #45) until people choose another; the library button lists the libraries paper says are enabled for search, not only those that can be signed in to, and choosing one while results are shown searches it again for the same text, so results never belong to another library than the one named. `PaperGateway.search(libraryIdentifier, text, nextPageUrl)` runs `SearchScraper` with `library_search_api(library)`; `searchResultDetail(libraryIdentifier, detailUrl)` runs `SearchDetailScraper.detailsForUrl` and, on the same scraper, `status` of its availabilities, so a detail comes with the availability summed up. paper's errors map as for the account calls: a library paper can't search (PAIA has no catalogue search) is `NotSupported`. Results load page by page when the fifth item from the end shows, as on iOS; a page that fails stays out of the way with a "try again" button instead of being retried over and over. A search is recorded in the history when it succeeds, as on iOS; the history (15 searches, newest first, a repeated search moves to the front) and the chosen library are in a DataStore file (`SearchStore`), on the device only (ADR 0010), where iOS keeps its history in iCloud. The material 3 search bar offers the history as suggestions and, with an empty search, the list "Recent Searches" with each search's hits and a delete button; before the first search a short hint says what will appear. The details show the cover, title and author of the list at once, then the catalogue's entries and, per location, whether the item is available, in words rather than only colour; iOS shows the availability in a sheet. Results aren't stored: the navigation key of a result holds what the list knew and the library. `btlb://search?query=...` opens the search with that text from wherever the app is, also when it is already open (the activity is `singleTask`, the link arrives in `onNewIntent`); other links and blank queries open nothing, as on iOS. The labels of the catalogue's entries are shown as paper sends them; iOS's translation of the old "data ..." labels is only needed for bookmarks of older versions (Step 7).

**Tests:** view model tests for paging (also a page that fails and is tried again, no second page at once), empty, error, library change and the library chosen; `SearchHistory` tests (order, de-duplication, limit 15, delete, suggestions) and the DataStore search store; mapper tests for pages, details and availability; the real libpaper for the status paper sums up and for libraries paper doesn't know; deep link parsing and the back stack with it; Compose UI tests with a fake gateway (accessibility checks on API 34 and later); manual searches at BERLIN (K10plus SRU), HAMBURGPUBLIC and an OPAC library.

**Done when:** the common criteria hold.

### Step 7: Bookmarks

**What people get:** loans and search results can be bookmarked from the row, the loan detail and the result detail. A "Bookmarks" destination lists them with a filter; a bookmark opens its saved details; bookmarks are deleted by swiping or from the detail, after a confirmation. Bookmarking gives a haptic.

**Implementation:** `bookmark` and `bookmark_info` tables (the fields of Core Data `EDItem` and `InfoPair` that are used: title, author, barcode, ISBN, shelf mark, image URL, library, created date, info pairs); `feature/bookmarks`; bookmark toggles in loans and search.

**As built:** database version 5 with a migration from version 4: a `bookmark` table and a `bookmark_info` table (a label and value per row, in the library's order, removed with their bookmark). Bookmarks belong to no account and no loan, since loans get new IDs with every update; they keep what was known when they were saved, and an item is bookmarked once per library: `(library_identifier, identifier)` is unique, the identifier being a loan's barcode or a search result's number, as on iOS (an item without a number is identified by its title, where iOS compares empty identifiers with each other). Besides iOS's fields a bookmark has a `source` (loan or search result, iOS's `BookmarkType`, which iOS derives from the loan link) and, unlike iOS, the author of loans and search results, so they can be found by it. The list sorts by author, then title, ignoring case, bookmarks without an author first, and filters as iOS does (every word of the filter in the title, author or shelf mark, ignoring case). Bookmarks is the third destination of the navigation bar, after Search. A bookmark opens its saved details (cover, title and author, library, what the library said, then shelf mark, barcode and ISBN where not among that); it is removed after a confirmation from the detail, by swiping its row from the end (the row stays until confirmed) or, for TalkBack, with "Delete Bookmark" as an action of the row. Loans are bookmarked from the toggle in their detail and from their row in the list of accounts (a bookmark button; TalkBack gets "Add bookmark" or "Remove bookmark" as an action of the row, which it reads as one item, and hears "Bookmarked"); search results from their detail, with the catalogue's entries if they were loaded. The toggles give a haptic (`ToggleOn`, `ToggleOff`). Search result rows have no bookmark button: a bookmark made before the details load would lack them. A bookmark made from a loan before an update is still found after it, as it is looked up by barcode.

**Tests:** repository tests with an in-memory Room database (add, once per library, toggle, remove with its information, order, keys, outliving the account); `BookmarkFilter`, drafts and order as pure unit tests; view model tests of the loan detail, the list of accounts, the search result detail, the bookmark list and its detail; Compose tests of the loan row's action, the loan and result toggles; the migration test from version 4 (instrumented). Compose tests of the bookmark screens (list, filter, swipe, detail) are in `BookmarksScreensTest`.

**Done when:** the common criteria hold.

### Step 8: Export

**What people get:** a share button on a bookmark, on the bookmark list and on a search result offers Text, Markdown and "RIS (Citavi, Zotero)", then Android's share sheet. The RIS file imports into Citavi and Zotero.

**Implementation:** Kotlin ports of `BibliographicRecord`, `BibliographicRecordMapper`, `BibliographyFormatter` and `RISWriter` in `core/model` (ADR 0016), files in the cache directory shared through a `FileProvider`, MIME `application/x-research-info-systems` for RIS, the file name cleaning of `RISDocument`.

**As built:** `BibliographicRecord`, `BibliographicRecordMapper`, `BibliographyFormatter`, `RisWriter` and `RisDocument` (file name and writing the file) are in `core/model`, ported rule by rule, with the iOS tests ported case by case. `Bookmark.toBibliographicRecord(libraryName)` and `SearchResultDetail.toBibliographicRecord(result, libraryName)` do what iOS's `Bookmark.bibliographicRecord` and `SearchResultInfoViewModel.bibliographicRecord` do (the bookmark also passes its author, ISBN and shelf mark as fallbacks, as iOS does; a search result passes its title and number). In `core/ui`, `BibliographyExporter` shares through Android's share sheet: text and Markdown as plain text (`text/plain`, as iOS shares Markdown as a plain string), RIS as a file below `cache/export` shared through a `FileProvider` (authority `<application ID>.fileprovider`, declared in the app's manifest with `export_file_paths.xml`, which makes only that folder reachable), MIME type `application/x-research-info-systems`, in a folder of its own per share so the file keeps its cleaned name; folders older than a day are removed at the next RIS share. `ExportMenu` is the share button of the top app bar with Text, Markdown and "RIS (Citavi, Zotero)" ("Imports into Citavi and Zotero" is read by TalkBack as its hint, iOS's accessibility hint). The menu is in the bookmark detail, in the bookmark list (the bookmarks the filter leaves, disabled when none) and in the search result detail, where it waits for the details, as on iOS, because the catalogue's entries are what the record is made of. iOS's RTF representation of the text share is not ported: Android's share sheet takes the plain text.

**Tests:** the iOS test cases of `RISWriterTests`, `BibliographicRecordMapperTests`, `BibliographyFormatterTests` and the file name tests, ported with the same expected output, so both apps write the same files; the share intents and the file they point at (Robolectric, with its own URI instead of the FileProvider's); Compose tests that the menu is where it should be, disabled when it should be, and offers the three formats; manual import into Zotero and Citavi.

**Done when:** the common criteria hold and a RIS file shared from the Android app was imported into Zotero.

**Milestone 2 is done when** Steps 6 to 8 are done and "How a milestone ships" holds.

## Milestone 3: Widgets and launcher shortcuts (1.2.0)

### Step 9: Home screen widgets

**What people get:** BTLB widgets for the home screen in small, medium and large sizes: the next due date and the loans due soonest, "and N more", or a hint to add or activate an account. Tapping a loan opens it in the app. Widgets update after every refresh and renewal.

**Implementation:** Jetpack Glance in a `widget` module (ADR 0017) with Glance's Material 3 theming; widget state built from Room like `WidgetState.swift`; `GlanceAppWidget.updateAll` after refresh and renewal; responsive sizes instead of iOS's families. Lock screen widgets have no phone counterpart on Android and are not ported.

**As built:** `widget` (new module) with one Glance widget, `BtlbWidget`, in `SizeMode.Responsive` with three sizes standing for iOS's families: small (about 2 by 2 cells: the days until the next due date with a short subtitle), medium (4 by 2: the days and two loans) and large (4 by 4: the days and four loans), each with "and N more" for the loans it doesn't list. `WidgetState` is plain Kotlin built from the stored accounts like `WidgetState.swift` and `WidgetSynchronisation`: no account, only inactive accounts (one asks to activate it, several to activate one), or the loans of the active accounts, the soonest due first, those without a due date last, at most 8 (iOS's `fetchLimit`); the next return is counted in days, "!" when it has passed (never a negative number) and the panda when there is no loan, as on iOS, and a screen reader gets a sentence instead ("3 days until the next return date", "No loans"). The widget reads Room each time it is drawn, through `WidgetDependencies` of the app's container, and `updateWidgetsOnChanges` (started by `BtlbApplication`) calls `updateAll` whenever that state changes: every refresh, renewal, added, activated, deactivated or deleted account writes to Room, whether it comes from a screen, a background refresh or the button of a notification, so following Room covers all of them with one rule; the day changing counts as a change while the app runs, and an hourly update period of the widget covers the time when it doesn't. Tapping a loan opens it in the app (`btlb://loan?id=...`, explicit to this app), tapping a hint or the small widget opens the accounts (`btlb://accounts`); the app reads both with the search links (`AppLink`: `SearchLink`, `LoanLink`, `AccountsLink`). The texts are iOS's widget texts in English and German; the due statuses come from `core/ui`. Lock screen widgets are not ported. Glance 1.1.1 and its testing artifact are from knowledge, not from a run (see Risks) and need checking when the step is built.

**Tests:** unit tests of the widget state (no account, inactive accounts, no loans, more loans than fit); Glance `runGlanceAppWidgetUnitTest` for each size, in English and German; that the state changes after a refresh, a renewal and deactivating an account (a real repository on an in-memory database); the links the widget opens and how the app follows them; manual check on two launchers.

**Done when:** the common criteria hold.

### Step 10: Launcher shortcuts and renewing several loans

**What people get:** long-pressing the app icon offers "Search" and "Renew items". "Renew items" opens a screen listing all renewable loans across accounts; choose some, renew them together and see the result, like the iOS "Renew items" Shortcut. A hint card in the Accounts tab mentions the shortcuts, as the Siri tip does on iOS.

**Implementation (ADR 0017):** static shortcuts in `shortcuts.xml` with deep links; `feature/loans` renew-several screen reusing Step 2's renewal. Device search, planned here at first, is Step 14, so this step doesn't wait for it.

**As built:** two static launcher shortcuts in `app/src/main/res/xml/shortcuts.xml`, declared on `MainActivity` in the manifest: "Search" (`btlb://search`) and "Renew Items" (`btlb://renew`, iOS's "renew shortcut title"), each starting `MainActivity` explicitly with a `VIEW` intent, with their own icons (the app icon's blue with a white Material glyph) and labels in English and German. The app reads them with the other links (`AppLink`): `btlb://search` without a query, which iOS ignores, now opens the Search tab ready for a new search (a blank query too), and `btlb://renew` opens the new "Renew Items" screen on top of the accounts; the manifest also lets `btlb://renew` be opened from outside, as for testing with `adb`. `RenewSeveralViewModel` and `RenewSeveralScreen` are in `feature/loans` (`renew/`): the renewable loans of all active accounts, the soonest due first, each with its account and due status and a checkbox (the whole row toggles, for TalkBack too), "Select all"/"Deselect all" in the top bar, and a button that says how many it renews. The renewal is `AccountRepository.renew` of Step 2, run for all chosen loans at the same time, one coroutine each, as iOS's intent runs a task group; one failing doesn't stop the others. As in the Shortcut, renewing without a choice renews nothing and says "No item was selected for renewal" with its hint, nothing renewable says "No renewable items" with its hint, and the result says whether all, only some, or none of the chosen loans were renewed (iOS's texts), followed by the new due date of each renewed loan and, unlike iOS, the reason for each loan that wasn't, in the words of Step 2's renewal failures. Successful renewals count towards the rating prompt (iOS counts them for the Shortcut too); the prompt itself is still asked for in the loan detail. "Renew more items" starts again with what can still be renewed. The hint card in the Accounts tab (the counterpart of iOS's Siri tip) says that pressing and holding the app icon offers the shortcuts and has "Renew Items" and "Got it" buttons; it shows above the first account, not while there is none, and dismissing it holds until the app is closed (not stored: no new setting or store for a tip). iOS's About "Shortcuts" link has no counterpart beyond this card. Not ported, as ADR 0017 says: Siri phrases and their spoken results, and App Actions.

**Tests:** renew-several view model (all succeed, some fail, none chosen, nothing renewable, choosing and unchoosing, loans that are gone, progress, counting for the rating prompt, renewing more); the shortcuts file read the way a launcher reads it (the manifest hands it over, its intents resolve to `MainActivity` and open the Search tab and `Renew Items`, labels in both languages) and the links they start; Compose tests of the hint card (shown, opens `Renew Items`, dismissed, not shown without accounts); manual check of the shortcuts on two launchers.

**Done when:** the common criteria hold.

**Milestone 3 is done when** Steps 9 and 10 are done and "How a milestone ships" holds.

## Milestone 4: AI recommender and push refresh (1.3.0)

Both steps need server work in q231950/neoneon, outside this repository and outside paper: Play Integrity verification for Step 11 and FCM sending for Step 12. Neither step can be done before its server part is in production. If neoneon isn't ready when Milestone 5 is, Milestone 5 ships first.

### Step 11: AI recommender

**What people get:** the same recommender as on iOS. Switched on in Settings, it lets people choose up to 10 bookmarks and suggests up to three books; an info screen explains it and offers to send feedback by mail.

**Implementation:**
- paper: a client for neoneon.dev's recommender API (`/btlb/recommender/challenge`, `/keys`, `/recommendations`, canonical payload as in `Packages/Bookmarks/.../Neoneon/RecommenderAPI.swift`), with attestation through a uniffi callback interface that each platform implements. The iOS app keeps its Swift client until it chooses to switch, so iOS is unaffected; the bump is still checked on a Mac (ADR 0005, 0016).
- Android: Play Integrity standard requests as the attestation; settings toggle; selection, results and info screens in `feature/bookmarks`; mail via `ACTION_SENDTO`.
- neoneon (q231950/neoneon): verifies Play Integrity tokens for Android requests the way it verifies App Attest for iOS. This step depends on that server work.
- Data safety form: bookmark titles are sent to neoneon when the recommender is used (ADR 0015).

**Tests:** paper tests for the canonical payload against the shared fixture in neoneon's `docs/btlb-recommender-api.md`; Kotlin tests with a fake attestation and fake gateway; manual test against neoneon with a Play-installed build (Integrity verdicts need Play distribution, the internal track is enough).

**Done when:** the common criteria hold and neoneon accepts Android requests in production.

### Step 12: Push refresh through neoneon

**What people get:** like on iOS, BTLB's server can ask the app to update accounts, so loans are fresher than the twice-daily background refresh alone makes them. Nothing changes in the app's screens; the background refresh of Step 5 keeps running.

**Implementation (ADR 0009, 0016):**
- paper: a client that registers a push token with neoneon, with the platform (`apns`, `fcm`) as a parameter, matching what `PushNotificationManager.swift` sends today. The iOS app may keep its Swift code; the bump is checked on a Mac.
- Android: Firebase Cloud Messaging only (no Analytics, no Crashlytics); a `FirebaseMessagingService` whose `onNewToken` registers the token through paper and whose `onMessageReceived` enqueues the refresh work for `refresh` data messages; the Firebase configuration for the app ID `dev.neoneon.btlb`.
- neoneon (q231950/neoneon): stores FCM tokens next to APNs tokens and sends the same `refresh` pushes through FCM. This step depends on that server work.
- Data safety form: the FCM token is sent to neoneon (ADR 0015).

**Tests:** paper tests of the registration request; Kotlin tests that a new token is registered (and retried after a failure) and that a `refresh` message enqueues the work once; manual test with a push sent from neoneon to a Play-installed build on a device with Google Play services, and a check that a device without them still refreshes through WorkManager.

**Done when:** the common criteria hold and a push from neoneon in production triggered a refresh on a device.

**Milestone 4 is done when** Steps 11 and 12 are done and "How a milestone ships" holds.

## Milestone 5: Large screens, device search, four more languages (1.4.0)

### Step 13: Large screens, app icon and debug info

**What people get:** on tablets and foldables, lists and details sit side by side. Settings gain the alternate app icon and a debug info screen with background refresh counts.

**Implementation:** Material 3 adaptive list-detail layouts for accounts, search and bookmarks, and a navigation rail on wide screens; `activity-alias` with the alternative icon, switched by `PackageManager.setComponentEnabledSetting`; refresh counters (periodic work and, from Step 12, pushes) in DataStore.

**Tests:** Compose tests at compact, medium and expanded widths; icon switch instrumented test; screenshot tests if introduced earlier.

**Done when:** the common criteria hold.

### Step 14: Device search

**What people get:** loans can be found in the device search, where the launcher supports it, and open their details, like Spotlight on iOS.

**Implementation (ADR 0017):** AppSearch platform storage indexing loans after each refresh and renewal, deleting entries when loans go and the whole index when accounts are removed; opening a result deep-links to the loan detail. AppSearch platform storage needs API 31: following ADR 0011, minSdk is raised to 31 with this step rather than leaving older devices without it, after a look at Play Console's share of Android 9 to 11 installs and confirmation by the person.

**Tests:** indexer unit test with a fake session (add, update, remove loans, remove account); deep link from a search result; manual check on a Pixel launcher.

**Done when:** the common criteria hold and a loan was found in the device search on a real device.

### Step 15: Spanish, French, Turkish and Ukrainian, and the parity check

**What people get:** BTLB in all six languages of the iOS app. Everything has been checked once more with TalkBack, Switch Access, Voice Access and the largest font.

**Implementation:** import Spanish, French, Turkish and Ukrainian from the iOS catalogues with the `android/tools/` script and translate the Android-only texts (ADR 0012); `locales_config.xml`, store listing, screenshots and release notes in the four languages; an accessibility pass following the checklist of `Documentation/Accessibility-plan.md`, translated to Android; walk the feature inventory and mark every row of the coverage table done or not ported (rows of Milestone 4 are marked as waiting for neoneon if that milestone hasn't shipped yet).

**Tests:** a lint or unit check that every string resource exists in all six languages; plurals checked for Turkish and Ukrainian; a manual run through every screen in each new language, at the largest font, looking for truncated text; the manual accessibility checklist.

**Done when:** the common criteria hold and every row of the coverage table is done or explained.

**Milestone 5 is done when** Steps 13 to 15 are done and "How a milestone ships" holds.

## Changes to paper, by step

| Step | paper change | Effect on iOS |
|---|---|---|
| 0 | `cdylib`; TLS per target; `openai-recommender` feature; `uniffi.toml`; `library_search_api`; `make android` (paper#25); Apple deployment targets for `make apple` (paper#26) | None intended; confirmed with `make apple`, an Xcode build and the iOS tests on a Mac |
| 11 | neoneon recommender client with an attestation callback | None until iOS adopts it; build and tests checked on a Mac |
| 12 | neoneon push token registration client (`apns`, `fcm`) | None until iOS adopts it; build and tests checked on a Mac |
| any | Fixes found while porting (for example error cases Android shows differently) go to paper, never into Kotlin | The shared submodule pointer moves for both apps; both must build and pass their tests (ADR 0005) |

## Work outside this repository

- **q231950/paper:** the changes in the table above, each as its own pull request before the submodule bump.
- **q231950/neoneon:** Play Integrity verification for recommender requests from Android (Step 11) and FCM sending plus FCM token registration (Step 12). Milestone 4 waits for both.
- **Play Console:** developer account, closed test with at least 12 testers for 14 days, production access (Step 1, Milestone 1).

## Settled questions

The open questions of the first draft and the person's answers, numbered as in the pull request:

1. **Application ID:** `dev.neoneon.btlb` (ADR 0003).
2. **Play Console account:** the person's personal developer account, reused if Google hasn't closed it for inactivity, otherwise a new one; the closed test with 12 testers for 14 days is planned before the first production release (ADR 0015, Step 1, Milestone 1).
3. **minSdk:** 28 to start; raised when a newer API gives a better experience, instead of a degraded fallback (ADR 0011, Step 14).
4. **How far each step goes:** steps go to internal and closed testing; each milestone is a production release with a staged rollout ("Milestones", ADR 0015).
5. **Shared submodule:** iOS and Android always build paper from the same pointer; no Android pin, no published AAR; every bump keeps both apps building and passing tests (ADR 0005).
6. **Push:** neoneon learns FCM alongside APNs, Android registers its FCM token with neoneon, WorkManager stays for the local refresh (ADR 0009, Step 12).
7. **Refresh interval:** every 12 hours, one run aimed at the early morning (ADR 0009, Step 5).
8. **Recommender:** neoneon verifies Play Integrity for Android as it verifies App Attest for iOS; Step 11 depends on it (ADR 0016, 0017).
9. **Device search:** built, as its own step, Step 14, split out of Step 10 (ADR 0017).
10. **Languages:** English and German first; Spanish, French, Turkish and Ukrainian in Step 15 (ADR 0012).
11. **Look:** standard Material 3, following Android's conventions, not the iOS look (ADR 0002).
12. **Search history and backup:** no sync and no backup of anything; `android:allowBackup="false"`; after a new phone or reinstall, people add their accounts again (ADR 0010).
13. **Demo account:** on Android too, rewritten in Kotlin in the app, not in paper (ADR 0016).

## Risks

- **TLS and library servers.** With rustls and its bundled roots, servers with incomplete certificate chains fail on Android although they work on iOS. Step 1's smoke test should sign in at least once per library system; a library that fails needs a paper fix.
- **Build time.** Every Android build compiles Rust for three ABIs. Gradle caching, paper's `target/` kept between local builds, and a host-only debug option help.
- **uniffi version.** Kotlin and Swift bindings come from the same uniffi 0.29.4; upgrading uniffi means regenerating both and testing both apps.
- **Shared paper pointer.** Every paper bump needs both apps green, and the iOS check needs a Mac; an Android step can wait on it, and an iOS change can wait on a local Android build and test run.
- **Background limits.** Android may delay or skip periodic work (Doze, app standby buckets, vendor battery savers). The morning refresh and reminders at the preferred hour may arrive late on some devices.
- **Device-to-device transfer.** `android:allowBackup="false"` is documented not to stop device-to-device transfer for apps targeting Android 12 or later. If Step 1's check shows data being copied, keeping all data on the device needs a `dataExtractionRules` file excluding everything from device transfer, which goes back to the person (ADR 0010).
- **Server dependencies.** Milestone 4 depends on neoneon gaining Play Integrity and FCM support, which this plan can't do.
- **Raising minSdk.** Device search makes minSdk 31 the default (ADR 0011), which drops Android 9 to 11 devices from later updates.
- **No backup.** People who change phones lose bookmarks and settings and must add their accounts again; the store listing and About text should say so plainly.
- **Nothing was built.** All tool and API details (cargo-ndk options, Glance, AppSearch, FCM, Play Integrity, Play policies) are from knowledge, not from a run on this machine, and need checking in the step that uses them.
