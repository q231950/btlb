# Plan: Accessibility UI tests

Status: Phase 0 steps 2-4 (F3, F2 without the settings forwarding of F5, F4 with the German configuration), F1, F7, F8, F11 and the audits and VoiceOver assertions of T-A1, T-A3, T-A5 (success path), T-A6, T-B1, T-S1, T-S2, T-S3 and T-M2 are implemented. Everything else is a plan. Nothing here was built or run. The planning machine has no Xcode, simulator or device, so every finding comes from reading the code, and `BTLBUITests/AccessibilityAuditTests.swift` has never been run either. Items marked *verify* need a check in Xcode before they are built on. Runtimes are estimates, not measurements.

This plan follows on from [Accessibility-plan.md](Accessibility-plan.md). That plan's findings (A1-A38, B1-B10, S1-S11, M1-M12, W1-W5, I1, G1-G2, R1-R12, C1-C11) are all ✅. Its Phase 4 (a check on a device) is still open. This plan turns as much of that check as possible into UI tests that run in the simulator, offline and in a fixed order. The rest stays on the manual checklist in Accessibility-plan.md, "Testing". The decisions behind this plan are listed in "Decisions" at the end.

## Summary

The accessibility work is done, but only one UI test checks it. `AccessibilityAuditTests` audits five screens. Everything else depends on a person with VoiceOver. The goal:

1. **An audit on every screen that can be reached offline**, with every audit type, at the default and the largest text size, in German. Known false positives are listed in one place, each with a reason.
2. **Assertions for what the audit can't see**: labels that say the right thing, toggle and selected states, rows that read as one element, decorative images that stay hidden, the slider's spoken value, and that every control can still be hit and scrolled to at the largest text size.
3. **A settings matrix** (Dynamic Type, Dark Mode, Increase Contrast, Bold Text) as test plan configurations, all in German.
4. **Infrastructure first**: stable dotted identifiers from one Swift enum shared by the app and the tests, a base class, `DEBUG`-only launch hooks that reset and seed the demo account and force Increase Contrast and Bold Text, stubs for everything that would otherwise reach a server (search, sign-in failures, the AI recommender, notification authorization), and a dedicated `.xctestplan`.
5. **Demo account and stubs only.** The tests sign in with the demo account (`demo`/`demo`) and never reach the live Hamburg catalogue or any other service. Nothing is recorded against live services.

CI is out of scope for now. The tests run locally in Xcode.

## What exists today

