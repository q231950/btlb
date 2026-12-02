# 9. Background refresh and notifications with WorkManager, push refresh through neoneon

Date: 2026-12-02

## Status

Accepted

## Context

iOS updates accounts in three ways: at launch when the last update is older than 12 hours, through `BGAppRefreshTask` (earliest one hour after the last), and through silent remote pushes of category `refresh` from the push backend, q231950/neoneon, which receives the APNs token (`PushNotificationManager`). It then schedules local notifications through `NotificationSynchronisation`: reminders on each of the last N days before the due date (N 2 to 7, default 3), "expires today", "expired" daily, renewal success or failure, and "accounts updated". All due-date notifications fire at one preferred hour (default 6). Notification actions renew a loan or refresh accounts.

On Android, `SCHEDULE_EXACT_ALARM` is restricted by Play policy for apps that aren't alarms or calendars, background execution is limited by Doze and standby buckets, and `POST_NOTIFICATIONS` is a runtime permission from Android 13. WorkManager's periodic work runs at most once per interval, can't be pinned to a time of day and may drift.

The person decided: background refresh every 12 hours with one run aimed at the early morning; neoneon handles Android pushes too, through Firebase Cloud Messaging (FCM), alongside APNs; WorkManager stays for the local refresh.

## Decision

- **Refresh:** unique periodic `RefreshAccountsWorker` with a network constraint, **every 12 hours**, plus the 12-hour launch rule. It updates all active accounts through the same repository as the UI.
- **Morning run:** the periodic work is enqueued with an initial delay that puts its first run in the early morning, one hour before the preferred reminder hour (5 o'clock with the default of 6), so loans and reminders are fresh when the day starts; the second run of the day follows about 12 hours later. WorkManager may run it later than aimed, especially in Doze. When the app starts or the reminder hour changes and the last automatic update shows the schedule has drifted by more than about two hours, the work is enqueued again with a freshly computed delay.
- **Reminders:** a pure `ReminderPlanner` in `core/model` ports the iOS rules. Because every due-date notification fires at the same preferred hour, one unique `ReminderWorker` runs daily at that hour and posts what is due that day. After a refresh, settings change or renewal, the planner runs again, so a loan due today still gets its notification a few minutes later, like iOS's five-minute fallback. No exact alarms.
- **Notifications:** channels for reminders, renewals and account updates; Android 13+ permission requested in context (when switching reminders on, with an explanation), denied state shown in Settings with a link to the system settings, as on iOS.
- **Actions:** "Renew", "Try to renew" and "Refresh accounts" go to a `BroadcastReceiver` that enqueues expedited one-time work; the result is another notification.
- **Push refresh (Step 12 of the plan):** neoneon learns to send FCM messages next to APNs (server work in q231950/neoneon, outside this repository). The app gets an FCM registration token and registers it with neoneon through paper (ADR 0016), again whenever FCM issues a new token. neoneon's `refresh` pushes arrive as FCM data messages without a visible notification; the app's `FirebaseMessagingService` enqueues the same refresh work as the periodic worker. Only Firebase Cloud Messaging is used: no Analytics, no Crashlytics.

## Consequences

- Reminders depend on WorkManager running near the preferred hour; on aggressive vendor battery savers they may be late. The Settings screen shows the last automatic update like iOS does, which helps people notice.
- One periodic and one daily job instead of many scheduled notifications keep the logic testable as a pure function.
- Refresh and reminders don't depend on Google Play services; on devices without them, WorkManager alone keeps accounts up to date. Push refresh adds the Firebase Messaging dependency and needs Google Play services.
- Push refresh can't ship before neoneon speaks FCM. The FCM token sent to neoneon is new data for the Data safety form (ADR 0015).
- Two background updates a day, rather than more, keep battery use and load on the library servers low.

## Alternatives considered

- **AlarmManager per notification (inexact):** closer to iOS's calendar triggers, but many alarms to keep in sync and the same Doze limits.
- **Exact alarms:** policy risk on Play and not needed for daily reminders.
- **Refresh every 6 hours** (the earlier proposal): fresher data, but twice the battery and library server load, and still no control over the time of day.
- **WorkManager only, no push** (the earlier proposal): no Firebase dependency, but Android would miss the server-triggered refreshes iOS gets.
- **Push only, no periodic work:** depends entirely on the server and Google Play services.
