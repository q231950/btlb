# Plan: BTLB for Android

Status: plan only, nothing implemented. There is no Android SDK, NDK, JDK or Rust toolchain on the planning machine, so nothing here was built or run. The iOS feature inventory comes from reading the code on `main` (`4024fc4`), the paper facts from q231950/paper `main` (`78840d8`, the commit the `Packages/shared/paper` submodule points at). Decisions are recorded as ADRs in [`adr/`](adr/), all with status Proposed. Points that need the person's input are collected under "Open questions".

## Summary

The Android app is a native Kotlin and Jetpack Compose app in `android/` of this repository. It talks to libraries only through paper, the Rust library the iOS app already uses, via Kotlin bindings that uniffi generates and a `libpaper.so` built for the Android ABIs from the existing `Packages/shared/paper` submodule (ADR 0005, 0006). Nothing in the iOS app is moved or changed by this plan.

The port is cut into 13 increments (Step 0 to Step 12). Step 0 changes only paper, so that it builds for Android; it ships nothing to users. Every later step is a release on Google Play: it builds, is tested, has no half-finished screens or buttons that lead nowhere, and is useful on its own. Step 1 is the person's example: a single screen to sign in, which then shows that one account and its loans. When Step 12 is done, every feature of the iOS app listed in the inventory below is on Android, or is listed there as deliberately not ported with a reason.

## Where things are

iOS (read only for this plan):
- App target at the root: `BTLBApp.swift`, `BTLBAppViewModel.swift`, `AppDelegate.swift`, and `PaperMapper.swift`, `Classes/RenewUseCase.swift`, `Classes/ValidateAccountUseCase.swift`, the only files that call paper.
- Swift packages in `Packages/`: `Accounts`, `Loans`, `Charges`, `Search`, `Bookmarks`, `BTLBSettings`, `More`, `Libraries`, `LibraryCore` (models, notification rules, RIS and bibliography export, demo account), `LibraryUI`, `Persistence` (Core Data), `Utilities` (credentials, notifications, widget state, background refresh, push), `BTLBIntents`, `Localization`.
- Extensions: `BTLBWidget/` (WidgetKit), `Intents/` (App Intents and App Shortcuts), `BTLBNotificationService/` (its only method is commented out).
- paper: `Packages/shared/paper` (git submodule of q231950/paper). Xcode Cloud builds it in `ci_scripts/ci_post_clone.sh` with `make prepare-apple` and `make apple-release`.

