# 17. Android counterparts of iOS system integrations

Date: 2026-12-02

## Status

Accepted

## Context

Much of the iOS app's value lies outside its screens: WidgetKit widgets (lock screen and home screen), App Intents and App Shortcuts (renew and search by Siri), Spotlight indexing of loans, the `btlb://search` URL scheme, an alternate app icon, the StoreKit review prompt, the share sheet, haptics, Safari view controllers, silent pushes from neoneon, and App Attest for the recommender. Android has different, not always equivalent, mechanisms.

## Decision

| iOS | Android |
|---|---|
| WidgetKit home screen widgets (small, medium, large, extra large) | Jetpack Glance app widgets with responsive sizes |
| WidgetKit lock screen widgets | Not ported: Android phones have no lock screen widgets |
| App Intents "Renew items", App Shortcuts phrases, Siri tip | Static launcher shortcuts ("Renew items", "Search"), a renew-several screen, notification and widget actions, a hint card |
| `PerformSearchIntent`, `SearchIntent` | Launcher shortcut and `btlb://search?query=` deep link |
| Core Spotlight | AppSearch platform storage (API 31+, see ADR 0011 on minSdk), in its own step (Step 14) |
| URL scheme `btlb://search` | Intent filter for `btlb://search` |
| Alternate app icon | `activity-alias` per icon, switched with `PackageManager` |
| StoreKit review prompt, App Store link | Play In-App Review API, Play Store link |
| Share sheet with `Transferable` files | `ACTION_SEND` with `FileProvider` |
| Haptic feedback | Compose `LocalHapticFeedback` / `View.performHapticFeedback` |
| Safari view controller | Custom Tabs |
| Mail composer | `ACTION_SENDTO` `mailto:` |
| App group shared container | Not needed: widgets run in the app's process |
| Background app refresh | WorkManager, every 12 hours with a morning run (ADR 0009) |
| Silent push refresh: APNs token registered with neoneon | FCM data messages from neoneon; the FCM token is registered with neoneon through paper (ADR 0009, 0016); needs FCM support in neoneon |
| App Attest for the recommender, verified by neoneon | Play Integrity standard requests, verified by neoneon (ADR 0016); needs Play Integrity support in neoneon |

The look follows Android, not iOS: Material 3 components and patterns (top app bars, navigation bar, Material Symbols, snackbars, Android's back behaviour) rather than copies of iOS controls (ADR 0002).

Voice assistant integration (Google Assistant App Actions, Gemini) is not part of the port: Google's assistant integrations are in transition, and the launcher shortcuts plus deep links are the stable base any future integration builds on.

## Consequences

- People get the same jobs done (see when the next loan is due, renew without opening the loan, search quickly, find a loan from the device search), with the means Android offers.
- Two iOS features have no counterpart and are listed as not ported in the plan's coverage table: lock screen widgets and voice phrases.
- Device search is its own step, so launcher shortcuts and renewing several loans (Step 10) don't wait for it. AppSearch results show only on launchers that read it (Pixel, at the time of writing).
- Push refresh and the recommender depend on server work in q231950/neoneon (FCM and Play Integrity), outside this repository.

## Alternatives considered

- **App Actions with `shortcuts.xml` capabilities:** closest to Siri phrases, but their future with Gemini is unclear; can be added on top of the static shortcuts later.
- **Skipping device search:** less work, and few launchers show AppSearch results, but the person wants Spotlight's counterpart; as its own step it holds nothing else up.
- **Device search together with the launcher shortcuts** (the earlier proposal): one step less, but the shortcuts would wait for it.
