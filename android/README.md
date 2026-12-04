# BTLB for Android

> keep track of your library accounts on your Android device

The Android app of BTLB, being built step by step following the plan in this folder. Steps 1 to 10, Milestones 1 to 3, are written. Milestone 1: the library accounts with their loans and charges, adding accounts by signing in, editing, deactivating and deleting them, updating them all at once, at launch and in the background, a loan's details with renewal, reminders before loans are due with actions to renew, and the More tab with Settings, About and Open Source. Milestone 2: searching the libraries' catalogues, bookmarks of loans and search results, and exporting them as text, Markdown or RIS for Citavi and Zotero. Milestone 3: a home screen widget in three sizes with the next due date and the loans due soonest, launcher shortcuts for searching and renewing items, and a screen that renews several loans at once. It hasn't been built yet and isn't on Google Play.

- [`PLAN.md`](PLAN.md): the iOS feature inventory, the feature coverage table, and the steps that port the app, grouped into milestones: each step goes to testers, each milestone is a release on Google Play.
- [`adr/`](adr/): architecture decision records (Kotlin and Compose, paper through uniffi, persistence, credentials, background work, distribution, ...).
- [`PRIVACY.md`](PRIVACY.md): the privacy policy in English and German, which About links to.

The app talks to libraries only through [paper](https://github.com/q231950/paper), the Rust library the iOS app uses too, built from the `Packages/shared/paper` submodule (see [ADR 0005](adr/0005-paper-through-uniffi-from-shared-submodule.md)). The iOS app at the root of this repository is not affected by anything in this folder.

## Modules

Modules are added with the step that needs them ([ADR 0003](adr/0003-folder-layout-package-name-and-modules.md)):

- `core/model`: plain Kotlin models and logic: libraries, search results and the search history, bookmarks with their filter, the bibliographic record and its text, Markdown and RIS writers (ports of iOS's, which write the same files), accounts with their avatars, loans, due dates and due status, balances and charges with amounts in euros (reading libraries' totals, formatting per locale), library errors, the reminder settings and `ReminderPlanner` (iOS's reminder rules), `BackgroundSchedule` (when the background work runs and when it is enqueued again) and `AppReviewRule`.
- `core/paper`: builds paper and wraps it in `PaperGateway`. Only this module sees the generated `dev.neoneon.paper` bindings.
- `core/data`: the Room database of accounts, loans with their details and charges, and bookmarks with what was known when they were saved (schemas and migrations: `core/data/schemas/`, `Migrations.kt`), the credential store on Tink and the Android Keystore, the dates of the last updates in DataStore with the rule for updating at launch, the reminder settings, the reminders posted today and the counts for asking for a rating in DataStore, the recent searches and the library to search in in DataStore, the demo account (`demo`/`demo` at any library), `BookmarkRepository`, which bookmarks and removes bookmarks, and `AccountRepository`, which adds, edits, activates, deactivates and deletes accounts, updates them one by one or all at once, and renews loans.
- `core/ui`: BTLB's Material 3 theme (light, dark, dynamic colour on Android 12 and later), the due status texts, the progress button, the export menu and the sharing of bibliographies through the share sheet and a `FileProvider`, icons, and the account avatars from iOS with their names.
- `core/testing`: fakes for tests: `FakePaperGateway`, `FakeCredentialStore`, `FakeAccountUpdateDates`, `FakeReminderSettings`, `FakePostedReminders`, `FakeAppReviewStore`, `FakeSearchStore`, test data, `testAccountRepository` and `MainDispatcherRule`.
- `feature/loans`: the loan row, the loan detail with renewal, the next reminder and its view model, and "Renew Items", which renews several loans of all accounts at once; covers load with [Coil](https://coil-kt.github.io/coil/).
- `feature/accounts`: the list of accounts with their loans and charges, the sign-in form that adds an account, an account's settings with the avatar picker, the refreshing screen of the update at launch, and their view models.
- `feature/search`: the Search tab: the search bar with the recent searches, paged results, the library to search in, a result's details with its availability, and their view models.
- `feature/bookmarks`: the Bookmarks tab: the list with its filter and swipe to delete, a bookmark's saved details, and their view models.
- `feature/more`: the More tab: Settings with the notification permission, About with the supported libraries from paper and "Rate BTLB", Open Source with the third-party licences, and their view models.
- `widget`: the home screen widget with Jetpack Glance: `WidgetState` (what it shows, built from the stored accounts), `BtlbWidget` with its three sizes and `BtlbWidgetContent`, the links it opens, and `updateWidgetsOnChanges`, which draws it again after every change of the accounts and loans.
- `app`: `BtlbApplication` with the `AppContainer` that creates the database, credential store, paper gateway and repository once (ADR 0004) and gives WorkManager its worker factory, `MainActivity` with the app's navigation and its navigation bar ([Navigation 3](https://developer.android.com/guide/navigation/navigation-3), `BtlbNavigation`), the background work in `background/` (`RefreshAccountsWorker`, `ReminderWorker`, `RenewLoanWorker`, the notifications and the receiver of their buttons, ADR 0009), the Play rating, the `btlb://` links (`AppLink`: `btlb://search?query=...`, which iOS has too, and `btlb://loan` and `btlb://accounts` for the widget, `btlb://search` alone and `btlb://renew` for the launcher shortcuts in `shortcuts.xml`), the manifest and the app icon.

## Building

You need:

- JDK 17 or later and the Android SDK (Android Studio brings both). Gradle comes with the wrapper, `./gradlew`.
- The Android NDK r28 or later. The build uses the NDK version in `gradle/libs.versions.toml` (Android Studio's SDK Manager installs it) or the one `ANDROID_NDK_HOME` points at.
- [rustup](https://rustup.rs), the Rust targets for Android and [cargo-ndk](https://github.com/bbqsrc/cargo-ndk). Install them once in the paper submodule:

  ```
  git submodule update --init Packages/shared/paper
  cd Packages/shared/paper
  make prepare-android
  ```

Then, in this folder:

```
./gradlew assembleDebug    # or assembleRelease
./gradlew test             # JVM unit tests, including the ones that load paper
./gradlew connectedCheck   # instrumented tests on an emulator or device
```

The Room, credential store and view model tests run on Robolectric. Robolectric needs JDK 21 for Android 15 (API 35) and later; Android Studio's bundled JDK is fine.

The Compose UI tests of the screens are instrumented tests (`connectedCheck`), because Compose's accessibility checks don't run on Robolectric and need Android 14 (API 34) or later: on an older emulator the tests run without the checks. The Room migration tests (`BtlbDatabaseMigrationTest`) are instrumented tests too, with the schemas the Room Gradle plugin copies into the test's assets. The app's smoke test signs in with the demo account on the real libpaper and renews a demo loan; run it on an x86_64 emulator to check that ABI's `.so`.

`core/paper` runs paper's Makefile (`Packages/shared/paper/paper/Makefile`, see paper's README, "Make Kotlin bindings") for you:

- `paperKotlinBindings<Variant>` runs `make kotlin-bindings` and adds the generated Kotlin as sources. It builds paper for this machine, so it doesn't need the NDK.
- `paperJniLibs<Variant>` runs `make android` for debug builds and `make android-release` for release builds, and adds `libpaper.so` for `arm64-v8a`, `armeabi-v7a` and `x86_64` as `jniLibs`.
- `paperHostLibrary` runs `make host`; JVM tests load this `libpaper` through JNA.

The generated files stay in `build/` and are not committed. Rust's build output stays in the submodule's `target/` folder between builds, so only the first build compiles all of paper.

The app applies the [AboutLibraries](https://github.com/mikepenz/AboutLibraries) Gradle plugin, which lists the third-party libraries of each variant with their licences in `R.raw.aboutlibraries` when the app is built; Open Source shows that list. Only the plugin is used, not its Compose UI, which needs a newer compileSdk.

To try the background work and reminders on a device or emulator:

```
adb shell dumpsys deviceidle force-idle               # Doze; WorkManager runs in the next maintenance window
adb shell dumpsys deviceidle unforce
adb shell dumpsys jobscheduler                        # the jobs WorkManager scheduled
adb shell cmd jobscheduler run -f dev.neoneon.btlb <job id>   # run one now
```
