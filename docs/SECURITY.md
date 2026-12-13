# Security model

## Boundaries

Firebase ID tokens establish identity, not authorization. Production verifies signature, expiry, revocation, Google provider and verified email using Firebase Admin. Every protected REST request is authenticated. Domain transactions re-read the current membership and cluster/school state for sensitive mutations, so an approval/suspension race cannot rely on stale middleware state.

Exactly three public roles exist. A new owner can create only a distinct cluster; creation never claims an existing cluster. Cluster identity/code uniqueness and school UDISE/name uniqueness use deterministic transaction records. Directory entries disclose only names, codes, village/district/taluka and active state. A self-created cluster is labeled unverified; identity format validation is not government verification.

All business writes go through the backend. Firestore rules deny client writes, global respondent form queries, drafts, other schools' answers and unrelated clusters. The Admin SDK bypasses rules, so server-side checks are also mandatory. Published schema edits, client role changes and client-provided submission school IDs are rejected.

## Submission guarantee

The document ID is the school ID under the form, never the submitting UID. The final response, assignment status, school projection, counter increment and outbox event commit in one transaction. A conflicting concurrent attempt retries against the newly committed response and returns 409. The original same-UID request UUID may retrieve its prior success after a timeout. It cannot change that response's answers. School and cluster membership are rechecked before returning idempotent success.

## Client and transport

Production URLs must be HTTPS and Android cleartext traffic is disabled. Tokens are obtained for each API request and never logged. Auth and user state are cleared on sign-out; local drafts are deleted. Firestore uses memory cache. System notifications are cleared on sign-out; incoming FCM messages are ignored unless the payload recipient matches the currently signed-in UID. Deep links load through the authorized API, including read-only submission access checks.

Room is stored in the private app sandbox, with Android backup disabled. It is not an encrypted database; device compromise/root access is outside the application sandbox guarantee. Exports are created only on explicit user action through Android's file picker and can be shared through a URI permission grant. CSV cells are quoted and dangerous spreadsheet formula prefixes are escaped.

## Backend protections

Helmet, request IDs, body size limit, bounded validated IDs/queries, strict Zod bodies, 120 requests/minute per source IP, safe error envelopes, current membership checks, scoped queries, atomic uniqueness, bounded payloads and sensitive-field-redacted structured logging are configured. Logs contain method/status/request ID, never request bodies, tokens, responses or private keys. The server has no public arbitrary notification endpoint.

Outbox dispatch uses leases and deterministic in-app IDs. Push delivery is at-least-once; the client deduplicates notification IDs. Retries retain recipient progress, remove invalid tokens and back off transient errors. Events do not contain form answers. No Redis, shared APK secret or paid worker is used.

## Operations

Use a dedicated least-privilege Admin account. Keep keys in Render secure environment variables. Rotate a leaked key in the provider console; do not just remove it from Git. Restrict Android Firebase API keys to the intended package/certificates and required APIs where compatible with Firebase setup. Maintain a single free Firestore database, deploy reviewed rules/indexes and monitor quota usage. Protect exports according to local school policy.

Membership transfers and ownership disputes are deliberately not self-service role switches. Contact the cluster's responsible education office, verify the people involved and have an authorized operator plan an audited transfer. The repository does not contain a fourth public administrator login or a hardcoded support email.

## Test scope

Automated emulator tests cover direct-write denial, private drafts, cross-school and cross-cluster reads, pending/suspended users, scoped owner queries and concurrent submissions. Live Google account access, service-account IAM, Render secrets and FCM device delivery still require real project validation. See TESTING.md.
