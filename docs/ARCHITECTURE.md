# Architecture

`android/` is a native application using Compose, Material 3, Navigation Compose, Hilt, ViewModel/StateFlow, Retrofit/OkHttp, Coroutines, Firebase Auth/Firestore/FCM, DataStore, Room and Coil. It contains no WebView, Flutter or React Native wrapper.

`backend/` is a TypeScript Express REST service. Authentication is injected separately from the domain services for tests; production always verifies Firebase tokens through Admin SDK with revocation checking, requires the Google provider and a verified email, and reads current membership rather than trusting client role/cluster/school fields.

## Data paths

Profiles live in `users/{uid}`. `memberships/{uid}` contains the single authorized membership. Cluster ownership lives in `clusters/{clusterId}`. Discoverable cluster and school collections are separate minimal projections, served through authenticated API discovery. They never contain owner contact information.

Schools are `schools/{schoolId}`. UDISE codes and normalized cluster/school identity keys use `uniqueness/{key}` records created atomically with the resource. Archive preserves historical submissions and directory documents, marks the directory inactive and blocks the school's live access.

Forms are `forms/{formId}`. The bounded canonical question array is loaded only for form details. Frozen question subdocuments support authorized reads. Publications create up to 100 deterministic assignment records and school feed records in the same transaction. Until the transaction commits, no respondent can read the draft or assignment feed. No intermediate partial publication is exposed.

Submissions use exactly `forms/{formId}/submissions/{schoolId}`. Every attempt reads current membership, cluster, school, form, assignment and existing submission inside a Firestore transaction. All reads precede writes. A successful transaction creates the immutable response, updates assignment/feed status, increments canonical counters once and creates one durable event. FCM runs after commit.

`schools/{schoolId}/assignedForms/{formId}` is a compact listener feed. The backend never authorizes a submission from this projection; canonical membership and assignments are authoritative.

## Client state and offline use

The ViewModel owns the session and operation state. Repositories own network and listener access. Lists and document subscriptions are bounded; school users do not listen to a global form collection. Firestore uses memory cache to avoid sensitive persistent caches across account changes. Room drafts are scoped by UID, school ID, form ID and schema version. Sign-out and membership suspension clear local drafts and restricted state.

Answer changes are debounced into Room. A response draft carries a UUID request ID, persisted before network submission. A timeout can be retried with the same ID; a duplicate from another person never overwrites the stored response. Builder edits stay local until an explicit server save. Published schemas cannot be edited through the draft endpoint.

The UI's `QuestionTable` and `QuestionAnswerRow` are shared by preview, filling and all response views. A fixed weighted Row allocates 58% to questions and 42% to answer controls. Large font scales or very narrow screens get a wider horizontally scrollable table; the renderer never changes to stacked questions and answers.

## Notifications

Business transactions write `notificationOutbox/{stableEventId}`. A bounded dispatcher claims a two-minute lease, resolves current authorized recipients, stores one deterministic in-app notification per recipient, sends FCM data messages and checkpoints recipient progress. Transient failures retain durable backoff state. A restarted service can reclaim an expired lease. Stable notification IDs let Android deduplicate push delivery.

Request completion and process startup trigger dispatch. Bounded drains continue recipient pages and schedule at most five follow-ups per external trigger using unreferenced timers. There is no cron, uptime ping or paid worker; timers do not wake a sleeping Render service. Pending events resume on startup or legitimate authenticated traffic. Immediate delivery during service sleep is not guaranteed. No form answers are sent through FCM. See [notification dispatch and verification](NOTIFICATIONS.md).

## Bounds

50 questions, 20 options per question, 4,000 maximum text length, 300 KB form request payload, 200 KB answer payload, 100 assigned schools per publication, 30 active lifecycle forms, 3 devices per user, 20 recipients per dispatch page, 10 outbox events per request. The bounded transaction strategy avoids partial assignment commits and stays well under Firestore document/transaction limits.
