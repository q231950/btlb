# 16. What lives in paper and what in the app

Date: 2026-12-02

## Status

Proposed

## Context

Rule for the port: all communication with libraries and other backends goes through paper, and Android never re-implements what paper does. The iOS app, however, also has logic outside paper that Android needs: the demo account (`LibraryCore/DemoAccount.swift`, checked before paper is called), due status, notification rules, the bibliography mapper and RIS, Text and Markdown writers, currency formatting, and a recommender client for neoneon.dev with App Attest (`Bookmarks/AI/Neoneon/`). It also re-implements one paper method, `Library::search_api()` (`resolvedSearchApi` in `PaperMapper.swift`).

## Decision

- **Network communication is in paper, always.** Libraries already are. The neoneon.dev recommender, which is network communication the iOS app does in Swift, gets a client in paper for Step 11, with the platform attestation (App Attest, Play Integrity) supplied through a uniffi callback interface. The iOS app may keep its Swift client; nothing forces it to switch.
- **Paper logic that apps re-implement moves into paper** as exports, starting with `library_search_api` (Step 0).
- **App logic without network access is ported to Kotlin**: due status, reminder planning, bibliography mapping and export writers, formatting, avatars and names, and the **demo account**. The ports keep the iOS behaviour and port the iOS tests, so the two apps agree.
- When the Android port finds a bug in shared behaviour, the fix goes into paper if it is paper's, and is reported to the iOS side if it is in iOS app logic.

## Consequences

- Kotlin never talks to a library or to neoneon.dev directly.
- Some pure logic exists twice (Swift and Kotlin), kept in step by shared test cases.
- Moving the demo account or the export writers into paper later would remove that duplication, but changes the iOS app (plan, open question 13).

## Alternatives considered

- **Put all shared logic into paper now:** less duplication, but makes the port depend on iOS refactoring that another agent and the person would have to agree to and test on a Mac.
- **Write the recommender client in Kotlin:** quicker for Android, but breaks the rule that backend communication lives in paper.
