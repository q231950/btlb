# BTLB

> synchronise your library account on your iOS device

For the history of the app, from EDSync in 2010 to today, see [about.md](about.md).

## Build the App

**AI recommender**

The recommender runs on neoneon.dev (`q231950/neoneon`, `docs/btlb-recommender-api.md`): the app
sends the titles of the selected bookmarks and gets back up to three recommendations. Requests are
signed with **App Attest**, so the server only serves genuine BTLB installs.

- App Attest doesn't work in the Simulator; the recommender is hidden there. Test on a device.
- Xcode-signed builds attest in Apple's sandbox (the `appattest-environment` entitlement is
  `development`). neoneon accepts those keys only while `APP_ATTEST_ALLOW_DEVELOPMENT=true` is set
  on the server. TestFlight and App Store builds always use production.
- The client lives in `Packages/Bookmarks/Sources/Bookmarks/AI/Neoneon/`. `RecommenderAPI` must
  match the server's contract byte for byte; `NeoneonRecommenderTests` asserts the shared fixture.

**Build the `paper` library**

```shell
# Navigate to the paper directory and install the Rust toolchain
cd Packages/shared/paper
make prepare-apple
```

Whenever the Rust `paper` library is updated:

```shell
cd Packages/shared/paper/paper

# then either build the `Paper` Swift Package to use the Rust `paper` library from iOS during development
make apple

# or include release version of `paper` in the `Paper` Swift Package
make apple-release
```

## Accessibility UI Tests

The accessibility UI tests audit every screen that can be reached offline and check what the audit can't see (labels,
selected states, rows that read as one element, hit targets at large text sizes). The plan behind them, with what is
covered and what isn't, is [Documentation/Accessibility-UI-tests-plan.md](Documentation/Accessibility-UI-tests-plan.md).

- Run the `BTLBUITests` scheme with its second test plan, `BTLBAccessibilityUITests` (Product › Test Plan), on an iPhone
  simulator, or from the command line:
  `xcodebuild test -scheme BTLBUITests -testPlan BTLBAccessibilityUITests -destination 'platform=iOS Simulator,name=iPhone 17'`
  (any iPhone simulator; add `-only-test-configuration German` for one configuration).
- The tests need no network and no library card: the app is reset and seeded with the demo account (`demo`/`demo`) on
  every launch, and search, sign-in failures, notifications and the AI recommender are stubbed by `DEBUG`-only hooks
  (`UITestHooks.swift`). Run them in a `Debug` build.
- Configurations, all in German: `German` (the default), `Accessibility XXXL` (also runs the `testDynamicType…` checks),
  `XL`, `Dark`, `Contrast + Bold`, `Contrast + Bold, Dark` and `Reduce Motion + Transparency`.
- `Reduce Motion + Transparency` needs the simulator's settings, which the tests can't change. Run
  `ci_scripts/simulator_reduce_motion.sh on` before running that configuration on its own, and
  `ci_scripts/simulator_reduce_motion.sh off` afterwards. Without it, its tests are skipped.
- Known false positives of the audits go into `BTLBUITests/KnownAccessibilityIssues.swift`, each with a reason.
- `ci_scripts/lint_input_labels.sh` checks that icon-only buttons have Voice Control input labels, like
  `ci_scripts/lint_tap_gestures.sh` checks for tap gestures. Run both locally.
- Still manual: VoiceOver hints, custom actions, announcements and focus, Voice Control names, Switch Control,
  Differentiate Without Color, Smart Invert, widgets and the Siri dialog (Documentation/Accessibility-plan.md, "Testing").

## App Icon

### Generate new icon set

`bundle exec icongen generate app-icon/appicon-v3-alt-black.pdf Assets.xcassets --type=iphone,ipad`

## App Store Snapshots

`brew install fastlane`

`fastlane snapshot`