paper (q231950/paper):
- Crate `paper/` with uniffi 0.29.4 proc-macro exports (`paper/include/paper.udl` only declares the `Paper` namespace). Exported objects: `LibraryScraper` (`fetch_account`), `Authenticator` (`verify_credentials`), `RenewalService` (`renew`), `SearchScraper` (`search`), `SearchDetailScraper` (`details_for_url`, `status`), `LibraryList` (`libraries`, `library_for_identifier`), `Recommender` (an OpenAI-compatible client the iOS app does not use). Records: `Account`, `Loans`, `Loan`, `Balance`, `Charge`, `Notification`, `Library`, `API`, `Configuration`, `SearchResultList`, `SearchResultDetail`, `ItemAvailability`, and the error `PaperError`.
- `LibraryList` holds 28 libraries (27 enabled for login, 27 for search). Library systems: `HamburgPublic` (Bücherhallen scraping), `Opc4v2_13Vzg6` (LBS OPAC scraping), `Paia` (GBV PAIA JSON), `VuFind` and `K10plusSru` (search only).
- `Makefile`: `prepare-apple`, `prepare-android` (adds the four Android Rust targets and `x86_64-unknown-linux-gnu`), `paper/Makefile`: `apple`, `apple-release` (via cargo-swift). There is no Android build target yet.
- `paper/Cargo.toml`: `crate-type = ["staticlib", "lib"]` (no `cdylib`, which Android needs), `reqwest` 0.11 with default features (native-tls, which is OpenSSL on Android), `async-openai` (pulls `reqwest` 0.13 with `rustls-platform-verifier`).
- CI: `.github/workflows` runs `cargo build` and `cargo test` on Ubuntu.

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
| 3 | Demo account | `LibraryCore/DemoAccount` | Kotlin port in `core/data` (ADR 0016) | 1 |
| 4 | Accounts overview, several accounts | Core Data, `Accounts` package | Room, `feature/accounts` | 1 (one), 4 (several) |
| 5 | Edit account, avatars, activate, delete | `EditAccount`, `Avatars` | Compose screens | 4 |
| 6 | Loans list, due status | `Loans` package | `feature/loans` | 1 |
| 6 | Loan detail | `LoanDetailView` | Compose detail screen | 2 |
| 7 | Renewal | paper `RenewalService` | paper `RenewalService` | 2 |
| 8 | Charges | `Charges` package | Compose section | 3 |
| 9 | Launch refresh after 12 h | `AppRefreshingView` | Same rule at app start | 4 |
| 10 | Background refresh | `BGAppRefreshTask` | WorkManager periodic work (ADR 0009) | 5 |
| 10 | Silent push refresh | APNs + push server | Not ported at first: WorkManager covers it; FCM only if the push server is extended (open question 6) | 5 / later |
| 11 | Due-date reminders and actions | `UNUserNotificationCenter`, categories | `NotificationManagerCompat`, channels, actions handled by a receiver and WorkManager | 5 |
| 12 | Catalogue search, detail, availability | `Search` package, paper scrapers | `feature/search`, same paper calls | 6 |
| 13 | Search history, synced | `NSUbiquitousKeyValueStore` | DataStore, restored by Auto Backup; no live sync (ADR 0010) | 6 |
| 14 | Bookmarks | Core Data `EDItem`, `Bookmarks` | Room, `feature/bookmarks` | 7 |
| 15 | Export Text, Markdown, RIS | `ShareLink`, `Transferable` | `ACTION_SEND` with `FileProvider` | 8 |
| 16 | AI recommender | neoneon.dev, App Attest | paper client for neoneon.dev, Play Integrity (needs paper and server changes) | 11 |
| 17 | Widgets | WidgetKit, App Group | Jetpack Glance widgets (no lock screen widgets on Android phones) | 9 |
| 18 | Renew via Siri / Shortcuts | App Intents, App Shortcuts | Launcher app shortcuts, a "Renew items" screen, widget and notification actions (ADR 0017) | 10 |
| 18 | Search via Siri / Shortcuts | `PerformSearchIntent`, `SearchIntent` | Launcher shortcut "Search", `btlb://search` deep link | 10 |
| 18 | Siri tip, Shortcuts link | `SiriTipView`, `ShortcutsLink` | Hint card for the launcher shortcuts | 10 |
| 19 | Spotlight | Core Spotlight | AppSearch indexing where the device supports it (open question 9) | 10 |
| 20 | `btlb://search` | `onOpenURL` | Intent filter for `btlb://search` | 6 |
| 21 | More tab | `More` package | Bottom navigation "More" | 5 |
| 22 | Settings: notifications | `SettingsSectionView` | Settings screen | 5 |
| 22 | Settings: AI recommender | same | Settings screen | 11 |
| 22 | Settings: alternate app icon | `setAlternateIconName` | `activity-alias` switch | 12 |
| 22 | Settings: debug info | `DebugCenter` | Debug info screen | 12 |
| 23 | About | `AboutSectionView` | About screen | 5 |
| 24 | Open Source | `OpenSourceSectionView` | Open Source screen with licences | 5 |
| 25 | App review prompt | `requestReview`, App Store link | Play In-App Review API, Play Store link | 5 |
| 26 | Accessibility | VoiceOver, Dynamic Type, ... | TalkBack, font scale, Switch Access, Voice Access, in every step; verification in 12 | 1 to 12 |
| 27 | Localisation (6 languages) | String catalogues | `strings.xml` in the same 6 languages, every step (ADR 0012) | 1 to 12 |
| 28 | Credentials in keychain | Keychain | Android Keystore + Tink (ADR 0008) | 1 |
| 28 | Haptics | `FeedbackController` | Compose `HapticFeedback` | 2, 7 |
| — | Large screens (iPad) | SwiftUI adapts | Material 3 adaptive list-detail | 12 |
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
- [0009 Background refresh and notifications with WorkManager](adr/0009-background-refresh-and-notifications-workmanager.md)
- [0010 No CloudKit replacement: local data and Auto Backup](adr/0010-no-cloudkit-replacement-local-data-and-auto-backup.md)
- [0011 minSdk 28, target the latest SDK Play requires](adr/0011-min-sdk-and-target-sdk.md)
- [0012 Localisation in six languages](adr/0012-localisation-six-languages.md)
- [0013 Testing strategy](adr/0013-testing-strategy.md)
- [0014 CI on GitHub Actions](adr/0014-ci-github-actions.md)
- [0015 Distribution through Google Play, one release per step](adr/0015-distribution-play-one-release-per-step.md)
- [0016 What lives in paper and what in the app](adr/0016-what-lives-in-paper-and-what-in-the-app.md)
- [0017 Android counterparts of iOS system integrations](adr/0017-android-counterparts-of-ios-system-integrations.md)

