# 15. Distribution through Google Play, one production release per milestone

Date: 2026-12-02

## Status

Accepted

## Context

The port is built in small steps, and the person wants every step in testers' hands but doesn't want a public release for each one. The plan groups the steps into milestones (see "Milestones" in [`../PLAN.md`](../PLAN.md)). Google Play requires an app bundle signed with an upload key (Play App Signing), a store listing, a privacy policy URL, the Data safety form, content rating, a target SDK that is recent enough, and, for apps with a login, credentials for the reviewers. Personal developer accounts created since November 2023 must run a closed test with at least 12 testers who stay opted in for 14 days before they can apply for production access. Google closes developer accounts that have been inactive for a long time.

## Decision

- Distribution only through Google Play, with Play App Signing. The upload key is kept outside the repository (the person's password manager); release bundles are built and signed locally by the person, as there is no Android CI (ADR 0014).
- **Account:** the person's personal developer account. If Google hasn't closed the existing one for inactivity, it is reused; otherwise a new personal account is opened.
- **Closed test before the first production release:** planned in any case, because a new account needs it and it is a useful test anyway. A closed testing track with at least 12 testers starts as soon as Step 1 has passed internal testing, so the 14 days run while Steps 2 to 5 are built. Production access is requested once the 14 days are over.
- **Steps go to testers:** each step (and each fix in between) is uploaded to the **internal testing** track and, once checked there, promoted to **closed testing**. Steps don't get a public release of their own.
- **Milestones go to production:** the last build of a milestone, once it has been on closed testing and meets the milestone's criteria in the plan, is promoted to **production with a staged rollout** (for example 10 %, 50 %, 100 % over a few days), halted if crashes, ANRs or reports rise.
- **Versions:** `versionCode` increases with every upload. `versionName` is the version of the milestone being built: 1.0.0 for Milestone 1, 1.1.0 for Milestone 2, and so on, with patch versions for production fixes. Testing builds carry a suffix, for example `1.1.0-beta.3`. Tags: `android-vX.Y.Z-beta.N` for testing builds, `android-vX.Y.Z` for the milestone release.
- Reviewers use the demo account (`demo`/`demo`), entered in the App access section.
- Data safety: no data collected or shared by the app's developer; library credentials are sent only to the library through paper. Revisit for Milestone 4: the FCM token goes to neoneon for push refresh (Step 12) and bookmark titles go to neoneon for recommendations (Step 11).
- Store listing, screenshots and release notes in the app's languages: English and German, and from Milestone 5 also Spanish, French, Turkish and Ukrainian (ADR 0012).

## Consequences

- People get fewer, larger public updates, each a coherent set of features; testers see every step.
- A production release can be rolled back by halting the rollout; a step that turns out wrong in testing never reaches the public.
- The closed test delays the first production release by at least 14 days after Step 1, which Milestone 1's remaining steps absorb.
- Other stores (F-Droid) are not covered; F-Droid would also need reproducible builds of the Rust library.

## Alternatives considered

- **A production release after every step** (the earlier proposal): fastest feedback, but every small step needs store texts, review and a rollout, and the first public version would do very little (sign in to one account, no reminders).
- **Firebase App Distribution for testing builds:** another tool; Play's testing tracks do the same and are the path to production anyway.
- **An organisation developer account:** avoids the closed-test requirement, but needs an organisation with a D-U-N-S number, more than an app published by one person needs.
- **F-Droid:** good fit for an open-source app without tracking, but a later decision.