- **Target** `BTLBUITests` (`BTLB.xcodeproj`, target id `3B263C5A1F84D3B60032159A`) contains `BTLBUITests.swift` (snapshot and loan tests), `AccessibilityAuditTests.swift`, `AppPageModel.swift` (page objects `LoansPage`, `LoanPage`, `LoanActions`, plus `XCUIApplication.signIn(login:password:library:)` and `deleteAllAccounts()`), `Context.swift`, and `Stubs/` with five recorded network sessions. Its only package product is Rorschach.
- **Test plan** `BTLBUITests.xctestplan` has one configuration, "German" (`language: de`, `region: DE`), and the environment variable `PROJECT_DIR`. The scheme `BTLBUITests.xcscheme` uses it as its default plan. The `BTLB` scheme runs `BTLB.xctestplan`, which has the unit test targets only. `Snapfile` runs the `BTLBUITests` scheme for App Store screenshots in `de-DE`.
- **Offline network**: the tests set `STUB_PATH`, `STUB_NAME` (the test's `name`) and `THE_STUBBORN_NETWORK_UI_TESTING=YES` in `launchEnvironment`. In `DEBUG`, `Packages/Networking/Sources/Networking/NetworkClient.swift:24-30` then plays back `Stubs/<Class>_<test>.json` through StubbornNetwork with `.strict` request matching. Only `BTLBUITests` has stubs, for `testLoans`, `testLoansSnapshot`, `test_renewal`, `testSearchSnapshot` ("Taniguchi") and `testSearchDetailSnapshot` ("gestatten Magritte"). They were recorded against Bücherhallen Hamburg in 2024. The accessibility tests don't use them (see F7).
- **Demo account** (`Packages/LibraryCore/Sources/LibraryCore/DemoAccount.swift`): username and password `demo` at any library. It never reaches a library, so it needs no stubs. It has five loans, one for each state: due in 2 days and renewable ("Der Process"), due in 9 days and renewable ("Effi Briest"), due today and not renewable ("Faust…"), locked by a preorder ("Der Schimmelreiter"), and 3 days overdue ("Kinder- und Hausmärchen"). It also has one charge of 1,50 €. Renewing succeeds and changes nothing. This is the only account the accessibility tests use.
- **Element lookup** is mostly by German label: tab bar ("Konten", "Lesezeichen", "Suche", "Mehr"), "Konto hinzufügen", "Bibliothek Auswählen", "Bücherhallen-Karten Nummer", "Passwort", "Anmelden", "Loslesen", "verlängern", "verlängert", "Fertig", "Konto Löschen", "Katalog für die Suche auswählen". The only identifiers in the sources are `account item` (`AccountHeaderLink.swift:40`), `bookmark/unbookmark` (`LoanDetailView.swift:184`, `SearchResultDetailView.swift:150`), and `export`, `export as text`, `export as markdown`, `export for zotero` (`BibliographyExportMenu.swift`).
- **State between tests**: each test signs in through the UI (about 10 s, *verify*) and deletes all accounts in `tearDown`. If a test fails halfway, the next one can start with leftover accounts, bookmarks and search history.
- **Seams that the stubs can use**: notification authorization goes through the `NotificationScheduling` protocol (`NotificationScheduler.authorized()`, used by `SettingsService.notificationsAuthorized()`). The recommender is injected as `RecommenderProtocol` through the environment (`BTLBApp.swift:91`, `.environment(\.recommender, NeoneonRecommender())`). Search goes through `SearchProviding` and `SearchScraping` in `LibraryInterfaces.swift`.
- **Unit tests for accessibility logic exist already**: announcement builders with an injected `announce` closure (`RefreshAnnouncement`, `AccountDeletionAnnouncement`, `NoMatchesAnnouncement`, `LoanViewModel`, `SearchSectionViewModel`), and `SearchHistoryEntryAccessibilityTests`. Announcements can't be observed from XCUITest, so they stay at unit level. This plan doesn't duplicate them.

## What UI tests can and can't check

| Check | Possible in XCUITest? | How |
|---|---|---|
| Missing labels, small hit regions, low contrast, clipped text, no Dynamic Type support, wrong traits, elements that can't be found | Yes | `performAccessibilityAudit(for:)`. On iOS these audit types apply: `.contrast`, `.elementDetection`, `.hitRegion`, `.sufficientElementDescription`, `.dynamicType`, `.textClipped`, `.trait`. `.action` and `.parentChild` are macOS only. |
| Label, value, identifier, enabled, selected | Yes | `XCUIElement.label`, `.value`, `.isEnabled`, `.isSelected` |
| Button, toggle or text field type | Yes | `elementType`. Whether `.isToggle` shows up as `.toggle` or `.switch` needs checking (*verify*). |
| Header trait | Partly | Not an XCUIElement attribute. The `.trait` audit flags some cases. Otherwise it's a manual check. |
| Hints | No | Not exposed. These stay on the manual checklist. |
| Several children read as one element | Yes, indirectly | The combined element exists with the full label, and its parts aren't separate `staticTexts` |
| Decorative images hidden | Yes | No `images` matching a symbol name (for example `"tray.fill"`) or an asset name (`"avatar-…"`) |
| VoiceOver focus order | Only roughly | The order of `descendants(matching:)` is the order of the accessibility tree. This can show that a header comes before its loans. It can't show what VoiceOver actually does. |
| Announcements, `ScreenChanged`, `@AccessibilityFocusState` | No | Unit tests (exist) and manual checks |
| Voice Control names (`accessibilityInputLabels`) | Probably not | XCUIElement exposes no input labels and can't issue voice commands. See V1 for a spike and a fallback. |
| Custom actions (`.accessibilityActions`, `.accessibilityAction(named:)`) | No direct API | Manual. The row's label and button type can be asserted. |
| Adjustable slider (`.accessibilityAdjustableAction`) | Partly | `adjust(toNormalizedSliderPosition:)` drives the slider, but not as a VoiceOver swipe. The value can be read back. |
| Hittable and scrollable at large text sizes | Yes | `isHittable` after `scrollToElement` (a helper), plus the `.textClipped` and `.dynamicType` audits |

## Infrastructure

Priorities as in Accessibility-plan.md: **High** blocks the tests below, **Medium** makes them reliable or fast, **Low** is polish.

All app-side hooks below are `DEBUG` only, are switched on by a `BTLB_UI_TEST_*` key in the launch environment, and live together in one file in the app target (for example `UITestHooks.swift`, next to the StubbornNetwork setup), so release builds don't contain them and they're easy to find.

High

- **F1. Stable accessibility identifiers, from one shared enum.** ✅ The first set below is set in the app's packages, and the existing identifiers are moved; not run yet. Find controls by identifier and check their labels in separate assertions, as Accessibility-plan.md, "Automated", asks.
  - **As built**: the RIS export (formerly `export as ris`, for Citavi and Zotero) is `export.ris` rather than `export.zotero`. `signIn.library` is set where `SignInView` uses `LibraryButton`, since the account editor uses the same button. `bookmarks.list.item` is on the row's button in `BookmarkListView.swift`, around `BookmarkItemView`. `loan.detail.done` exists only in the iOS 26 toolbar; before iOS 26 the done button comes from outside the detail, and `LoanPage.tapDone()` falls back to its label "Fertig". `settings.dueDateThreshold` is set inside `DescriptiveSlider`, the app's only slider. The More entries get theirs from `Entry.accessibilityIdentifier`. The package also holds `UITestLaunch` (the `BTLB_UI_TEST_*` keys, the seeds and the seeded account name), which `UITestHooks` and `AccessibilityUITestCase` share, so new hook keys go there.
  - **Style**: dotted, lowercase, from the tab or area down to the element, for example `accounts.list.item`. Words inside one part are lowerCamelCase (`signIn.startReading`). Rows that repeat get a suffix from a function, for example `accounts.loan.row.DEMO-0001`. The existing identifiers move to this style: `account item` → `accounts.list.item`, `bookmark/unbookmark` → `detail.bookmark`, `export…` → `export.menu`, `export.text`, `export.markdown`, `export.ris`.
  - **Where it lives**: a new local package `Packages/AccessibilityIdentifiers` with one library product, `AccessibilityIdentifiers`, and no dependencies. It holds `public enum AccessibilityIdentifier` with one nested enum per area (`AccessibilityIdentifier.Accounts.add`, `.Accounts.loanRow(barcode:)` and so on) as `static let` strings and `static func`s. The feature packages that set identifiers (`LibraryUI`, `Loans`, `Charges`, `Accounts`, `Libraries`, `Bookmarks`, `Search`, `More`, `BTLBSettings`) and the app target depend on it. `BTLBUITests` adds it to its `packageProductDependencies`, as it does with Rorschach today. It isn't put into `LibraryUI` or `LibraryCore`, because then the UI test bundle would link app code (Persistence, Utilities, Networking, the Rust `paper` package) only to read a few strings. A package with no dependencies keeps the test bundle small and makes it clear that the identifiers are the only thing the app and the tests share.
  - First set:
    - Accounts: `accounts.add` (`AccountsSectionView.swift`, toolbar), `accounts.list.item` (the account header, `AccountHeaderLink.swift`), `accounts.loan.row.<barcode>` (`Packages/Loans/Sources/Loans/List/AccountLoansRows.swift`), `accounts.charge.row` and `accounts.charges.sum` (`Packages/Charges/Sources/Charges/AccountChargesRows.swift`), `accounts.inactive.activate` (`Packages/LibraryUI/Sources/LibraryUI/InactiveAccountView.swift`).
    - Sign-in: `signIn.library` (`CommonViews/LibraryButton.swift`), `signIn.username`, `signIn.password`, `signIn.submit` (`CreateAccount/SignInView.swift`), `signIn.startReading` ("Loslesen", `SignInSuccessView.swift`), `signIn.failure.resetPassword`, `signIn.failure.close` (`SignInFailureView`, `SignInErrorView`), `libraries.list.item.<identifier>` (`Packages/Libraries/Sources/Libraries/LibrarySelection/LibrarySelectionView.swift`).
    - Account editor: `account.edit.delete` (`EditAccount/AccountEditView.swift`), `account.edit.changeAvatar` (`Packages/LibraryUI/Sources/LibraryUI/AvatarView.swift`), `avatars.listView`, `avatars.gridView` (`Avatars/AvatarSelectionContainerView.swift`), `avatars.item.<imageName>` (`AvatarSelectionGridView.swift`, `AvatarSelectionView.swift`).
    - Loan detail: `loan.detail.renew` on both toolbar variants (`LoanDetailView.swift:96-103`, `:133-140`), `loan.detail.done`.
    - Bookmarks: `bookmarks.list.item` (`BookmarkItemView.swift`), `bookmarks.detail.delete` (`BookmarkDetailView.swift`), `bookmarks.recommender`, `bookmarks.recommender.info`.
    - Search: `search.catalogue` (`SearchSectionView.swift:110-121`), `search.history.item`, `search.results.item` (`SearchResultListItemView.swift`), `search.detail.availability` (`SearchResultDetailView.swift`).
    - More: `more.settings`, `more.about`, `more.openSource` (`Packages/More/Sources/More/MoreSectionCoordinator.swift`), `settings.dueDateThreshold` (the slider in `DescriptiveSlider.swift`), `about.writeReview` (`AboutSectionView.swift`).
    - Tabs: SwiftUI `Tab` takes no identifier directly (*verify* whether `.accessibilityIdentifier` on the tab content reaches the tab bar button). Fallback: look up the German tab titles in one helper, `TabBar.accounts` and so on, instead of string literals in every test. Since the tests run in German only, the fallback is enough. ✅ The fallback: `TabBar` and `XCUIApplication.tapTab(_:)` in `AppPageModel.swift`.
- **F2. Base class `AccessibilityUITestCase`** in `BTLBUITests/`, used by `AccessibilityAuditTests` and the new tests. ✅ except the settings forwarding (F5) and the stub keys of F10, which come with those items; not run yet. Tests pass the keys of F7 and F11 through `additionalLaunchEnvironment` or `launch(seed:environment:)`. It:
  - launches with `BTLB_UI_TEST_RESET=YES` and `BTLB_UI_TEST_SEED=demo` by default (F3), and with the stub keys from F7, F10 and F11 where a test needs them;
  - sets `THE_STUBBORN_NETWORK_UI_TESTING=YES` with no stub file, so that any request that would reach a live service fails the test instead of going out (*verify* how StubbornNetwork behaves when the stub file is missing under `.strict`; if it records or passes through, add an empty stub file per class instead);
  - forwards the settings of the test plan configuration to the app (F5): test plan environment variables reach the test runner, not the app, so they are copied into `app.launchArguments` and `app.launchEnvironment`, the same way `PROJECT_DIR` is handled today;
  - offers `audit(_ screen:, ignoring:)` (moved from `AccessibilityAuditTests`), `assertHittableAfterScrolling(_:)`, `assertNoDecorativeImages()`, `assertSingleElement(label:)` and `waitForElement(_:)` helpers;
  - attaches a screenshot to every audit activity (`XCTAttachment(screenshot:)`, kept on failure), so issues in the matrix can be told apart by configuration.
- **F3. Reset and seed hook in the app** (`DEBUG` only). ✅ `UITestHooks.swift` in the app target, called from `AppDelegate`; not run yet. When `BTLB_UI_TEST_RESET=YES`, the app deletes the Core Data store and clears the `UserDefaults` suite and search history on launch. When `BTLB_UI_TEST_SEED=demo`, it adds the demo account (`DemoAccount`, `demo`/`demo`) as if someone had signed in. `BTLB_UI_TEST_SEED=demo-inactive` adds it deactivated, for T-A7. This removes the dependency on `tearDown` succeeding, and it saves the UI sign-in in every test that isn't about signing in (estimate: 10-15 s per test). The sign-in flow keeps its own tests through the UI, also with `demo`/`demo` (T-A5).
- **F4. Dedicated test plan `BTLBAccessibilityUITests.xctestplan`** ✅ with the German configuration; the other configurations come with F5; not run yet. With only `AccessibilityAuditTests` and the new accessibility test classes, so `BTLBUITests.xctestplan` stays the plan for screenshots and functional tests. Configurations as in "Settings matrix" below, all with `language: de`, `region: DE`. Add it to the `BTLBUITests` scheme as a second, non-default plan.
- **F5. Contrast and Bold Text hook, and settings forwarding.** The base class reads these test runner environment variables, set per configuration in the test plan, and turns them into app launch arguments or device settings:
  - `A11Y_CONTENT_SIZE` → `-UIPreferredContentSizeCategoryName UICTContentSizeCategoryAccessibilityXXXL` (or `…XL`)
  - `A11Y_APPEARANCE=dark` → `XCUIDevice.shared.appearance = .dark` before launch, reset in `tearDown`
  - `A11Y_TRAITS=contrast,bold` → app launch environment `BTLB_UI_TEST_TRAITS`. The app (`DEBUG` only, in `BTLBApp.swift` or `UITestHooks.swift`) sets `traitOverrides.accessibilityContrast = .high` and `.legibilityWeight = .bold` on its window scene. SwiftUI's `colorSchemeContrast` and `legibilityWeight` follow these traits (*verify*). That gives the same rendering as the system settings without changing the simulator.
  - Reduce Motion and Reduce Transparency aren't traits. See "Settings matrix".
- **F7. Stubbed search, no live catalogue.** ✅ Not run yet. As built: the Search package gets its providers through `SearchDependencies`, which `AppViewModel` builds in `createSearchCoordinator()` and `searchCoordinator` (`BTLBAppViewModel.swift`). Both now take `searchProvider` and `searchResultDetailsProvider`, which return `UITestHooks.StubbedSearch` in `DEBUG` with `BTLB_UI_TEST_SEARCH=stub`, and `SearchScraper()` and `SearchResultDetailScraper()` otherwise. The stub lives in `UITestHooks.swift`; its terms and made-up results are in `UITestLaunch.SearchStub` (AccessibilityIdentifiers), so the tests look for the same strings: any term returns 30 results, 20 on the first page and 10 on the second, which takes 5 seconds to load so the loading row can be audited; "Nichts" has no results; "Fehler" fails. Every result has no cover and the same detail, with an available, an on loan, an elsewhere available and an unknown copy. The "Unsupported Library" alert (S8) can't be reached: the search's library is always built with `enabledForSearch` true, and the catalogue selection disables unsupported libraries. The failing term shows the "technical error" alert instead, whose texts come from the same catalog. The accessibility tests don't use the 2024 Hamburg recordings and nothing new is recorded. In `DEBUG`, `BTLB_UI_TEST_SEARCH=stub` swaps the search service for a hand-written stub behind `SearchProviding`/`SearchScraping` and `SearchResultDetailsProviding` (*verify* where the Search package gets its provider from and inject the stub there). The stub returns made-up, fixed data: one result list with enough rows to need a second page and a loading row, one detail with several availability rows (available, on loan, in another branch), a search with no matches, and a case that raises the "Unsupported Library" alert (S8). The data lives in Swift (or a JSON file in the app's `DEBUG` resources), so it's readable and can be changed without a server. The existing StubbornNetwork recordings stay as they are for the existing `BTLBUITests` snapshot and loan tests. If they stop matching under `.strict` matching, that is a matter for those tests, and they aren't re-recorded for this plan.
- **F8. Page objects move to identifiers.** ✅ Not run yet. `signIn` now takes a `libraryIdentifier` (`TestLibrary.hamburgPublic`), and the renewal checks of `test_renewal` and `test_demoAccount` find the renew button by identifier and wait for its label "verlängert". `LoanPage.renew()` only taps the button; `LoanPage.confirmRenewal()` confirms the dialog, and `test_renewal` and `test_demoAccount` now call it. Update `AppPageModel.swift` (`LoanPage.renew`, `tapDone`, `signIn`, `deleteAllAccounts`, `navigateToAccountsSection`) and the search steps in `BTLBUITests.swift:160-205` to use F1 through the shared enum, so lookups don't break when a German label is reworded, and labels are checked in their own assertions.

