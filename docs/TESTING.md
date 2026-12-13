# Verification and remaining live checks

Tests run on Windows during implementation on 13 December 2026. Results below describe actual local checks, not a claim of production deployment.

## Automated checks

| Check | Result |
|---|---|
| Backend clean `npm ci` using Node 24.12.0 | Passed |
| Backend TypeScript build | Passed |
| Backend business/API and notification tests | 5 test groups passed |
| Real Firestore transaction integration | Passed against Firebase Emulator Suite |
| Firestore security rules | Passed against Firebase Emulator Suite |
| Production dependency audit | 0 reported vulnerabilities |
| Android debug APK build | Passed |
| Optimized release build (R8) | Passed; unsigned APK, requires the user's release signing key |
| Android JVM tests | 4 passed |
| Android lint | Passed; 0 errors, warnings primarily newer dependency/target versions |
| Android 17 emulator install and launch | Passed |
| Android instrumentation suite | 7 passed: dashboard, Marathi login/dialog, English switching after recreation, horizontal layout matrix, all nine types, decimal input and Room persistence |

Reports: `android/app/build/reports/tests/testDebugUnitTest/`, `android/app/build/reports/lint-results-debug.html`, and `android/app/build/reports/androidTests/connected/debug/`.

## Backend evidence

The shared workflow suite runs both against a test-only serializable store and a real local Firestore emulator. It creates distinct cluster owners, prevents duplicate cluster/school records, rejects cross-cluster ownership access and invalid school selection, onboards Teachers and Principals, approves/rejects requests, suspends/reactivates membership, publishes to all/selected schools and verifies draft invisibility/schema immutability.

The concurrency assertion runs Teacher and Principal final submissions simultaneously for the same school and form. It verifies exactly one fulfilled result, one rejection, one canonical submission document and a counter of one. Retrying the winning request UUID does not change the answers or increment the counter. Another school's submission succeeds independently. Outbox event IDs are checked for uniqueness. Additional checks cover required answers, all nine types, numeric bounds, malformed choices/dates/times, deadline/closed/assignment rejection, UTF-8 BOM CSV and formula escaping, unauthenticated APIs and privileged field rejection.

Notification tests verify concurrent lease exclusion, completed-event replay, invalid device token removal, persisted transient retry, deterministic in-app records, expired lease recovery, cross-cluster recipient filtering and Marathi/English messages without answers. Push transport in these tests is a test stub; actual FCM delivery is not claimed.

Rules tests use the actual rules engine to reject direct writes, draft/foreign-form access, another school's response, pending/suspended access and unauthenticated reads. They allow own membership, own school responses, school feeds, and scoped owner form/assignment queries. Expected PERMISSION_DENIED logs from forbidden-write tests are successful assertions.

## Android checks

UI tests use explicitly separate test fixtures; sample dashboard counts/users are never shipped as production state. The layout matrix covers 320, 360, 393, 480 and 600dp, with 100%, 150% and 200% font scaling. The test checks un-clipped coordinates because answer controls may legitimately lie outside a horizontally scrollable viewport at large text sizes. All nine question types retain answer columns.

The original Android 17 test runtime failed because an old Espresso version reflected a removed platform method. Upgrading the instrumentation-only dependencies to Test 1.7 / Espresso 3.7 resolved it. UI testing also found a real locale propagation issue: dialogs used the device language while the screen used Marathi. Activity base-context localization and recreation now keep both aligned.

JVM tests verify required false booleans, numeric bounds/non-finite values, choice IDs/duplicate checkboxes, strict dates/times, optional values and text limits. The expanded instrumentation suite also checks language switching after recreation, decimal-entry intermediate text, and Room persistence/account-scoped cleanup.

## Not yet verified live

Update from local USB setup: the debug app was installed and launched on the connected Motorola Edge 60 Pro (Android API 37), with `adb reverse tcp:10000 tcp:10000` and a local backend at `127.0.0.1:10000`. Admin Authentication/Firestore access checks passed using the user's service account. The backend accepted authenticated requests and business writes from the phone. The app's tested Firestore rules were published successfully, replacing the temporary public test rules; previous rules were backed up under the ignored `.tools/firebase-backup/` directory. The user created the required `forms` composite index in Firebase Console. Its exact query passed after the index finished building; all other required equality queries also passed against the live database. The user was asked to close/reopen the app after index creation because automatic approval review blocked the automatic force-stop/restart command. The backend remains local; no Render deployment or real-device FCM receipt is claimed.

The user enabled Google Sign-in and supplied a refreshed JSON with matching package, web OAuth client and this machine's SHA-1. The JSON and web client configuration have been imported. The backend is **not deployed on Render**. Real Render cold starts, production hosting permissions and real FCM receipt remain unverified.

After deployment, perform the complete device flow with separate real accounts:

1. Google login, process restart, role onboarding and cluster duplicate prevention.
2. Add schools; request Teacher/Principal memberships; approve/reject while the waiting app is open.
3. Publish all nine question types to all and selected schools. Check foreground real-time appearance and background localized push.
4. Submit concurrently from Teacher/Principal devices. Confirm one response/counter and read-only status on all school devices.
5. Simulate a network timeout after a committed submission and explicitly retry the saved request ID.
6. Save offline drafts, kill/restart, reconnect and submit; verify final submission requires network.
7. Revoke/suspend access while a form is open, switch accounts, and check that restricted state/drafts/system notifications clear.
8. Deny Android notification permission, then grant it in Profile. Verify in-app state still works and token refresh registers.
9. Export and open Marathi CSV through Android's document picker/share sheet; verify formula-like answer text remains text.
10. Check an Android 6/low-memory physical device, tablet, keyboard navigation and accessibility services. The emulator width/font matrix is not a substitute for physical-device accessibility validation.

The original brief's 60 scenarios remain a release checklist. Automated domain, rules and layout tests cover the core invariants; live identity/push/network/service-account cases require the configured deployed system and real devices.