## How every step ships

Each step below starts with what people get, then how it is built, how it is tested and when it is done. On top of its own criteria, every step from Step 1 on ships only when:

- CI is green: Gradle build of `debug` and `release`, unit tests, Robolectric and Compose UI tests, Android Lint without new warnings, instrumented tests on an emulator at minSdk and at the latest API (ADR 0013, 0014).
- The paper bindings smoke test passes on the JVM and on the emulator (the `.so` loads, `LibraryList().libraries()` returns the libraries).
- Every new string exists in all six languages (ADR 0012).
- New screens were checked with TalkBack, at font scale 200 % and in dark theme, and the Compose accessibility checks in the UI tests pass.
- There is no screen, button or setting that leads nowhere or says "coming soon".
- A real device was used for a manual smoke test with the demo account and, where the step touches libraries, a real account (at least one PAIA library and Bücherhallen Hamburg, if a person with such an account can test).
- `versionCode` is raised, `versionName` set, release notes written in the six languages, the release bundle is signed (Play App Signing) and uploaded to the internal testing track, then promoted as agreed (ADR 0015, open question 4).
- Database changes come with a Room migration and a migration test from the previous release (ADR 0007).
- The Data safety form in Play Console is updated if the step changes what data the app handles.
- The Status column of this plan's step list is updated.

## Steps

| Step | Ships | Status |
|---|---|---|
| 0 | paper builds for Android (no app release) | not started |
| 1 | Sign in and see your loans | not started |
| 2 | Loan details and renewal | not started |
| 3 | Charges | not started |
| 4 | Several accounts | not started |
| 5 | Reminders, background refresh and the More tab | not started |
| 6 | Catalogue search | not started |
| 7 | Bookmarks | not started |
| 8 | Export | not started |
| 9 | Home screen widgets | not started |
| 10 | Shortcuts and device search | not started |
| 11 | AI recommender | not started |
| 12 | Large screens, app icon, debug info and the parity check | not started |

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
- New CI job in paper: install the NDK, `make prepare-android`, `make android-release`, check that the three `.so` files exist and are 16 KB aligned (`llvm-readelf -l`), and that the Kotlin file was generated.
- A small JVM test (Gradle project under `paper/kotlin-smoke-test/` or a script with `kotlinc`) that loads the host library through JNA and calls `LibraryList().libraries()`.
- iOS: `make apple` and an Xcode build of BTLB on a Mac, to confirm nothing changed for iOS (the person or the iOS agent, not possible on Linux).

**Done when:** the paper PR is merged with CI green, `make apple` and the iOS build were confirmed on a Mac, and the README explains the Android build.

### Step 1: Sign in and see your loans

**What people get:** the first BTLB for Android. On first launch a single screen asks for a library, username and password. After signing in, the same screen shows that account: name, library, and its loans with title, author, due date and due status ("Due in 3 days", "Overdue by 2 days"), soonest first. Pull down to update. A menu offers "Sign out", which removes the account and its password from the device. Wrong credentials, a library that is down, or no network show a clear message. Signing in with `demo`/`demo` shows a demo account, so anyone, including Play's reviewers, can try the app.

