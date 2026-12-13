# केंद्रसाथी · KendraSathi

Native Kotlin + Jetpack Compose school cluster administration for Maharashtra. Marathi is the default; English is selectable. The orange/peach artwork, white rounded cards and charcoal buttons follow the supplied design reference.

## Open and build

Open **android/** in Android Studio. Use JDK 17 or 21. The checked-in Gradle wrapper downloads Gradle 8.9. SDK 35 and minimum Android 6 / API 23 are configured.

```powershell
cd android
.\gradlew.bat assembleDebug
.\gradlew.bat testDebugUnitTest lintDebug
.\gradlew.bat connectedDebugAndroidTest
```

APK: `android/app/build/outputs/apk/debug/app-debug.apk`.

The Android project can compile without cloud credentials. In that case it shows a connection-setup explanation from the login screen. It never substitutes sample users or dashboard data. The refreshed `google-services.json` was copied to `android/app/google-services.json`; it matches `in.kendrasathi.app` in project `kendrasathi-app` and includes a Google OAuth web client. The backend has not yet been deployed.

Complete [Firebase setup](docs/FIREBASE_SETUP.md), then add these public values to `android/local.properties`:

```properties
sdk.dir=C:/Users/YOUR_NAME/AppData/Local/Android/Sdk
backend.url=https://YOUR-SERVICE.onrender.com/
google.webClientId=YOUR_WEB_OAUTH_CLIENT_ID.apps.googleusercontent.com
```

The web client ID is also detected automatically from a complete Firebase JSON. Alternatively pass `-PBACKEND_URL=https://YOUR-SERVICE.onrender.com/ -PGOOGLE_WEB_CLIENT_ID=...` to Gradle. `tools/configure_android.ps1 -FirebaseConfig <path> -BackendUrl <url>` imports public configuration safely. Never put an Admin private key in Android.

## Backend

For a locally running backend and a USB-connected phone, follow [local USB development](docs/LOCAL_USB_DEVELOPMENT.md). It provides a debug-only loopback URL override and a backend launcher using a local Admin credential. Release builds keep their HTTPS configuration.

Use Node **24.12.0 or newer within 24.x**. Some current Firebase Admin dependencies need this patch level. The preinstalled Node 24.7 was inspected; an isolated, checksum-verified Node 24.12 executable was used during development without changing the system installation.

```powershell
cd backend
npm ci
npm run build
npm test
npm run test:emulator
```

Deploy only the Node service using [Render Free](docs/RENDER_DEPLOYMENT.md). No remote database other than Firestore is used. No Firebase Storage, Functions, Blaze, paid worker, cron, external location API or keep-alive service is required.

## Implemented workflows

- Google sign-in through Credential Manager; first-time role selection with saved onboarding progress.
- Cluster Heads create a separate cluster; Teachers and Principals find an existing cluster and school, then await approval.
- Transactional cluster/UDISE uniqueness; school edit/archive; membership review/suspension/reactivation.
- Role-scoped dashboards and Firestore listeners for membership, forms, counters, notifications and responses.
- Nine question types, stable IDs, option editing, duplication, drag/move reordering, local builder drafts, preview, school selection and immutable publication.
- Horizontal question/answer rendering in preview, input and read-only responses. Narrow widths and large fonts scroll horizontally.
- Room response drafts scoped to account, school, form and schema; debounced saving; persisted submission request IDs.
- One final response per school and form, enforced by a Firestore transaction. Same-operation retry returns the stored success; other attempts receive HTTP 409.
- Durable leased notification outbox, localized FCM, device registration/refresh, invalid-token removal and in-app notifications.
- Response monitoring; UTF-8 BOM CSV with formula-injection protection; Android file picker and share sheet.

## Deployment status and limits

Read [actual verification results](docs/TESTING.md). The USB build was installed on the user's Motorola and connected to a locally running backend using real Firebase credentials. Authenticated phone requests, Admin Authentication/Firestore access, published Firestore rules, required live queries/index, and real FCM test receipt/display on that phone were verified. Render deployment remains unverified. Profile includes notification permission/channel status and a device-scoped test action; see [notification setup and retry behavior](docs/NOTIFICATIONS.md).

Render Free sleeps. The outbox resumes on service startup and legitimate authenticated API traffic. Immediate background delivery cannot be guaranteed while it is asleep. See [free-tier limits](docs/FREE_TIER_LIMITS.md).

Publication is bounded to 100 active schools and 50 questions per form so assignments and the canonical form can commit atomically. Lists use bounded queries and API cursor pagination. The dashboard shows the latest 50 school feed records for respondent summaries; historical forms can be paged in the Forms screen. Administrative counters reflect stored lifecycle events; deadline eligibility is always derived from server time.

The local district/taluka snapshot is sourced from Maharashtra Common Village Master, with documented display corrections and urban supplementation. See [dataset provenance](docs/LOCATION_DATA.md).

## Documentation

[Architecture](docs/ARCHITECTURE.md) · [API](docs/API_DOCUMENTATION.md) · [Security](docs/SECURITY.md) · [Firebase](docs/FIREBASE_SETUP.md) · [Render](docs/RENDER_DEPLOYMENT.md) · [Tests](docs/TESTING.md) · [Release](docs/RELEASE.md)
