# 12. Localisation: English and German first, four more languages later

Date: 2026-12-02

## Status

Accepted

## Context

The iOS app is localised in English (source), German, Spanish, French, Turkish and Ukrainian (`Localizable.xcstrings`, `StringTables/*.xcstrings`, the packages' own catalogues, `AppIntents.xcstrings`, `AppShortcuts.xcstrings`). Many texts (error messages, About, privacy, notification texts) should read the same on both platforms. All libraries BTLB supports are in Germany, so English and German reach almost everyone who can use the app. The person decided to start with English and German and add the other four languages later.

## Decision

- Android uses standard resources: `values/strings.xml` (English) and `values-de`, with `plurals` for counts, and `locales_config.xml` for per-app language selection.
- From Step 1 on, every step adds its strings in **English and German** before it reaches testers. Android-only texts are translated in the same pull request.
- **Spanish, French, Turkish and Ukrainian** (`values-es`, `values-fr`, `values-tr`, `values-uk`) are added together in Step 15, in Milestone 5 of the plan, when every screen of the port exists. Each text is then translated once instead of step by step, and the four languages arrive complete rather than with gaps. From then on, every step adds its strings in all six languages.
- A script in `android/tools/` (Node, which reads JSON easily) imports chosen keys from the iOS `.xcstrings` catalogues into Android resources, mapping iOS keys to Android resource names and `%@` to `%s`/`%1$s`. It imports English and German from Step 1 and the other four languages in Step 15. The iOS catalogues stay the iOS source; the script never writes to them.
- `locales_config.xml`, the Play store listing and release notes cover the languages the app has at that time: English and German until Step 15, all six after.

## Consequences

- Wording stays consistent with iOS without editing iOS files.
- The script maintains a key map in `android/tools/`; texts that differ by platform (for example "Siri" versus "shortcuts") get Android-specific keys.
- Until Milestone 5, people whose phones are set to Spanish, French, Turkish or Ukrainian see BTLB in English.
- Steps before 15 stay smaller: two languages to write and check instead of six.

## Alternatives considered

- **All six languages from Step 1:** parity with iOS from the start, but every step costs four more translations and checks, and texts that change during the port would be translated several times.
- **Each of the four languages in a different milestone:** spreads the work, but leaves the store listing and the app partly translated for longer.
- **Generating `strings.xml` from the iOS catalogues on every build:** couples the Android build to iOS file structure and makes Android-specific wording awkward.
- **A translation service (Crowdin, Weblate):** useful later for both platforms, a bigger change than the port needs.
