# Free-tier budget

Verified against [Firebase pricing plans](https://firebase.google.com/docs/projects/billing/firebase-pricing-plans), [Firestore quotas](https://firebase.google.com/docs/firestore/quotas) and [Render Free](https://render.com/docs/free) during implementation. Recheck provider limits during deployment; no code enables billing or upgrades a plan.

| Service | Allowed use |
|---|---|
| Firebase Authentication | Google sign-in; no paid SMS |
| Cloud Firestore Spark | One free database, 1 GiB data, 50,000 reads/day, 20,000 writes/day, 20,000 deletes/day, 10 GiB outbound/month under the published free quota |
| Firebase Cloud Messaging | Push through Admin SDK; no paid notification provider |
| Render Free Web Service | Express API on provided HTTPS domain; ephemeral disk, idle suspension and no availability guarantee |

Firestore daily quotas reset around midnight Pacific time, not Indian midnight. Spark quota exhaustion can make operations unavailable; the Android client shows a localized temporary-service message. Do not attach billing as a workaround. TTL deletion, paid backups/PITR, Cloud Storage, Functions and paid Cloud Run are outside this architecture.

## Read/write controls

- Listeners are scoped to one membership, cluster summary, school/owner form feed and the user's notification feed. The live window is 50 documents, with paginated historical API lists. Response assignments are limited to the 100-school publication bound.
- Questions are omitted from list responses and fetched when a form is opened. There is no global respondent form listener.
- Answer and builder keystrokes are local Room writes. Server drafts save only on explicit action. Firebase disk persistence is not used for sensitive records.
- Counters update on committed administrative events and submissions. An archived school or expired form does not delete submission history. Deadline eligibility is checked using server time even if a stored lifecycle counter still includes an expired active form.
- Publication is at most roughly 250 form/question/assignment/feed writes plus the counter, audit and outbox event. Recipient fanout adds in-app notifications and progress writes. This bound is a transaction safety limit, not a promise that unlimited daily publications fit Spark.
- Device registrations avoid writing an unchanged token/language pair. At most three devices are stored per user.
- Outbox batches are bounded to 10 events and 20 membership recipients per event, at most five pages per drain. Startup and authenticated requests trigger dispatch; at most five opportunistic follow-ups use unreferenced timers/backoff while the process is awake. They do not ping or wake Render.

## Practical limits

The 100-school limit intentionally keeps publication atomic. Larger clusters must publish to selected groups or have an explicitly designed chunked publication flow added and tested before increasing this limit. New schools are never silently added to a previously published assignment snapshot.

The respondent dashboard summarizes its latest live window, identified as such in the UI. Historical records remain available through paginated forms. Expiry is derived when displaying a form and enforced on the server; there is no paid scheduler that continuously rewrites expired forms.

No automatic retention process deletes school submissions. Notification/audit retention should be reviewed and cleaned in bounded administrative batches before approaching the storage quota. This project does not enable paid TTL or schedule hidden external cleanup jobs.

Free Render is suitable for preview/pilot use and can sleep. An always-awake, immediately delivered notification guarantee cannot be achieved under the specified architecture. The durable outbox preserves the work for the next startup or legitimate request, while foreground Firestore listeners provide live state independent of the API process.
