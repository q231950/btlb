# 16. What lives in paper and what in the app

Date: 2026-12-02

## Status

Accepted

## Context

Rule for the port: all communication with libraries and other backends goes through paper, and Android never re-implements what paper does. The iOS app, however, also has logic outside paper that Android needs: the demo account (`LibraryCore/DemoAccount.swift`, checked before paper is called), due status, notification rules, the bibliography mapper and RIS, Text and Markdown writers, currency formatting, a recommender client for neoneon.dev with App Attest (`Bookmarks/AI/Neoneon/`), and the registration of the push token with neoneon (`Utilities/Notifications/PushNotificationManager.swift`). It also re-implements one paper method, `Library::search_api()` (`resolvedSearchApi` in `PaperMapper.swift`).

The person decided that the demo account is rewritten in Kotlin in the app and not moved into paper, and that neoneon (q231950/neoneon) serves Android too: FCM push refresh and Play Integrity for the recommender.

## Decision

- **Network communication is in paper, always.** Libraries already are. The two neoneon services the iOS app talks to in Swift get clients in paper for Android:
  - the recommender (Step 11), with the platform attestation (App Attest, Play Integrity) supplied through a uniffi callback interface;
  - push token registration (Step 12), with the platform (`apns` or `fcm`) as a parameter.
  The iOS app may keep its Swift clients; nothing forces it to switch. Both clients need matching server work in neoneon (Play Integrity verification, FCM sending), which is outside this repository and blocks the two steps.
- **Paper logic that apps re-implement moves into paper** as exports, starting with `library_search_api` (Step 0).
- **App logic without network access is ported to Kotlin**: due status, reminder planning, bibliography mapping and export writers, formatting, avatars and names, and the **demo account** (`demo`/`demo` at any library, made-up loans and charges, checked before paper is called, as on iOS). The ports keep the iOS behaviour and port the iOS tests, so the two apps agree.
- Every paper change keeps the iOS app building and passing its tests (ADR 0005).
- When the Android port finds a bug in shared behaviour, the fix goes into paper if it is paper's, and is reported to the iOS side if it is in iOS app logic.

## Consequences

- Kotlin never talks to a library or to neoneon directly.
- Some pure logic exists twice (Swift and Kotlin), the demo account included, kept in step by shared test cases.
- Reviewers on Play and anyone without a library card can try the Android app with the demo account.

## Alternatives considered

- **Put all shared logic into paper now:** less duplication, but makes the port depend on iOS refactoring that another agent and the person would have to agree to and test on a Mac.
- **Demo account in paper:** one implementation for both apps, but changes the iOS app and mixes made-up data into the library layer. Rejected.
- **Write the neoneon clients in Kotlin:** quicker for Android, but breaks the rule that backend communication lives in paper.
