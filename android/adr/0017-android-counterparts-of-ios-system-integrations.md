# 17. Android counterparts of iOS system integrations

Date: 2026-12-02

## Status

Proposed

## Context

Much of the iOS app's value lies outside its screens: WidgetKit widgets (lock screen and home screen), App Intents and App Shortcuts (renew and search by Siri), Spotlight indexing of loans, the `btlb://search` URL scheme, an alternate app icon, the StoreKit review prompt, the share sheet, haptics, and Safari view controllers. Android has different, not always equivalent, mechanisms.

## Decision

| iOS | Android |
|---|---|
| WidgetKit home screen widgets (small, medium, large, extra large) | Jetpack Glance app widgets with responsive sizes |
| WidgetKit lock screen widgets | Not ported: Android phones have no lock screen widgets |
| App Intents "Renew items", App Shortcuts phrases, Siri tip | Static launcher shortcuts ("Renew items", "Search"), a renew-several screen, notification and widget actions, a hint card |
| `PerformSearchIntent`, `SearchIntent` | Launcher shortcut and `btlb://search?query=` deep link |
| Core Spotlight | AppSearch platform storage where available (API 31+), otherwise nothing |
| URL scheme `btlb://search` | Intent filter for `btlb://search` |
| Alternate app icon | `activity-alias` per icon, switched with `PackageManager` |
| StoreKit review prompt, App Store link | Play In-App Review API, Play Store link |
| Share sheet with `Transferable` files | `ACTION_SEND` with `FileProvider` |
| Haptic feedback | Compose `LocalHapticFeedback` / `View.performHapticFeedback` |
| Safari view controller | Custom Tabs |
| Mail composer | `ACTION_SENDTO` `mailto:` |
| App group shared container | Not needed: widgets run in the app's process |
| Silent push refresh | WorkManager (ADR 0009) |

Voice assistant integration (Google Assistant App Actions, Gemini) is not part of the port: Google's assistant integrations are in transition, and the launcher shortcuts plus deep links are the stable base any future integration builds on.

## Consequences

- People get the same jobs done (see when the next loan is due, renew without opening the loan, search quickly), with the means Android offers.
- Two iOS features have no counterpart and are listed as not ported in the plan's coverage table: lock screen widgets and voice phrases.

## Alternatives considered

- **App Actions with `shortcuts.xml` capabilities:** closest to Siri phrases, but their future with Gemini is unclear; can be added on top of the static shortcuts later.
- **Skipping device search entirely:** possible (plan, open question 9); AppSearch is cheap to add and harmless where unsupported.