**Implementation:**
- Gradle project in `android/` (ADR 0003): `app`, `core/model`, `core/paper`, `core/data`, `core/ui`, `core/testing`, `feature/accounts`, `feature/loans`; version catalogue `gradle/libs.versions.toml`; package `dev.neoneon.btlb` (open question 1).
- `core/paper`: Gradle task that runs `make android` (or `android-release` for release builds) in `../Packages/shared/paper` and adds the generated Kotlin and `jniLibs` as generated sources (ADR 0005). JNA and kotlinx-coroutines dependencies. A `PaperGateway` interface with `signIn`, `fetchAccount`, `libraries`, and its implementation that maps paper records to `core/model` types and `PaperException` to app errors (the mapping that `PaperMapper.swift` does on iOS). paper objects are closed after use.
- `core/model`: `Library`, `Account`, `Loan`, `DueStatus` (port of `DueStatus.swift` with its tests), due date parsing of paper's `dd.MM.yyyy` strings.
- `core/data`: Room database with `account` and `loan` tables (ADR 0007), `AccountRepository` (sign in, refresh, sign out), credential store on Keystore and Tink (ADR 0008), `DemoAccount` (port of `LibraryCore/DemoAccount.swift`, ADR 0016).
- `feature/accounts`: sign-in form (library picker with the libraries enabled for login, username, password with show/hide, sign-in button with progress), account screen with loans. `feature/loans`: loan row.
- `app`: `MainActivity`, theme (light and dark, dynamic colour off so BTLB keeps its colours, open question 11), app icon from `app-icon/`, Auto Backup rules that exclude the credential store (ADR 0010).
- Strings for these screens in six languages, taken from the iOS catalogues where the same text exists (ADR 0012).
- CI workflow `.github/workflows/android.yml` (ADR 0014). This is the one file outside `android/` that the port adds; it is not iOS code.
- Play Console: app created, internal testing track, Play App Signing, store listing draft, privacy policy URL, Data safety form ("no data collected": credentials stay on the device and are sent only to the library), demo credentials in the App access section.

**Tests:**
- Unit: `DueStatus` (all cases, like the iOS tests), date parsing, error mapping, `DemoAccount`, `AccountRepository` with a fake `PaperGateway` and an in-memory Room database, credential store round trip (Robolectric).
- Paper integration: JVM test against the host `libpaper` for `LibraryList` and the error mapping of a failed sign-in with empty credentials (`CredentialsBadInput`, no network needed).
- Compose UI tests with a fake gateway: sign in succeeds, wrong password, library down, no network, sign out, pull to refresh; accessibility checks on.
- Instrumented smoke test on the emulator: the app starts, the demo account signs in and shows loans, the `.so` loads on x86_64.

**Done when:** the common criteria above hold, a real account at a PAIA library and one at Bücherhallen Hamburg were signed in on a real device, the app was promoted beyond internal testing as agreed, and Play review accepted the release.

### Step 2: Loan details and renewal

**What people get:** tapping a loan opens its details: cover image, title, author, due date with due status, number of renewals, whether it is reserved by someone else, volume, barcode, shelf mark and the extra information the library provides. A "Renew" button renews the loan after a confirmation; it shows progress, then the new due date or why the renewal failed, with a haptic and a TalkBack announcement. Loans that can't be renewed say so instead of offering the button.

**Implementation:**
- `PaperGateway.renew(loan, account)` through paper's `RenewalService.renew(item_number, renewal_token, configuration)`; the PAIA item URI and OPAC tokens travel in `renewal_token` as on iOS (`Classes/RenewUseCase.swift`).
- `loan` table gains the detail fields; the repository updates the loan with the renewed due date, count and renewability. Demo loans renew without change, as on iOS.
- Loan detail screen in `feature/loans`, cover via Coil. Renewal state machine in the view model (idle, confirming, renewing, renewed, failed).

**Tests:** view model tests for every renewal outcome and paper error; repository test that a renewal updates only that loan; Compose UI test of confirm, cancel, success, failure; demo renewal; manual renewal of a real loan on a device (only where a tester is happy to renew one).

**Done when:** the common criteria hold and a real renewal was seen to work on at least one library system.

### Step 3: Charges

**What people get:** the account screen shows the balance and every charge (reason, item, date, amount) when the library reports fees, and nothing extra when there are none.

**Implementation:** `charge` table and balance on the account, filled from paper's `Account.balance`; currency formatting per locale like `String+CurrencyConversion.swift`; section in `feature/accounts` (port of `AccountChargesRows`).

**Tests:** mapping and formatting unit tests (German and English amounts, `"1.00 EUR"` from PAIA, `"1,50 €"`), Compose test with and without charges, demo account shows its charge.

**Done when:** the common criteria hold.

### Step 4: Several accounts

