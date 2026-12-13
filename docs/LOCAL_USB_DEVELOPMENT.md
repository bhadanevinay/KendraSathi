# Run on a USB-connected Android phone

This workflow runs the Express backend on the Windows computer and uses the real `kendrasathi-app` Firebase project. It does not use mock users or bypass Google authentication. The release configuration continues to require HTTPS.

## Backend credential

The Android `google-services.json` is public client configuration and cannot authorize the server. In Firebase → Project settings → Service accounts, select **Node.js** and generate a new private key. Save it as `backend/service-account.json`, which is ignored by Git. Do not paste its contents into chat, put it in Android, or commit it. The service account must belong to the same project as the Android config and have access to Firebase Authentication, Firestore and FCM.

From the project root:

```powershell
.\tools\start_local_backend.ps1
```

Or use `-CredentialFile C:\private\your-admin-key.json`. The launcher checks the project, builds TypeScript, starts a hidden Node 24 process bound to **127.0.0.1:10000**, and writes its PID and logs under the ignored `.tools/` directory. It does not change global environment variables or copy the private key into the app.

Health: `http://127.0.0.1:10000/health`. A health response verifies the process; a separate authenticated operation verifies database permissions.

For a read-only Admin connectivity check, run `node tools/check_local_firebase.mjs` with Node 24.12+ from the project root. It reports Authentication/Firestore access without printing credentials or user records.

## Build and install

```powershell
.\tools\configure_android.ps1 -FirebaseConfig D:\KendraSathi\google-services.json
adb devices -l
adb -s PHONE_SERIAL reverse tcp:10000 tcp:10000
cd android
.\gradlew.bat assembleDebug -PLOCAL_BACKEND_URL=http://127.0.0.1:10000/
adb -s PHONE_SERIAL install -r app\build\outputs\apk\debug\app-debug.apk
adb -s PHONE_SERIAL shell am start -W -n in.kendrasathi.app/.MainActivity
```

Use the physical phone's serial rather than the emulator. The connected Motorola used during setup is `ZA22355GSL`. The USB reverse tunnel makes the phone's `127.0.0.1:10000` reach the computer's backend. It works without a LAN address or Windows inbound firewall rule. The computer and phone still need internet to reach Firebase. Recreate the reverse mapping after unplugging/reconnecting USB; keep the computer and backend running while testing.

The `LOCAL_BACKEND_URL` override affects only `debug`. Gradle accepts only an HTTP URL with the exact loopback host `127.0.0.1` and a valid port. OkHttp independently enforces HTTPS or debug-only loopback. On Android 7+, the debug network security policy permits cleartext only for that host. The main/release manifest continues to prohibit cleartext traffic. Android 6 debug builds rely on the URL check because domain network security configuration was introduced in Android 7.

## Firebase database and live listeners

Create the project's Standard Firestore database if not already present, and deploy the reviewed rules/indexes from `firebase/`. Backend Admin access and Android listener permissions are separate: the server may work while the client listeners are denied if rules/indexes have not been deployed. Do not open the rules to everyone to work around this.

`tools/deploy_firestore.mjs` can publish the local Firestore rules and create composite indexes using the Admin credential, without requiring the CLI's separate Service Usage API preflight. It backs up previous rules under `.tools/firebase-backup/` and does not touch Storage, Functions or billing. The credential needs Firebase Rules permissions and **Cloud Datastore Index Admin** for index deployment; ordinary runtime Firestore document permissions are not sufficient to manage indexes. The runtime backend does not need index-admin access once deployment is complete.

An alternative is to create the required composite index in Firebase Console → Firestore → Indexes: collection `forms`, `clusterId` ascending, `createdAt` descending, collection query scope. Wait for it to become enabled. The other equality-only queries were checked against this project and work using its existing single-field indexes/index merging. The runtime service account therefore does not need broader index-management permissions for local testing.

Log in on the phone yourself through the Google account chooser. The app sends its Firebase ID token to the local backend. Backend credentials never travel through the USB connection to the phone. No sign-in or form submission is claimed verified until a real authenticated operation succeeds.

## Logs and stopping

Logs: `.tools/local-backend-PORT-stdout.log` and `.tools/local-backend-PORT-stderr.log`. The launcher prints the Node process ID and stores its PID/port in `.tools/local-backend.json`. Use `-Port 10001` with the matching Android URL/tunnel to run an updated backend alongside an existing session. Stop the specific backend process in Task Manager when finished. Remove the tunnel with `adb -s PHONE_SERIAL reverse --remove tcp:10000` if needed.
