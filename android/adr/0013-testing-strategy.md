# 13. Testing strategy

Date: 2026-12-02

## Status

Proposed

## Context

Every step of the plan goes to testers and every milestone to production (ADR 0015), so tests have to cover each increment. paper is tested in its own repository with `cargo test` and HTML, JSON and XML fixtures. The iOS app has XCTest unit tests in its packages and `BTLBTests`, and UI and accessibility audit tests in `BTLBUITests`. paper's network calls go to the real library servers and can't be redirected from the app.

## Decision

- **paper's behaviour is tested in paper** (fixtures, `cargo test`). The Android app doesn't re-test scraping.
- **Unit tests (JVM, JUnit, kotlinx-coroutines-test, Turbine):** pure logic in `core/model` (due status, reminder planner, export writers, mappers), view models, repositories with an in-memory Room database (Robolectric) and a fake `PaperGateway` from `core/testing`. Where iOS has tests for the same logic (`DueStatus`, `NotificationSchedulerTests`, `RISWriterTests`, `BibliographicRecordMapperTests`, `BibliographyFormatterTests`, `AccountTemplateTests`), the cases are ported with the same expectations.
- **Binding tests (JVM):** load the host build of `libpaper` and exercise calls that need no network (`LibraryList`, `library_search_api`, availability status, errors for bad input), so a binding or mapping break is caught without an emulator.
- **Compose UI tests:** screens with fake gateways, including Compose's accessibility checks; run on Robolectric with the unit tests and on the emulator for the instrumented suite.
- **Instrumented tests (emulator):** start-up with the real `.so` on x86_64, demo account sign-in, Room migrations, WorkManager with `WorkManagerTestInitHelper`, Glance widget tests.
- **Screenshot tests** (Compose Preview Screenshot Testing or Roborazzi) are optional and introduced when the visual design settles.
- **Manual checks per step:** real device, demo account, real accounts where testers have them, TalkBack, font scale 200 %, dark theme (see "How a step ships" and "How a milestone ships" in the plan).
- Coverage is not a gate; every bug fix comes with a test.
- All of these run locally, by the person; there is no Android CI (ADR 0014).

## Consequences

- Automated tests never sign in to real libraries, so they are stable and don't need credentials.
- Real-library regressions surface in paper's fixtures or in manual smoke tests.
- Emulator tests are the slowest part of a test run and are kept to what needs a device.

## Alternatives considered

- **End-to-end tests against real libraries:** need real accounts in the tests and are flaky; left to manual checks.
- **A paper "fake library" mode for tests:** possible later, but changes paper for both apps. The demo account stays in the app (ADR 0016).