**What people get:** more than one library account. An "Add account" button opens the sign-in flow again; new accounts get an animal avatar and name, which can be changed. The Accounts screen lists all active accounts with their loans and charges, each under a header with avatar, name, library and number of loans. An account can be edited (name, avatar, credentials, library), deactivated (kept but not updated or shown), activated again, or deleted after a confirmation. Pull to refresh updates all active accounts at once and says how it went; failures per account are listed. When the last update is older than 12 hours, the app updates all accounts at launch.

**Implementation:** account list, edit screen and avatar picker in `feature/accounts` (13 avatar images exported from `Packages/LibraryUI/.../Media.xcassets`); parallel refresh with structured concurrency, one failure doesn't cancel the others; last manual and automatic update dates in DataStore; Step 1's single-account screen becomes the list (sign out becomes "delete account" in the edit screen).

**Tests:** repository tests for add, edit, (de)activate, delete (password removed too), parallel refresh with mixed results; launch refresh rule (older or younger than 12 hours, no active accounts); Compose tests of the list, edit and delete flows; migration test from Step 1's database version.

**Done when:** the common criteria hold, and an install of Step 3 upgraded to Step 4 kept its account.

### Step 5: Reminders, background refresh and the More tab

**What people get:** BTLB keeps accounts up to date in the background and reminds people before loans are due: on each of the last N days before the due date (N from 2 to 7, 3 by default), on the due date, and every day once overdue, at 6 in the morning like on iOS. Reminders for renewable loans have a "Renew" action, the due-date one also "Refresh accounts"; renewing from a notification confirms success or failure with another notification. A notification tells when a background update found changes. A bottom bar appears with "Accounts" and "More". More holds Settings (notifications on or off with a link to system settings when Android blocks them, reminder days, "accounts updated" notifications, last automatic and manual update), About (the iOS texts, supported libraries, privacy policy, "Rate BTLB"), and Open Source (licence, GitHub link, third-party licences). After a few renewals the app asks once for a Play rating, at most every 8 months.

**Implementation (ADR 0009):**
- `RefreshAccountsWorker`: unique periodic work (every 6 hours, needs network, open question 7), updates all active accounts through the repository, then reschedules reminders. Ports the rules of `NotificationSynchronisation.swift` and `NotificationType` into a pure `ReminderPlanner` (input: loans, settings, now; output: notifications to post).
- `ReminderWorker`: one daily unique work at the preferred hour that posts what `ReminderPlanner` says is due today; no exact alarms.
- Notification channels (reminders, renewals, account updates), `POST_NOTIFICATIONS` request on Android 13+ when reminders are switched on, actions handled by a `BroadcastReceiver` that enqueues expedited work for renew and refresh.
- The loan detail says when the next reminder for the loan is due, like `ExpirationNotificationView` on iOS.
- `feature/more`: Settings, About, Open Source (OSS licences plugin or a generated list); bottom navigation in `app`; Play In-App Review.

**Tests:** `ReminderPlanner` unit tests ported from `NotificationSchedulerTests.swift` and extended (thresholds 2 and 7, due today before and after the preferred hour, overdue, not renewable, notifications off); worker tests with `WorkManagerTestInitHelper`; receiver test for each action; settings view model tests; manual test on a device with Doze (`adb shell dumpsys deviceidle force-idle`) and with notifications denied.

**Done when:** the common criteria hold and a device left alone overnight refreshed and reminded as expected.

### Step 6: Catalogue search

**What people get:** a "Search" tab. Search starts in the Staatsbibliothek zu Berlin; a library button switches to any library that supports search. Results load page by page while scrolling; a result opens its details with cover, all catalogue data and availability per location. The last 15 searches are offered as suggestions and can be deleted. `btlb://search?query=...` links open the search with that text. When a library can't search or something goes wrong, the screen says so.

**Implementation:** `feature/search`; `PaperGateway.search(text, nextPageUrl, library)` and `details(url, library)` through `SearchScraper` and `SearchDetailScraper` with `library_search_api(library)` (Step 0); availability status through `SearchDetailScraper.status`; search history and chosen library in DataStore (included in Auto Backup, ADR 0010); deep link intent filter.

**Tests:** view model tests for paging, empty, error, library change; history tests (order, de-duplication, limit 15, delete); deep link test; Compose UI tests with a fake gateway; manual searches at BERLIN (K10plus SRU), HAMBURGPUBLIC and an OPAC library.

**Done when:** the common criteria hold.