Medium

- **F6. Known issues list.** One file, `BTLBUITests/KnownAccessibilityIssues.swift`. Each entry matches an issue by audit type, the element's identifier (from the shared enum) or label, and the screen, and carries a reason and a link to an issue in the tracker. Each entry is narrow, so new issues of the same type still fail. Never turn off a whole audit type. A test fails if an entry wasn't used in a full run, so fixed issues get removed from the list (*verify* that this can be tracked across test methods; otherwise check it once per class).
- **F10. Stubbed sign-in failures.** The demo account always signs in, so the failure and error screens need a stub. In `DEBUG`, `BTLB_UI_TEST_SIGN_IN=failure` makes account validation (`Classes/ValidateAccountUseCase.swift`) answer "wrong credentials" for any login except `demo`/`demo`, and `BTLB_UI_TEST_SIGN_IN=error` makes it answer with a server error. `BTLB_UI_TEST_SIGN_IN=slow` delays the demo sign-in by a few seconds, so the in-progress state of `signIn.submit` can be audited (A24). No request leaves the app.
- **F11. Stubbed notification authorization.** ✅ Not run yet. As built: `AppViewModel.makeNotificationScheduler()` returns `UITestHooks.StubbedNotificationScheduler` for the settings service of the More tab, `settingsService` and `notificationSynchronisation`. The loan detail and the account repository still build `NotificationScheduler()` themselves. `UITestHooks.seedSettingsIfRequested()` turns notifications on in the settings whenever the key is set. The app asks only for provisional authorization at launch, which shows no prompt. In `DEBUG`, `BTLB_UI_TEST_NOTIFICATIONS=authorized` or `=denied` replaces `NotificationScheduler` with a fake `NotificationScheduling` whose `authorized()` returns the given value and whose scheduling calls do nothing. `SettingsService` gets the fake where the app builds it (`BTLBAppViewModel`). The system prompt never appears, so no Springboard handling is needed, and both the slider (authorized) and the "not allowed" hint (denied, M2) can be audited.
- **F12. Stubbed AI recommender.** In `DEBUG`, `BTLB_UI_TEST_RECOMMENDER=stub` injects a fake `RecommenderProtocol` instead of `NeoneonRecommender()` at `BTLBApp.swift:91`. It reports `isAvailable == true` in the simulator and returns fixed, made-up recommendations. `=failure` makes it throw a `RecommenderError`, so the error screen can be audited too. Nothing reaches the recommender server and App Attest isn't involved. `aiRecommenderEnabled` is set in the seeded `UserDefaults` (F3).

