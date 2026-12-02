# 15. Distribution through Google Play, one release per step

Date: 2026-12-02

## Status

Proposed

## Context

The person ships every increment. Google Play requires an app bundle signed with an upload key (Play App Signing), a store listing, a privacy policy URL, the Data safety form, content rating, a target SDK that is recent enough, and, for apps with a login, credentials for the reviewers. New personal developer accounts must run a closed test with at least 12 testers for 14 days before production access.

## Decision

- Distribution only through Google Play, with Play App Signing. The upload key is kept outside the repository (CI secret and the person's password manager).
- Each step from Step 1 on is one release: tag `android-vX.Y.Z`, CI builds and uploads to the **internal testing** track, testers check it, then it is promoted to closed testing and to production with a staged rollout, as far as agreed (plan, open question 4).
- `versionCode` increases with every upload; `versionName` follows semantic versioning starting at 0.1.0 for Step 1 and 1.0.0 when the person calls it complete (proposal: after Step 5).
- Reviewers use the demo account (`demo`/`demo`), entered in the App access section.
- Data safety: no data collected or shared by the app's developer; library credentials are sent only to the library through paper. Revisit for Step 11 (recommender sends bookmark titles to neoneon.dev).
- Store listing, screenshots and release notes in the six app languages.

## Consequences

- Every step has a clear release and can be rolled back by halting the rollout.
- The 12-tester rule may delay the first production release by at least two weeks if the account is a new personal account.
- Other stores (F-Droid) are not covered; F-Droid would also need reproducible builds of the Rust library.

## Alternatives considered

- **Firebase App Distribution for early steps:** another tool; Play's internal track does the same and is the path to production anyway.
- **F-Droid:** good fit for an open-source app without tracking, but a later decision.
