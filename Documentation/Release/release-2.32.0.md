# BTLB 2.32.0 – Release and App Review information

First draft. Everything needed to submit BTLB 2.32.0 to App Store Connect and App Review, in one place.
Facts come from `origin/main` (`267d564`). Anything that couldn't be checked in the repository is
marked **Assumption**, **Check** or **TODO**.

> **Assumption:** 2.31.0 has been built from tag `v2.31.0rc1` (`9abc9d1`, 29 Nov 2026). There is no
> `v2.31.0` tag. Whether 2.31.0 was released to the App Store could not be checked here.
> **TODO:** confirm in App Store Connect.

> **TODO:** RIS export (PR #49, branch `citavi-export-plan`) is planned for this version but is
> **not yet merged**. It replaces the Zotero export and also edits `release-2.31.0.md`. Once it is
> merged, add it to sections 1 and 2 and to the changelog.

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

Only one commit is on `main` after `v2.31.0rc1`:

| Change | PR | User-facing? |
|---|---|---|
| `Documentation/Accessibility-plan.md`: plan for accessibility work | #53 | No, docs only |

So at the moment there is **no user-facing change** on `main` in 2.32.0 beyond the version number.
The accessibility fixes are on other branches and are not described here until they are on `main`.
`Changelog.md` has no 2.32.0 section yet for the same reason.

**TODO:** list the user-facing changes once they are merged (RIS export, #49; accessibility work).

---

## 2. App Store "What's New" texts

**TODO:** write the texts (en, de, es, fr, tr, uk) once the user-facing changes are known, and add
the same bullets and texts to `Changelog.md` under `### 2.32.0`. Follow the format of
`release-2.31.0.md` section 2. The Spanish, French, Turkish and Ukrainian texts need a check by a
native speaker.

---

## 3. App Review information

- Sign-in: demo account `demo` / `demo`, unchanged from 2.31.0 (see `release-2.31.0.md` section 3).
- **TODO:** review notes for the new features.

## 4. Privacy and the App Privacy questionnaire

No change known so far. **TODO:** re-check once the 2.32.0 features are merged (see
`release-2.31.0.md` section 4 for the open points carried over).

## 5. Other submission checks

- **TODO:** minimum iOS (26.0 in 2.31.0), `BTLB-Info.plist` changes, localized strings, export
  compliance, screenshots.

---

## 6. Pre-submission checklist

- [ ] Merge the planned features (RIS export, #49; others) into `main`
- [ ] Archive 2.32.0 with Xcode Cloud from `main`; check the version is 2.32.0 and note the build number
- [ ] Tag the release (e.g. `v2.32.0`)
- [ ] TODO: test checklist and results (TestFlight on a real iOS 26 device)
- [ ] TODO: native-speaker check of es / fr / tr / uk What's New texts
- [ ] TODO: paste What's New for every language in App Store Connect
- [ ] TODO: App Review Information and review notes
- [ ] TODO: App Privacy answers and privacy policy URL still match

## 7. Open questions and risks

TODO. Open points from 2.31.0 (`release-2.31.0.md` section 7) carry over unless fixed.

Not verified here: building or running the app or tests (no Xcode), the Xcode Cloud workflow, and
App Store Connect state.