Low

- **F9. Lint for icon-only buttons without an input label**, as a fallback for V1: a script like `ci_scripts/lint_tap_gestures.sh` that flags `Button { … } label: { Image(systemName:` with an `.accessibilityLabel` but no `.accessibilityInputLabels` in the next lines, with an opt-out comment for one-word labels ("Lesezeichen", "Verfügbarkeit", "Exportieren"). It runs locally, like the existing lint.

## Tests per screen and flow

Each block lists the audit (U), the VoiceOver assertions (VO), the Voice Control checks (VC) and the Dynamic Type checks (DT). "Audit" always means every audit type, filtered only by F6. The tests run in German, signed in to the demo account (F3), with all other data from stubs (F7, F10-F12).

### Accounts tab

- **T-A1. Accounts list** (`AccountsSectionView`, `AccountOverviewSection`, `AccountLoansRows`, `LoanItemView`, `AccountChargesRows`). *High* ✅ U and VO in `AccountsListAccessibilityTests`, DT comes with step 1.5; not run yet. As built: the loan rows are checked by their label (title and due status), not by missing static texts, since the texts inside a SwiftUI button may still show up as its children (*verify*). The order is compared among the buttons.
  - U: audit the list at the top and after scrolling to the charges.
  - VO: the account header (`accounts.list.item`) is a button whose label has the name, the item count and the library, and no `avatar-` text (A2, A5, A6). Each loan row is one element whose label contains the title and the due status: "überfällig" for "Kinder- und Hausmärchen", and "heute" or similar for "Faust", with the exact wording taken from the catalog (A1). The charge row reads reason and amount as one element: "Säumnisgebühr", "1,50 €" (A7). No images named `calendar`, `building.columns` or `tray.fill` (A4, A10).
  - VO, order: the header comes before its loans in `descendants(matching: .any)` (rough check of the order).
  - DT: at AX XXXL, every loan row and the charges sum can be hit after scrolling. The `.textClipped` audit passes.
