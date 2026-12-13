# Deploy on Render Free

Only the Express backend is deployed. Android is distributed as an APK; Firebase holds all durable remote state. No database, Redis instance, worker, cron job, disk or paid resource is included in `render.yaml`.

1. Push this repository to your own Git host after checking `.gitignore`. Keep `google-services*.json`, `.env`, signing keys and Admin JSON out of commits.
2. In Render, create a Blueprint from the repository using the root `render.yaml`, or create a Node Web Service manually with root directory `backend` and **Free** instance type. Use the Render-provided `onrender.com` domain.
3. Use Node **24.12.0** from `backend/.node-version` (the package permits newer Node 24 patches).
4. Build command: `npm ci --include=dev && npm run build && npm prune --omit=dev`. Start command: `npm start`. Health path: `/health`. The explicit build-time development dependencies provide TypeScript even with `NODE_ENV=production`; pruning keeps them out of the runtime install.
5. Set secret environment values:

   ```env
   NODE_ENV=production
   FIREBASE_PROJECT_ID=kendrasathi-app
   FIREBASE_CLIENT_EMAIL=YOUR_DEDICATED_SERVICE_ACCOUNT_EMAIL
   FIREBASE_PRIVATE_KEY=YOUR_PRIVATE_KEY
   ```

   Render supplies `PORT`; the app binds `0.0.0.0`. Paste the private key directly into Render's secure environment editor. The server handles literal `\n` escapes in the key. Never print it or add it to Android.
6. Deploy, then check `https://YOUR-SERVICE.onrender.com/health`. Expect a minimal success envelope containing `status: ok`. A health response alone does not verify database permissions or FCM.
7. Set `backend.url=https://YOUR-SERVICE.onrender.com/` in `android/local.properties`. Rebuild/install and test an authenticated operation.

## Cold starts and notification recovery

Render Free services spin down after 15 minutes without inbound traffic. Restart can take about a minute. The Android client waits with a localized waking-server message, uses long bounded connection/read timeouts and retries GETs once with backoff. It does not blindly replay mutations. Submission request IDs and deterministic publication events make explicit retries safe.

The outbox is stored in Firestore and drains on startup and after authenticated requests. Each pass handles up to ten events and twenty recipient records per event, with durable progress. Full recipient pages continue within a bounded drain, followed by at most five opportunistic retries while the process is awake. Timers are unreferenced and never ping the service or prevent Render's idle suspension. Pending work resumes on startup/legitimate traffic if the service sleeps. FCM itself can duplicate or delay messages. The UI listens to Firestore for authoritative status regardless of push delivery. See [notification behavior and verification](NOTIFICATIONS.md).

Do not add uptime pingers or keep-alive traffic to avoid free-service suspension. The backend never relies on local disk for durable application data. See the current [Render Free documentation](https://render.com/docs/free).
