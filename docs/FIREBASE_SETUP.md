# Firebase Spark setup

The supplied public configuration identifies **kendrasathi-app** / **in.kendrasathi.app**. Its refreshed version was copied to `android/app/google-services.json`, includes an OAuth web client, and is ignored by Git. The web client ID was added to local Android configuration. Google Sign-in was enabled by the user, and the refreshed Android OAuth client's certificate hash matches this machine's debug SHA-1. The USB-connected phone has successfully made authenticated requests to the local backend. The project's protected Firestore rules and required forms index are now deployed and their queries verified. Render deployment remains a separate production setup step.

1. Open [Firebase Console](https://console.firebase.google.com/project/kendrasathi-app/overview). Keep the project on **Spark**. Do not activate billing, Blaze, Functions or Storage.
2. Under Project settings → Your apps, confirm the Android package is exactly `in.kendrasathi.app`.
3. Generate development SHA fingerprints:

   ```powershell
   cd android
   .\gradlew.bat signingReport
   ```

   Add the debug SHA-1 and SHA-256 in Firebase Android app settings. Add the release signing certificate fingerprints separately before distributing a signed release. Debug fingerprints from this machine are recorded in `DEBUG_FINGERPRINTS.txt` when generated.
4. Authentication → Sign-in method → Google → Enable. Select a project support email and save. No paid SMS provider is needed.
5. Download a **new** `google-services.json` after enabling Google and adding the fingerprints. Replace `android/app/google-services.json`.
6. Find the OAuth **Web application** client ID (`client_type: 3`) in that refreshed file or Google Cloud → APIs & Services → Credentials. This is a public client identifier, not a client secret. Set `google.webClientId=...apps.googleusercontent.com` in `android/local.properties`. The Android OAuth client ID is not interchangeable with the web client ID.
7. Create one Cloud Firestore **Standard / Native mode** database in production mode. Choose the region deliberately before creation. Do not select Enterprise or enable paid TTL/backups.
8. Deploy only the rules and indexes:

   ```powershell
   cd backend
   npx firebase login
   npx firebase deploy --project kendrasathi-app --config ../firebase/firebase.json --only firestore:rules,firestore:indexes
   ```

   Wait for the composite indexes to finish building. Do not run a general deploy that adds Hosting or Functions.
9. FCM uses the Firebase Cloud Messaging API v1 through Firebase Admin. No legacy server key is embedded in Android. Confirm Cloud Messaging API access is enabled in the project. The Android app creates its notification channel and requests Android 13+ notification permission from Profile. Denial leaves in-app notification synchronization available.
10. For Render, create a dedicated service account with only the privileges required to verify users, read/write Firestore and send FCM. Typical permissions come from **Firebase Authentication Viewer**, **Cloud Datastore User**, and **Firebase Cloud Messaging API Admin**. Have the project administrator verify the exact roles for this project; do not grant Owner or Editor merely to simplify setup.
11. Generate the account JSON only for backend configuration. Store its project ID, client email and private key in Render secure environment variables. Never copy that JSON into `android/`, commit it, or paste a private key into chat. See [Render deployment](RENDER_DEPLOYMENT.md).
12. Set the real HTTPS Render base URL and rebuild/install. Verify Google login, cluster creation and a separate teacher account requesting membership.
13. Test on a real Google Play Services device: approve membership while the waiting app is open, publish a form, receive FCM, deny and later grant notification permission, submit from teacher/principal concurrently, and sign out/switch accounts.

## Local tests

`npm run test:emulator` targets demo project IDs only and needs no cloud credentials. It tests real Firestore transactions and security rules with isolated test documents. The production server rejects a Firestore emulator environment variable when `NODE_ENV=production`.

## Missing configuration behavior

Compilation works without a fabricated Firebase project. The login action explains missing setup until the Android Firebase file, OAuth web client ID and HTTPS backend URL exist. Supplying a Firebase client API key alone does not authorize database access. Firebase Admin credentials are never required on Android.