- **T-A2. Empty state** (`PlaceholderView`, after F3 resets without seeding). *Medium*. U: audit. VO: no image element for the symbol (A10). DT: the text can be hit at AX XXXL.
- **T-A3. Loan detail** (`LoanDetailView`, `PairView`, `BlurredAsyncImage`, `ProgressButton`, `ExpirationNotificationView`). *High* ✅ U, VO and the renewal flow in `LoanDetailAccessibilityTests`, DT comes with step 1.5; not run yet. As built: the demo loans are stored without an author (`UpdateAccountUsecase` doesn't store it), so the title reads "Der Process" alone, and the test checks that no element reads " - ". "Signatur" is in a demo loan twice (shelf mark and info), so the pairs checked are "Verfasser", "Strichcode", "Verlängerungen", "Vormerkungen" and "Entliehen bis" with the due status. The bookmark is found by identifier with any element type (`.button` or `.toggle`, *verify*).
  - U: audit for "Der Process" (renewable) and "Der Schimmelreiter" (locked by preorder).
  - VO: the title element reads "Der Process, …" without " - " (A17). Each key/value pair is one element, for example "Verfasser, Franz Kafka" (A15). `detail.bookmark` is a toggle with the label "Lesezeichen": its `isSelected` flips after a tap and the label stays the same (A20). `loan.detail.renew` has the label "verlängern" and is enabled for "Der Process", and is disabled with the not-renewable label for "Faust" (A13). No `n\a` text (A22). No image named `clock.badge` (A21).
  - Renewal flow: tap `loan.detail.renew`, confirm in the dialog, wait for the label "verlängert" (as `test_demoAccount` does now). The button keeps its identifier, and the value says the result. Renewing the demo account reaches no server. The announcement itself is covered by the `LoanViewModel` unit tests.
  - DT: at AX XXXL, the toolbar buttons and every pair can be hit after scrolling.
- **T-A4. Loan row actions** (`AccountLoansRows.swift:58`, `.accessibilityActions`). *Low*. XCUITest can't trigger custom actions. Assert only that the row is one element with a button type. The actions stay on the manual checklist.
- **T-A5. Add account flow** (`CreateAccountView`, `SignInView`, `LibrarySelectionView`, `SignInSuccessView`, `SignInFailureView`, `SignInErrorView`). *High*. ✅ The success path (U and VO) in `AddAccountAccessibilityTests`; not run yet. The failure, error and slow screens come with F10, DT with step 1.5. As built: the sign-in opens the library list without a selection, so A32 (the selected library `isSelected`) is checked from the account editor in `EditAccountAccessibilityTests`, which opens the same list with the account's library selected. Launched with `BTLB_UI_TEST_RESET=YES` and no seed. The success path signs in with `demo`/`demo`. The failure and error screens come from F10, with any other credentials.
  - U: audit the sign-in form empty, the library list, the success screen, the failure screen (`BTLB_UI_TEST_SIGN_IN=failure`) and the error screen (`=error`).
  - VO: the `signIn.username` and `signIn.password` fields have labels that aren't only placeholders (A27). Before a library and credentials are entered, `signIn.submit` is disabled with a label. While signing in (`BTLB_UI_TEST_SIGN_IN=slow`), it still has a label (A24). The selected library row `isSelected` (A32). On the success screen, the amount reads as currency ("1,50 €"), not "1.5€" (A30).
  - DT: at AX XXXL, the failure screen scrolls and `signIn.failure.resetPassword` and `signIn.failure.close` can be hit (A23). The library list can be scrolled to Bücherhallen Hamburg (picking it is local, the demo sign-in doesn't reach it).
- **T-A6. Edit account and avatars** (`AccountEditView`, `AccountDecorationEditView`, `AvatarSelectionContainerView`, `AvatarSelectionGridView`, `AvatarSelectionView`, `AvatarView`). *High* ✅ U and VO in `EditAccountAccessibilityTests`, DT comes with step 1.5; not run yet. As built: choosing an avatar closes the selection, so the moved selection is checked by opening it again. The grid is lazy, so "exactly one selected" covers the avatars it has loaded. The reset (F3) also deletes the stored grid or list choice (`avatarSelectionViewType` in the standard UserDefaults), so every test starts in the grid.
  - U: audit the editor, the avatar grid and the page-style list.
  - VO: `account.edit.changeAvatar` is one button labelled "Avatar ändern", with no second button nearby (A26). The grid items are buttons labelled with the animal name, exactly one `isSelected`. After a tap, the selection moves (A25). `avatars.listView` and `avatars.gridView` are labelled in German, not English (A33). `account.edit.delete` is labelled "Konto Löschen".
  - DT: at AX XXXL, every grid item can be hit after scrolling.
- **T-A7. Inactive account** (`InactiveAccountView`, seeded with `BTLB_UI_TEST_SEED=demo-inactive`). *Medium*. U: audit. DT: at AX XXXL, the `accounts.inactive.activate` button sits below the text, not beside it, and can be hit (A8). Check by frames: the button's `minY` ≥ the text's `maxY`.

### Bookmarks tab

- **T-B1. Bookmark list and detail** (`BookmarkListView`, `BookmarkItemView`, `BookmarkDetailView`). *High*. ✅ U and VO in `BookmarksAccessibilityTests`, DT comes with step 1.5; not run yet. As built: `setUp` bookmarks "Der Process" in its loan detail. The badge is set inside the row's button, so the test accepts "Aus einer Ausleihe" in the row's label or as an element of its own (*verify*). The title coming first is checked by frames. Data: bookmark "Der Process" in T-A3, or seed it with F3.
  - U: audit the list, the filtered list with no matches, and the detail.
  - VO: the row's badge reads "Aus einer Ausleihe", not `tray.full` (B5). The detail title is the first content element, and the pairs read as one element each (B6). `bookmarks.detail.delete` is labelled. After deleting, the list no longer has the row. The announcement is covered by the `BookmarkRemover` unit tests.
  - DT: at AX XXXL, the export menu (`export.menu`) and the delete button can be hit.
- **T-B2. AI recommender** (`AiRecommendationBookmarkSelectionCoordinator`, `AiRecommenderCoordinator`, `AIRecommendationInfoView`; stub recommender from F12, with bookmarks seeded). *Medium*
  - U: audit the bookmark selection, the recommendations, the info view and the error screen (`BTLB_UI_TEST_RECOMMENDER=failure`).
  - VO: `bookmarks.recommender` and `bookmarks.recommender.info` are labelled buttons. The selectable bookmarks report `isSelected`. Each recommendation reads title and author as one element. The checks follow B1-B4 and B7 in Accessibility-plan.md.
  - DT: at AX XXXL, the info sheet scrolls and its close button can be hit (B7). The recommendation rows can be hit after scrolling.
  - Without the stub key, assert that `bookmarks.recommender` doesn't exist in the simulator, since `recommender.isAvailable` needs App Attest (`BookmarkListView.swift:91-94`).

### Search tab

All search tests run with `BTLB_UI_TEST_SEARCH=stub` (F7). The search terms and titles below are the ones the stub defines.

- **T-S1. Search start and history** (`SearchSectionView`, `SearchSuggestionListItem`). *High* ✅ U and VO in `SearchHistoryAccessibilityTests`, DT comes with step 1.5; not run yet. As built: after a search, the history shows by tapping the search field again, since it covers the results while the field is being edited.
  - U: audit the welcome text (no history) and the history after one search.
  - VO: `search.catalogue` is labelled "Katalog für die Suche auswählen". Each history row is one button whose label has the term, the hit count and the date, without seconds (S4). There are no separate delete buttons or `xmark.circle.fill` images (S3).
  - DT: at AX XXXL, the history rows can be hit after scrolling.
- **T-S2. Results** (`SearchResultListView`, `SearchResultListItemView`). *High*. ✅ U and VO in `SearchResultsAccessibilityTests`, DT comes with step 1.5; not run yet. As built: the tests select Bücherhallen Hamburg first, since only its results have a cover view. The German alert of S8 is checked here, with the failing search term. U: audit the first page, after scrolling to the loading row, and the "no matches" result. VO: the "Anzahl der Treffer" header exists (S10). The loading row is labelled "Weitere Treffer werden geladen" (S5). No cover images exposed (S6). DT: the rows can be hit at AX XXXL.
- **T-S3. Result detail and availability** (`SearchResultDetailView`, `ItemAvailabilityListView`, `AvailabilityItemView`). *High*. ✅ U and VO in `SearchResultDetailAccessibilityTests`, DT comes with step 1.5; not run yet. As built: the alert check moved to T-S2. U: audit the detail and the availability sheet. VO: `detail.bookmark` is a toggle labelled "Lesezeichen" whose `isSelected` flips (S1). `search.detail.availability` is labelled "Verfügbarkeit" with a non-empty value (S1). Availability rows read "<library>: <status>" as one element, without a symbol image (S9). The alert texts are German (S8): the stub's "Unsupported Library" case triggers the alert.
- **T-S4. Catalogue selection** (`LibrarySelectionView` from search). *Medium*. U: audit. VO: the current library `isSelected`. Disabled libraries are `!isEnabled`.

### More tab

- **T-M1. More list** (`MoreSectionCoordinator`). *Medium*. U: audit (exists). VO: "Open Source" is localized (M9). Exactly one back button after drilling in, to check the nested `NavigationStack` (M12): `navigationBars.buttons` matching the back label has count 1.
- **T-M2. Settings** (`SettingsSectionView`, `DescriptiveToggle`, `DescriptiveSlider`). *High*. ✅ U and VO in `SettingsAccessibilityTests`, DT comes with step 1.5; not run yet. As built: launched without accounts. The toggles are found as `.switch` or `.toggle` (*verify*). The slider is moved to its end, 7 days. Runs twice, with `BTLB_UI_TEST_NOTIFICATIONS=authorized` and `=denied` (F11), and notifications enabled in the seeded `UserDefaults`.
  - U: audit in both states.
  - VO: the toggles are switches whose label includes the title. The description is not a separate static text after the toggle (M4). When denied, no raw keys show: no element whose label starts with `NOTIFICATIONS_NOT_ALLOWED` (M2), and the slider doesn't exist. When authorized, `settings.dueDateThreshold` has a value ending in a day word ("3 Tage"), not "%" (M1). After `adjust(toNormalizedSliderPosition:)`, leaving the screen and coming back, the value is still the new one (M1, the save check from the original plan).
  - DT: at AX XXXL, the slider and every toggle can be hit after scrolling.
- **T-M3. About and Open Source** (`AboutSectionView`, `OpenSourceSectionView`). *Medium*. U: audit both (About exists). VO: `about.writeReview` is labelled "Bewertung schreiben" (M3). No `arrow.up.forward` images (M10). The version button has a label.
- **T-M4. Launch refresh** (`Packages/More/Sources/More/AppRefreshingView/AppRefreshingView.swift`). *Low*. It is only visible while the launch refresh runs, so it's hard to catch reliably. Assert only that the IPA text isn't exposed as "bɪtlɪb" if the screen is caught, and otherwise leave it manual (M7, G1).

### Not covered by UI tests

Widgets (W1-W5) and the Siri intent dialog (I1) can't be driven by XCUITest in this setup, so they stay manual. The same goes for announcements (R1-R12, unit-tested), hints, custom actions, VoiceOver focus after async loads (R7, `@AccessibilityFocusState`), and Switch Control. Other languages than German stay on the manual checklist as well.

## Voice Control

- **V1. Spike: can a UI test see `accessibilityInputLabels`?** *Medium*. XCUIElement has no input label attribute, and `app.buttons["Verlängern"]` matches the label or identifier only, so "tap via the short name" probably isn't possible. Check in Xcode whether `XCUIElement.snapshot().dictionaryRepresentation` or Accessibility Inspector's audit show the input labels (*verify*).
  - If yes: a `VoiceControlNamesTests` class asserts the German short names for the buttons from C9: renew ("Verlängern"), search catalogue ("Katalog"), add account ("Hinzufügen"), delete account ("Löschen"), avatar list and grid ("Liste", "Raster"), change avatar ("Avatar"), delete bookmark ("Entfernen"), write a review ("Bewerten"), and the recommender and its info button (with the F12 stub).
  - If no: F9 (the lint) keeps new icon-only buttons from shipping without input labels. The manual "Show names" pass on a device stays in the Phase 4 checklist of Accessibility-plan.md, with that list of names.
- **V2.** *High*, runs in every audit. The `.sufficientElementDescription` audit makes sure every icon-only button has some label, which Voice Control's "Show names" and number overlays rely on.

## Settings matrix

The configurations of `BTLBAccessibilityUITests.xctestplan` (F4). All of them use `language: de`, `region: DE`. The checks are the same tests as above, run with a different setting.

| Configuration | How it's set | What the tests check | Priority |
|---|---|---|---|
| **German** (default) | `language: de`, `region: DE` (as `BTLBUITests.xctestplan`) | Everything above, labels asserted in German | High |
| **Accessibility XXXL** | `A11Y_CONTENT_SIZE=AccessibilityXXXL` → `-UIPreferredContentSizeCategoryName` (F5) | `.dynamicType` and `.textClipped` audits on every screen. Every control from F1 can be hit after scrolling. Sheets scroll (A23, B7). Two-column rows have stacked (A7, A8, S4). | High |
| **Large (non-AX)** | `A11Y_CONTENT_SIZE=XL` | Audits only, to catch layouts that break between the default and the AX sizes | Medium |
| **Dark Mode** | `A11Y_APPEARANCE=dark` → `XCUIDevice.shared.appearance` | `.contrast` audit on every screen, especially the custom colours (`Packages/LibraryUI/Sources/LibraryUI/Resources/Colors.xcassets`, `buttonFill`, `primaryButtonForeground`) | Medium |
| **Increase Contrast + Bold Text** | `A11Y_TRAITS=contrast,bold` → `traitOverrides` in the `DEBUG` hook (F5) | `.contrast` audit with the High Contrast colour sets (C5). `.textClipped` with bold text, since bold text is wider. | Medium |
| **Increase Contrast + Bold Text, Dark** | `A11Y_TRAITS=contrast,bold`, `A11Y_APPEARANCE=dark` | As above, with the dark High Contrast colour sets | Medium |
| **Reduce Motion** | Not a trait and not a launch argument. Options: `xcrun simctl spawn <device> defaults write com.apple.Accessibility ReduceMotionEnabled -bool YES` before a local run (*verify*), or `.environment(\.accessibilityReduceMotion, true)` from a `DEBUG` hook if that key is writable (*verify*) | Key flows (T-A3 renewal, T-A6 avatar grid, T-A5 sign-in) run without failure, and the audits pass. XCUITest can't tell whether something animates, so the real check stays the previews, the code and the manual pass (A18, A35, M7, C6). | Low |
| **Reduce Transparency** | Same limits as Reduce Motion (*verify* `simctl`) | Audits only. Only system materials are used (`AvatarView`, `OpenSourceSectionView`), so the risk is low. | Manual, unless the `simctl` route works |
| **Differentiate Without Color, Smart Invert** | No reliable switch for UI tests | Manual (Accessibility-plan.md, "Testing") | Manual |

Only iPhone is required. An iPad configuration (landscape, as in `BTLBUITests.setUp()`) can be added later.

## Running the tests

- Run the `BTLBUITests` scheme with the `BTLBAccessibilityUITests` plan in Xcode, one configuration or all of them. Estimates, not measured: about 15 s per test with F3 seeding and 2-5 s per audit.
- **Flakiness**: wait with `waitForExistence(timeout:)`, never `sleep`. Run every test from a fresh state (F3). Keep `continueAfterFailure = false` for flows, but use `true` inside a test's audit loop, so one screen's findings don't hide the next. Retry once in the test plan (`testRepetitionMode: retryOnFailure`, `maximumTestRepetitions: 2`) only for the matrix configurations, not for the German default.
- No test needs network access or a real library card. A test that would reach a live service fails (F2).

## Phases

Each phase is a few small commits by area, like Accessibility-plan.md. Mark items ✅ when done, as there.

0. **Make the existing audit run** (no new coverage)
   1. Run `AccessibilityAuditTests` in Xcode once. Record what it finds, fix real issues, and put false positives into F6 with reasons.
   2. F3 reset and seed hook (demo account only), in the shared `DEBUG` hooks file. ✅ (not run yet)
   3. F2 base class, with `AccessibilityAuditTests` moved onto it and seeded with the demo account instead of signing in to a stubbed Hamburg account. ✅ (not run yet)
   4. F4 `BTLBAccessibilityUITests.xctestplan` with the German configuration, added to the `BTLBUITests` scheme. ✅ (not run yet)
1. **High: identifiers, audits on every screen, the main assertions**
   1. The `AccessibilityIdentifiers` package with the shared enum, linked by the app, the feature packages and `BTLBUITests` (F1). Move the existing identifiers to the dotted style. ✅ (not built in Xcode yet; the package's own tests pass with `swift test`)
   2. F1 identifiers for the Accounts tab, loan detail and sign-in, and F8 for those page objects. Keep `BTLBUITests` passing. ✅ (not run yet)
   3. T-A1, T-A3, T-A5 (success path with `demo`/`demo`), T-A6. ✅ U and VO (not run yet), DT with step 5.
   4. F7 search stub and F11 notification stub. F1 and F8 for Bookmarks, Search and More (✅ done with step 1.2, not run yet). Then T-B1, T-S1, T-S2, T-S3, T-M2. ✅ U and VO (not run yet), DT with step 5.
   5. F5 and the Accessibility XXXL configuration, and the hittable-after-scrolling checks for all of the above.
2. **Medium: settings matrix and remaining screens**
   1. F5 trait override hook, F6 (known-issue tracking), F10 (sign-in failure, error and slow stubs), F12 (recommender stub).
   2. The XL, Dark, Contrast + Bold and Contrast + Bold Dark configurations.
   3. T-A2, T-A5 failure and error screens, T-A7, T-B2, T-S4, T-M1, T-M3.
   4. V1 spike, then the Voice Control tests or F9.
3. **Low: guards and polish**
   1. Reduce Motion (and Reduce Transparency if `simctl` works), and iPad if wanted.
   2. T-A4, T-M4.
   3. A short section in the README on how to run the accessibility plan locally and in which configuration.
4. **Confirm on a device**: the remaining manual Phase 4 checklist in Accessibility-plan.md, then C11 (App Store Accessibility Nutrition Labels). Use the results of the matrix as evidence for Larger Text, Dark Interface and Sufficient Contrast.

## Decisions

The repository owner answered the open questions of the first draft:

1. **Identifier style and location.** Dotted identifiers, for example `accounts.list.item`. Production code and tests share one Swift enum, `AccessibilityIdentifier`, in a new package `Packages/AccessibilityIdentifiers` with no dependencies, which the app, the feature packages and `BTLBUITests` link (F1).
2. **App test hooks.** `DEBUG`-only hooks in the app are fine: one to reset and seed the demo account (F3), and one to force Increase Contrast and Bold Text (F5).
3. **AI recommender.** It gets a stub for testing, so its screens are audited in UI tests (F12, T-B2), even though the real recommender is hidden in the simulator.
4. **Notifications in UI tests.** Notification authorization is mockable (F11), so the tests show the threshold slider without the system prompt.
5. **CI.** Out of scope for now. The plan has no CI or Xcode Cloud work and no runtime budgets.
6. **Test data.** Only the demo account (`demo`/`demo`, `DemoAccount.swift`). No responses from the live Hamburg catalogue, and nothing recorded against live services. Everything else is mocked or stubbed: search (F7), failed sign-in and server errors (F10), notifications (F11) and the recommender (F12). The 2024 search recordings stay for the existing `BTLBUITests` tests only and aren't re-recorded.
7. **Languages.** German only. The test plan has a single language configuration, `de`/`DE`. No English, other app languages, pseudolanguages or right-to-left runs.

## Risks

1. **`AccessibilityAuditTests` has never run.** Its first run may show many findings, in system UI as well. Phase 0 may take longer than it looks.
2. **Stubs can drift from the real services.** The search and sign-in stubs are made up, so a change in what the real catalogue returns won't show up in these tests. They test the app's accessibility, not its parsing, which the unit tests cover.
3. **`DEBUG` hooks grow.** F3, F5, F7, F10, F11 and F12 add several launch keys. Keeping them in one file, behind `#if DEBUG` and one `BTLB_UI_TEST_` prefix, keeps them out of release builds and easy to review.