### Step 7: Bookmarks

**What people get:** loans and search results can be bookmarked from the row, the loan detail and the result detail. A "Bookmarks" tab lists them with a filter; a bookmark opens its saved details; bookmarks are deleted by swiping or from the detail, after a confirmation. Bookmarking gives a haptic.

**Implementation:** `bookmark` and `bookmark_info` tables (the fields of Core Data `EDItem` and `InfoPair` that are used: title, author, barcode, ISBN, shelf mark, image URL, library, created date, info pairs); `feature/bookmarks`; bookmark toggles in loans and search.

**Tests:** repository tests (add, remove, toggle from loan and result, filter), Compose tests of list, filter, swipe delete, detail delete, migration test.

**Done when:** the common criteria hold.

### Step 8: Export

**What people get:** a share button on a bookmark, on the bookmark list and on a search result offers Text, Markdown and "RIS (Citavi, Zotero)", then Android's share sheet. The RIS file imports into Citavi and Zotero.

**Implementation:** Kotlin ports of `BibliographicRecord`, `BibliographicRecordMapper`, `BibliographyFormatter` and `RISWriter` in `core/model` (ADR 0016), files in the cache directory shared through a `FileProvider`, MIME `application/x-research-info-systems` for RIS, the file name cleaning of `RISDocument`.

**Tests:** the iOS test cases of `RISWriterTests`, `BibliographicRecordMapperTests`, `BibliographyFormatterTests` and the file name tests, ported with the same expected output, so both apps write the same files; manual import into Zotero and Citavi.

**Done when:** the common criteria hold and a RIS file shared from the Android app was imported into Zotero.

### Step 9: Home screen widgets

**What people get:** BTLB widgets for the home screen in small, medium and large sizes: the next due date and the loans due soonest, "and N more", or a hint to add or activate an account. Tapping a loan opens it in the app. Widgets update after every refresh and renewal.

**Implementation:** Jetpack Glance in a `widget` module (ADR 0017); widget state built from Room like `WidgetState.swift`; `GlanceAppWidget.updateAll` after refresh and renewal; responsive sizes instead of iOS's families. Lock screen widgets have no phone counterpart on Android and are not ported.

**Tests:** unit tests of the widget state (no account, inactive accounts, no loans, more loans than fit); Glance `runGlanceAppWidgetUnitTest` for each size; manual check on two launchers.

**Done when:** the common criteria hold.

### Step 10: Shortcuts and device search

**What people get:** long-pressing the app icon offers "Search" and "Renew items". "Renew items" opens a screen listing all renewable loans across accounts; choose some, renew them together and see the result, like the iOS "Renew items" Shortcut. A hint card in the Accounts tab mentions the shortcuts, as the Siri tip does on iOS. Where the device supports it, loans can be found in the device search and open their details.

**Implementation (ADR 0017):** static shortcuts in `shortcuts.xml` with deep links; `feature/loans` renew-several screen reusing Step 2's renewal; AppSearch platform storage indexing loans after refresh (open question 9), deleting the index when accounts are removed.

**Tests:** renew-several view model (all succeed, some fail, none chosen, nothing renewable); shortcut intents resolve; AppSearch indexer unit test with a fake session.

**Done when:** the common criteria hold.

### Step 11: AI recommender

**What people get:** the same recommender as on iOS. Switched on in Settings, it lets people choose up to 10 bookmarks and suggests up to three books; an info screen explains it and offers to send feedback by mail.

**Implementation:**
- paper: a client for neoneon.dev's recommender API (`/btlb/recommender/challenge`, `/keys`, `/recommendations`, canonical payload as in `Packages/Bookmarks/.../Neoneon/RecommenderAPI.swift`), with attestation through a uniffi callback interface that each platform implements. The iOS app keeps its Swift client until it chooses to switch, so iOS is unaffected (ADR 0016).
- Android: Play Integrity standard requests as the attestation; settings toggle; selection, results and info screens in `feature/bookmarks`; mail via `ACTION_SENDTO`.
- neoneon (q231950/neoneon, outside both repositories): verify Play Integrity tokens next to App Attest. This plan can't do it; it blocks the step (open question 8).

**Tests:** paper tests for the canonical payload against the shared fixture in neoneon's `docs/btlb-recommender-api.md`; Kotlin tests with a fake attestation and fake gateway; manual test against neoneon with a Play-installed build (Integrity verdicts need Play distribution).

