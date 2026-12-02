# 12. Localisation in six languages

Date: 2026-12-02

## Status

Proposed

## Context

The iOS app is localised in English (source), German, Spanish, French, Turkish and Ukrainian (`Localizable.xcstrings`, `StringTables/*.xcstrings`, the packages' own catalogues, `AppIntents.xcstrings`, `AppShortcuts.xcstrings`). Many texts (error messages, About, privacy, notification texts) should read the same on both platforms.

## Decision

- Android uses standard resources: `values/strings.xml` (English) and `values-de`, `values-es`, `values-fr`, `values-tr`, `values-uk`, with `plurals` for counts, and `locales_config.xml` for per-app language selection.
- A script in `android/tools/` (Node, which reads JSON easily) imports chosen keys from the iOS `.xcstrings` catalogues into Android resources once per step, mapping iOS keys to Android resource names and `%@` to `%s`/`%1$s`. The iOS catalogues stay the iOS source; the script never writes to them.
- Every step adds its strings in all six languages before it ships (plan, open question 10). Android-only texts are translated in the same pull request.
- Play store listing and release notes in the same six languages.

## Consequences

- Wording stays consistent with iOS without editing iOS files.
- The script maintains a key map in `android/tools/`; texts that differ by platform (for example "Siri" versus "shortcuts") get Android-specific keys.

## Alternatives considered

- **Generating `strings.xml` from the iOS catalogues on every build:** couples the Android build to iOS file structure and makes Android-specific wording awkward.
- **A translation service (Crowdin, Weblate):** useful later for both platforms, a bigger change than the port needs.
