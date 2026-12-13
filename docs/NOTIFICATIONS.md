# Live notifications

Approved school members receive form-publication notifications, Cluster Heads receive school-response and membership-request notifications, and school members receive shared submission status. Firebase Cloud Messaging carries the push; scoped Firestore listeners supply authoritative in-app updates. Answers are never included in push payloads.

## Enable and verify

Open Profile → Enable notifications and grant Android notification permission. If notifications are disabled at the channel level, the Profile settings button opens that channel's Android settings. Profile shows the current permission/channel status and updates it when returning from settings.

Tap **Send test notification**. The app first registers the current FCM token and language, then calls `POST /api/v1/notifications/test` with `{deviceId,requestId}`. This endpoint accepts only the authenticated user's registered device and approved membership, is limited to three requests per minute per user, and creates a durable event with a deterministic request ID. A 202 response means queued, not proof of device receipt. The notification appears in the in-app center as an explicitly labeled test.

## Dispatch and retry

The dispatcher runs at startup and following legitimate authenticated requests. A drain performs at most five bounded pages, checks an eight-second budget between events, and checkpoints each recipient. It resumes full recipient pages immediately rather than requiring another person to open the app.

If work remains, the process schedules at most five follow-ups per external trigger. Retry timers are unreferenced and issue no inbound network traffic or uptime pings. A sleeping/stopped Render service is not woken by these timers. Firestore retains events and leases, and startup/legitimate traffic resumes pending work. Render Free can sleep after inactivity, so immediate delivery during host sleep cannot be guaranteed. See [Render's Free service behavior](https://render.com/docs/free).

Each event has a stable ID. In-app records are deterministic, Android suppresses already handled IDs, and successful sends are checkpointed per device/token fingerprint. A partial failure retries only outstanding devices. Distinct events use non-collapsing FCM data messages, preventing unrelated updates from replacing each other in FCM's pending queue. Push remains at-least-once; Android deduplication handles the crash-after-send checkpoint window.

## USB development checks

Build the backend first. `node tools/test_phone_notifications.mjs --serial PHONE_SERIAL` validates the registered phone token with FCM without delivering a notification. Add `--send` only when intending to send an actual test to that connected phone. The tool finds the app's device registration using its debug device ID and does not print tokens or user records.

Debug builds also expose a read-only diagnostic receiver restricted to Android's shell/system `DUMP` permission. Query only the app's own notification status:

```powershell
adb -s PHONE_SERIAL shell am broadcast -a in.kendrasathi.app.DEBUG_NOTIFICATION_STATUS -n in.kendrasathi.app/.debug.NotificationDiagnosticsReceiver --es notificationId THE_TEST_ID
```

It reports permission status and whether that app notification is active. It exposes no notification contents, FCM token, authentication token or account profile, and is excluded from release builds.