**Done when:** the common criteria hold and the server accepts Android requests in production.

### Step 12: Large screens, app icon, debug info and the parity check

**What people get:** on tablets and foldables, lists and details sit side by side. Settings gain the alternate app icon and a debug info screen with background refresh counts. Everything has been checked once more with TalkBack, Switch Access, Voice Access and the largest font.

**Implementation:** Material 3 adaptive list-detail layouts for accounts, search and bookmarks; `activity-alias` with the alternative icon, switched by `PackageManager.setComponentEnabledSetting`; refresh counters in DataStore; an accessibility pass following the checklist of `Documentation/Accessibility-plan.md`, translated to Android; walk the feature inventory and mark every row of the coverage table done or not ported.

**Tests:** Compose tests at compact, medium and expanded widths; icon switch instrumented test; the manual accessibility checklist; screenshot tests if introduced earlier.

**Done when:** the common criteria hold and every row of the coverage table is done or explained.

## Changes to paper, by step

| Step | paper change | Effect on iOS |
|---|---|---|
| 0 | `cdylib`; TLS per target; `openai-recommender` feature; `uniffi.toml`; `library_search_api`; `make android`; CI job | None intended; to be confirmed with `make apple` on a Mac |
| 11 | neoneon recommender client with an attestation callback | None until iOS adopts it |
| any | Fixes found while porting (for example error cases Android shows differently) go to paper, never into Kotlin | Bump of the shared submodule, see ADR 0005 |

## Open questions

1. **Application ID.** Proposal: `dev.neoneon.btlb` (matches the notification and background task identifiers in the iOS code and the neoneon.dev domain). Alternative: `com.elbedev.sync`, the iOS bundle ID. It can never change once published.
2. **Play Console account.** Which developer account publishes the app (personal or organisation)? New personal accounts must run a closed test with at least 12 testers for 14 days before they may publish to production, which affects when Step 1 can reach the public.
3. **minSdk.** Proposal: 28 (Android 9), ADR 0011. Lower reaches a few more old devices at more test cost.
4. **How far does each step go?** Production (staged rollout) after every step, or internal/closed testing until a certain step, for example Step 5 with reminders?
5. **Shared submodule.** Android builds paper from the same `Packages/shared/paper` pointer as iOS (ADR 0005). Is it fine that an Android-driven bump also bumps iOS, or should Android pin its own copy? And should paper later publish an AAR instead?
6. **Push.** iOS gets silent "refresh" pushes from the push server. Is that server still in use, and should it learn FCM? The plan uses WorkManager only.
7. **Refresh interval.** Every 6 hours in the background is the proposal. More often costs battery and library server load.
8. **Recommender on Android.** Can neoneon.dev accept Play Integrity verdicts (server work in q231950/neoneon)? Without it Step 11 can't ship.
9. **Device search.** AppSearch results show only on some launchers (Pixel). Worth doing in Step 10, or leave Spotlight's counterpart out?
10. **Languages.** All six iOS languages from Step 1 (the proposal), or English and German first?
11. **Look.** Material 3 with BTLB's colours and icons (the proposal), or a closer copy of the iOS look?
12. **Search history sync.** iOS syncs it through iCloud. On Android it is only restored with a backup on a new phone (ADR 0010). Good enough?
13. **Demo account in paper?** It is ported to Kotlin (ADR 0016). Moving it into paper would share it, but changes iOS.

## Risks

- **TLS and library servers.** With rustls and its bundled roots, servers with incomplete certificate chains fail on Android although they work on iOS. Step 0's CI and Step 1's smoke test should sign in at least once per library system; a library that fails needs a paper fix.
- **Build time.** Every Android build compiles Rust for three ABIs. Gradle caching and a host-only debug option help; CI caches `target/`.
- **uniffi version.** Kotlin and Swift bindings come from the same uniffi 0.29.4; upgrading uniffi means regenerating both and testing both apps.
- **Background limits.** Android may delay or skip periodic work (Doze, app standby buckets, vendor battery savers). Reminders at the preferred hour may arrive late on some devices.
- **Nothing was built.** All tool and API details (cargo-ndk options, Glance, AppSearch, Play policies) are from knowledge, not from a run on this machine, and need checking in the step that uses them.
