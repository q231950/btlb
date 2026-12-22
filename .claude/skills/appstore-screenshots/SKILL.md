---
name: appstore-screenshots
description: Records App Store screenshots of BTLB on the simulators Apple currently asks for (iPhone 6.9", iPad 13"), either with the BTLBUITests snapshot tests or by launching the Debug app with the demo account through the UI test hooks, then collects the PNGs into the "AppStore Screenshots" folder and prints a table of device and output directory.
---

# App Store Screenshots (BTLB)

Record the App Store screenshots of BTLB (bundle id `com.elbedev.sync`) on every required
simulator, collect the PNGs, and report where they landed. Run everything from the repository
root (`BTLB.xcworkspace` lives there).

Two routes exist. Ask the user which one they want if it is not clear; route A is the one the
repository already has, route B is the one that needs no network and no library card.

| Route | Drives | Data | Output |
|---|---|---|---|
| A. UI tests | `BTLBUITests/BTLBUITests.swift` snapshot tests (`testChargesSnapshot`, `testSearchSnapshot`, `testSearchDetailSnapshot`, `testLoans`, `test_renewal`) via `ScreenshotStorage` | StubbornNetwork recordings in `BTLBUITests/Stubs` (recorded against Bücherhallen Hamburg in 2024) | PNGs written straight to `Screenshots/<size>/` (`SCREENSHOT_DIR` = `$(PROJECT_DIR)/Screenshots`) |
| B. Demo launch | The Debug app, launched with the `DEBUG`-only hooks of `UITestHooks.swift`, captured with `simctl io screenshot` | Demo account (`demo`/`demo`), its loans and charges, stubbed search, no network | PNGs where you tell `simctl` to put them |

## Devices

Apple's page is the authority:
https://developer.apple.com/help/app-store-connect/reference/screenshot-specifications/
Check it before a release, since the required sizes change with new devices. At the time this
skill was written the expectation was:

| App Store slot | Pixels (portrait) | Simulator name to look for | Output folder under `AppStore Screenshots/` |
|---|---|---|---|
| iPhone 6.9" | 1320x2868 (also accepted: 1290x2796, 1260x2736) | iPhone 17 Pro Max | `6.9 iPhone 17 Pro Max` |
| iPad 13" | 2064x2752 (also accepted: 2048x2732) | iPad Pro 13-inch (M4) or (M5) | `13 inch iPad Pro` |

Smaller iPhone sizes (6.5", 5.5") are only needed if the 6.9" set is missing; the older folders
(`6.5 iPhone 14 Plus`, `5.5 iPhone 8 Plus`, `12.9 inch iPad Pro 2nd gen`/`6th gen`) are from
2023 and stay as they are.

Before the first run, list what is installed:

```bash
xcrun simctl list devices available
```

Use the simulator names exactly as listed. If none of the above exists, or the name differs
(for example a newer iPhone Pro Max), stop and tell the user which names are available.
Do not substitute silently: the pixel size decides which App Store slot the PNGs fit. After a
first capture, confirm the size of one PNG (`sips -g pixelWidth -g pixelHeight <file>`) against
the table.

