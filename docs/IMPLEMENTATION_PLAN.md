# KendraSathi implementation plan

1. Inspect local Android/Java/Node tools and dependency compatibility. Create a native Kotlin/Compose Android project and TypeScript/Express backend.
2. Implement a shared backend domain layer, Firebase token authentication, membership checks, strict Zod validation, transactional uniqueness, and deny-by-default Firestore rules.
3. Implement onboarding: cluster creation, searchable directory, school selection, membership approval/rejection and live membership status.
4. Implement school/member administration and role-scoped dashboards with real data.
5. Implement dynamic form drafts, nine question types, stable question/option IDs, preview, immutable publication and fixed school assignments.
6. Enforce deterministic school submissions, request idempotency, deadlines and atomic counters. Use one horizontal question/answer renderer for preview, input and read-only responses. Store drafts in Room.
7. Implement a durable notification outbox with leases, bounded request-triggered retry, localized FCM and in-app notifications; add scoped Firestore listeners.
8. Apply the supplied orange/peach, rounded white card and charcoal pill button design, bundled fonts, Marathi default and English settings. Add CSV export through Storage Access Framework.
9. Build and test backend, concurrent submissions, rules, Android unit tests, lint, APK and emulator UI where available. Document actual results and manual Firebase/Render setup.

## Constraints

Only Firebase Auth (Google), Firestore and FCM on Spark; backend on Render Free. No storage, functions, billing upgrades, keep-alive traffic, fake production data or embedded secrets. External credentials and live deployment require the user's project configuration. Render Free sleeps: notification retries run when legitimate traffic resumes, with no guaranteed immediate push delivery.

## Environment inspected

Windows; empty D:\\KendraSathi; JDK 21.0.2; Node 24.7.0; npm 10.8.1; Android SDK 34–37 installed; Android Studio installed; no connected device at initial inspection. Gradle distributions and dependencies cached. No existing project files or AGENTS.md found.

## Execution results

Local code and configuration for the nine phases are present; external deployment and live validation remain. Android APK, JVM tests, lint and seven Android 17 emulator tests passed. Backend build, five domain/notification test groups, real Firestore transaction/rules emulator tests and production dependency audit passed. See TESTING.md for the exact scope and remaining device checks.

The user enabled Google sign-in and provided refreshed public Firebase configuration. Project/package, web client and matching debug SHA-1 were confirmed and imported. The user confirmed the backend is not deployed. Render Free blueprint, secure environment variable placeholders and deployment instructions are provided. Production rules/index deployment, service-account setup, Render URL configuration, live Google authentication and real FCM delivery remain external setup steps; none were fabricated or claimed complete.
