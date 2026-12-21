# BTLB 2.32.0 – Release and App Review information

First draft. Everything needed to submit BTLB 2.32.0 to App Store Connect and App Review, in one place.
Facts come from `origin/main` (`ccc1356`). Anything that couldn't be checked in the repository is
marked **Assumption**, **Check** or **TODO**.

> **Assumption:** 2.31.0 has been built from tag `v2.31.0rc1` (`9abc9d1`, 29 Nov 2026). There is no
> `v2.31.0` tag. Whether 2.31.0 was released to the App Store could not be checked here.
> **TODO:** confirm in App Store Connect.

---

## 1. Version, build and what's in the release

### Version and build

| | Value | Where |
|---|---|---|
| App | BTLB, bundle ID `com.elbedev.sync`, App Store ID `383008918` | `BTLB.xcodeproj`, `BTLBSettings` |
| Version (`CFBundleShortVersionString`) | **2.32.0** | `Release.xcconfig` → `MARKETING_VERSION` |
| Build (`CFBundleVersion`) | **1** in the repository (unchanged, as in the 2.31.0 bump) | `Release.xcconfig` → `CURRENT_PROJECT_VERSION` |
| Previous release | 2.31.0, from tag `v2.31.0rc1` (`9abc9d1`) – **Assumption** | `git tag` |

`Debug.xcconfig` keeps its own placeholder version (1.2.3). Builds are made by Xcode Cloud, which
**Assumption** sets the build number of distributed archives. **TODO:** note the build number
after archiving, and tag the release (e.g. `v2.32.0`).

### What's in the release (since `v2.31.0rc1`)

Facts from `origin/main` (`ccc1356`, 3 Dec 2026).

| Change | PR | User-facing? |
|---|---|---|
| Export creates RIS files (Citavi, Zotero, other reference managers) instead of Zotero files | #49 | Yes |
| Accounts tab accessibility: due status of every loan, VoiceOver announcements for refresh and renewal results, failed renewal stops spinning, scrollable sign-in sheets | #54 | Yes |
| Fix renewal success count (used for the app review prompt) | #62 | Hardly |
| Accessibility plan, version bump to 2.32.0, Android plan and Android app in `android/` | #53, #61, #72-#74 | No |

The Android work doesn't touch the iOS app.

> **Check:** #49 also changed the 2.31.0 texts (Zotero became RIS). If 2.31.0 was released with the
> Zotero wording, those texts are history; the 2.32.0 texts below say what changed.

---

## 2. App Store "What's New" texts

The texts for en, de, es, fr, tr and uk are in `Changelog.md` under `### 2.32.0`, to be pasted
verbatim. They open with a lead sentence: this release is mostly dedicated to accessibility, for everyone
at the Staatsbibliotheken in Hamburg and Berlin and many other GBV libraries. All are far below the 4000-character limit. The App Store description
(`Documentation/AppStoreDescription/`, en and de) was updated to match: export, VoiceOver and the
libraries where signing in works.

> **The Spanish, French, Turkish and Ukrainian texts need a check by a native speaker.**

---

## 3. App Review information

- Sign-in: demo account `demo` / `demo`, unchanged from 2.31.0 (see `release-2.31.0.md` section 3).
- Review notes: the new features are accessibility changes without new screens; the 2.31.0 notes for the export (RIS) still apply.

## 4. Privacy and the App Privacy questionnaire

No change known so far. **TODO:** re-check once the 2.32.0 features are merged (see
`release-2.31.0.md` section 4 for the open points carried over).

## 5. Other submission checks

- **TODO:** minimum iOS (26.0 in 2.31.0), `BTLB-Info.plist` changes, localized strings, export
  compliance, screenshots.

---

## 6. Pre-submission checklist

- [x] Features merged into `main` (RIS export #49, accessibility #54)
- [ ] Archive 2.32.0 with Xcode Cloud from `main`; check the version is 2.32.0 and note the build number
- [ ] Tag the release (e.g. `v2.32.0`)
- [ ] TODO: test checklist and results (TestFlight on a real iOS 26 device)
- [ ] Native-speaker check of es / fr / tr / uk What's New texts
- [ ] Paste What's New for every language in App Store Connect
- [ ] TODO: App Review Information and review notes
- [ ] TODO: App Privacy answers and privacy policy URL still match

## 7. Open questions and risks

TODO. Open points from 2.31.0 (`release-2.31.0.md` section 7) carry over unless fixed.

Not verified here: building or running the app or tests (no Xcode), the Xcode Cloud workflow, and
App Store Connect state.