`fastlane/Snapfile` and `Snapfile` still list old devices (iPhone 8 Plus, iPhone 13 Pro Max,
iPad Pro 12.9" 5th generation). Do not rely on `fastlane snapshot` for the new sizes without
updating them first.

## Route A: UI tests

The tests run in German (`BTLBUITests.xctestplan`, configuration "German") in landscape on iPad,
and write `<name>.png` into `Screenshots/<size>/`, where `<size>` comes from `ScreenshotSize`
in `BTLBUITests/BTLBUITests.swift`. That enum only knows 6.7", 6.5", 5.5" and iPad 12.9"; on a
6.9" iPhone or a 13" iPad the size is `invalid` and the test logs
"Invalid device for a snapshot". Add the new pixel sizes to `ScreenshotSize` (and its
`init(width:height:)`) before recording on them, and tell the user you did.

1. Build once for testing so the devices share the build:

   ```bash
   xcodebuild build-for-testing \
     -workspace BTLB.xcworkspace \
     -scheme BTLBUITests \
     -destination 'platform=iOS Simulator,name=<iPhone simulator>'
   ```

2. Run the snapshot tests on each device, one after the other (the tests write into the same
   `Screenshots` folder, so do not run them in parallel):

   ```bash
   xcodebuild test-without-building \
     -workspace BTLB.xcworkspace \
     -scheme BTLBUITests \
     -destination 'platform=iOS Simulator,name=<simulator>' \
     -only-testing:BTLBUITests/BTLBUITests \
     -resultBundlePath /tmp/btlb-screenshots-<device>.xcresult
   ```

   Delete the old result bundle first (`rm -rf`), or `xcresulttool` reads stale data.
   Use the default test plan, which sets `PROJECT_DIR`; the accessibility plan
   (`BTLBAccessibilityUITests`) records no screenshots.

3. Move the PNGs from `Screenshots/<size>/` into the matching folder under
   `AppStore Screenshots/` (see Output below).

If a snapshot test fails because a request is not in the recordings (`.strict` matching), the
2024 recordings no longer match the app. Report it; do not re-record them without being asked.

## Route B: demo launch with the UI test hooks

Debug builds read these launch environment keys (`UITestHooks.swift`, keys in
`Packages/AccessibilityIdentifiers/.../UITestLaunch.swift`). `simctl launch` passes variables
that start with `SIMCTL_CHILD_` to the app with the prefix removed.

| Key | Value | Effect |
|---|---|---|
| `BTLB_UI_TEST_RESET` | `YES` | Deletes the store, the settings, search history and the stored demo password |
| `BTLB_UI_TEST_SEED` | `demo` | Adds the active demo account with loans and charges, no library is reached (`demo-inactive` adds it deactivated) |
| `BTLB_UI_TEST_SEARCH` | `stub` | Searches made-up results (any term gives 30 results; `Nichts` gives none; `Fehler` fails) |
| `BTLB_UI_TEST_NOTIFICATIONS` | `authorized` | Reports notifications as allowed, so no system prompt appears |
| `BTLB_UI_TEST_RECOMMENDER` | `stub` | Makes the AI recommender available in the simulator |

Look at `UITestLaunch.swift` for the current list before relying on this table.

For each simulator:

```bash
SIM="<simulator name>"
xcrun simctl boot "$SIM" 2>/dev/null || true
open -a Simulator

# Debug build, so the hooks exist
xcodebuild build \
  -workspace BTLB.xcworkspace -scheme BTLB -configuration Debug \
  -destination "platform=iOS Simulator,name=$SIM" \
  -derivedDataPath /tmp/btlb-derived

xcrun simctl install "$SIM" /tmp/btlb-derived/Build/Products/Debug-iphonesimulator/BTLB.app

# A clean status bar (9:41, full battery)
xcrun simctl status_bar "$SIM" override --time 9:41 --batteryState charged --batteryLevel 100 \
  --cellularMode active --cellularBars 4 --wifiBars 3

# Launch with a fresh demo account
SIMCTL_CHILD_BTLB_UI_TEST_RESET=YES \
SIMCTL_CHILD_BTLB_UI_TEST_SEED=demo \
SIMCTL_CHILD_BTLB_UI_TEST_SEARCH=stub \
SIMCTL_CHILD_BTLB_UI_TEST_NOTIFICATIONS=authorized \
  xcrun simctl launch --terminate-running-process "$SIM" com.elbedev.sync
```

Then capture each screen with `xcrun simctl io "$SIM" screenshot "<file>.png"`. `simctl` cannot
tap, so navigating to the screens (loans, loan detail, charges, search, search result detail)
is manual, or done by a UI test; ask the user to do it, or to name the screens. The keys
only take effect on a launch; relaunch with `RESET` and `SEED` to start over. Set the simulator
to German (`Settings > General > Language & Region`) if the German screenshots are wanted.
When done, undo the status bar override: `xcrun simctl status_bar "$SIM" clear`.

The demo account is made up; it never reaches a library, and a Release build ignores the keys.
Never use a real library card in a screenshot.

## Output

Final PNGs go to the existing folder layout, one folder per slot, plus the app version
(as in `AppStore Screenshots/6.5 iPhone 14 Plus/2.20.0`):

```
AppStore Screenshots/<slot folder>/<version>/<screen>.png
```

Take the version from `MARKETING_VERSION`, or ask the user. Do not overwrite or delete existing
folders. Do not `git add` the new files unless asked; the PNGs are large.

## Results table

When finished, print a Markdown table with absolute paths:

| App Store slot | Device | Screenshots |
|---|---|---|
| iPhone 6.9" | (simulator used) | `/absolute/path/...` |
| iPad 13" | (simulator used) | `/absolute/path/...` |

Include the pixel size of one PNG per row, and the number of PNGs. If a run failed for a
device, put the error in that row instead of a path.

## Error handling

- If `xcodebuild` exits non-zero, report the device and the last 20 lines of output, and
  carry on with the other devices.
- "Invalid device for a snapshot" in the test log: `ScreenshotSize` does not know the
  simulator's pixel size (see Route A).
- No PNGs in `Screenshots/<size>/`: `SCREENSHOT_DIR` was empty, probably because the test plan
  was not the default `BTLBUITests` plan (it sets `PROJECT_DIR`).
- The app shows the accounts list with no account on a route B launch: the app is a Release
  build, or the keys lack the `SIMCTL_CHILD_` prefix.
- `xcodebuild` is only available on macOS with Xcode. If it is not there, say so; do not guess
  at the results.
