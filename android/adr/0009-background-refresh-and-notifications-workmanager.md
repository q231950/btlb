# 9. Background refresh and notifications with WorkManager

Date: 2026-12-02

## Status

Proposed

## Context

iOS updates accounts in three ways: at launch when the last update is older than 12 hours, through `BGAppRefreshTask` (earliest one hour after the last), and through silent remote pushes of category `refresh` from a push server that receives the APNs token (`PushNotificationManager`). It then schedules local notifications through `NotificationSynchronisation`: reminders on each of the last N days before the due date (N 2 to 7, default 3), "expires today", "expired" daily, renewal success or failure, and "accounts updated". All due-date notifications fire at one preferred hour (default 6). Notification actions renew a loan or refresh accounts.

On Android, `SCHEDULE_EXACT_ALARM` is restricted by Play policy for apps that aren't alarms or calendars, background execution is limited by Doze and standby buckets, and `POST_NOTIFICATIONS` is a runtime permission from Android 13.

## Decision

- **Refresh:** unique periodic `RefreshAccountsWorker` with a network constraint, every 6 hours (plan, open question 7), plus the 12-hour launch rule. It updates all active accounts through the same repository as the UI.
- **Reminders:** a pure `ReminderPlanner` in `core/model` ports the iOS rules. Because every due-date notification fires at the same preferred hour, one unique `ReminderWorker` runs daily at that hour and posts what is due that day. After a refresh, settings change or renewal, the planner runs again, so a loan due today still gets its notification a few minutes later, like iOS's five-minute fallback. No exact alarms.
- **Notifications:** channels for reminders, renewals and account updates; Android 13+ permission requested in context (when switching reminders on, with an explanation), denied state shown in Settings with a link to the system settings, as on iOS.
- **Actions:** "Renew", "Try to renew" and "Refresh accounts" go to a `BroadcastReceiver` that enqueues expedited one-time work; the result is another notification.
- **Push:** no Firebase Cloud Messaging at first. WorkManager covers the purpose of iOS's silent refresh pushes without a server or Google Play services dependency. FCM is a later ADR if the push server is extended (plan, open question 6).

## Consequences

- Reminders depend on WorkManager running near the preferred hour; on aggressive vendor battery savers they may be late. The Settings screen shows the last automatic update like iOS does, which helps people notice.
- One periodic and one daily job instead of many scheduled notifications keep the logic testable as a pure function.
- No Google Play services dependency for refresh or reminders.

## Alternatives considered

- **AlarmManager per notification (inexact):** closer to iOS's calendar triggers, but many alarms to keep in sync and the same Doze limits.
- **Exact alarms:** policy risk on Play and not needed for daily reminders.
- **FCM now:** needs the push server to speak FCM and adds Firebase to an app without tracking; it doesn't make reminders more reliable than local work.
