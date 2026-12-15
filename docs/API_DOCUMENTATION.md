# REST API

Base: `https://YOUR-SERVICE.onrender.com/api/v1`. All routes below require `Authorization: Bearer <Firebase ID token>`. Only `/health` is unauthenticated. Tokens must come from verified Google authentication.

Success: `{ "success": true, "data": ..., "requestId": "..." }`.
Error: `{ "success": false, "error": { "code": "...", "message": "..." }, "requestId": "..." }`.
Messages are stable codes for Android localization; exceptions are never returned.

## Accounts and discovery

| Method | Route | Behavior |
|---|---|---|
| GET | `/me` | Verified profile, membership, authorized cluster/school |
| PATCH | `/me/profile` | `{fullName,phoneNumber}` only |
| PATCH | `/me/language` | `{language: "mr" or "en"}` |
| POST | `/onboarding/cluster-head` | Creates a distinct cluster and approved owner atomically |
| POST | `/onboarding/member` | `{fullName,phoneNumber,role,clusterId,schoolId}`; role Teacher/Principal only |
| GET | `/directory/clusters` | Minimal directory; district/taluka/search filters |
| GET | `/directory/clusters/:clusterId/schools` | Minimal active school directory |
| GET/PATCH | `/clusters/me` | Membership scoped read; owner can change address |
| GET | `/dashboard` | Owner counters or bounded school-feed summary |

Cluster creation fields: `{fullName,phoneNumber,clusterName,district,taluka,clusterCode?,address?}`. The district and taluka must match the bundled Maharashtra dataset. The authenticated UID/email come from the verified token. Existing approved/pending/suspended memberships cannot self-onboard again. Rejected first-time requests may be corrected and retried.

## Administration

| Method | Route |
|---|---|
| GET/POST | `/schools` |
| GET/PATCH | `/schools/:schoolId` |
| GET | `/schools/:schoolId/history` |
| POST | `/schools/:schoolId/archive` |
| GET | `/members` (optional `schoolId`) |
| GET | `/membership-requests` |
| POST | `/membership-requests/:id/approve` or `/reject` |
| POST | `/members/:uid/suspend` or `/reactivate` |

Only the owning Cluster Head manages schools/members. A school read/history read is also available to its approved members. School body: `{schoolName,udiseCode?,village,schoolType,address?,contactNumber?,principalName?}`. Type is `PRIMARY`, `UPPER_PRIMARY`, `SECONDARY`, `HIGHER_SECONDARY`, or `OTHER`. A non-empty UDISE code must have 11 digits. This validates format and uniqueness; it is not official UDISE verification.

## Forms and responses

| Method | Route | Access |
|---|---|---|
| GET | `/forms` | Owner's cluster or member's school feed |
| POST | `/forms` | Owner draft creation |
| GET/PATCH | `/forms/:formId` | Authorized detail / owner draft editing |
| DELETE | `/forms/:formId/draft` | Owner, drafts only |
| POST | `/forms/:formId/publish` | Owner, atomic fixed-school snapshot |
| POST | `/forms/:formId/duplicate` | Owner, new draft |
| POST | `/forms/:formId/close` | Owner |
| POST | `/forms/:formId/submit` | Approved Teacher/Principal of assigned active school |
| GET | `/forms/:formId/responses` | Owner assignment/status list enriched with submission role and answers |
| GET | `/forms/:formId/responses/:schoolId` | Owner or that school's approved members |
| GET | `/forms/:formId/export` | Owner; Excel (`.xlsx`, default) with `?format=xlsx\|csv&lang=mr\|en` |

Draft body:

```json
{
  "title": "विद्यार्थी माहिती",
  "description": "",
  "deadline": null,
  "allSchools": true,
  "schoolIds": [],
  "questions": [{
    "questionId": "q1", "title": "विद्यार्थी संख्या", "type": "NUMBER",
    "required": true, "placeholder": "", "options": [], "min": 0,
    "max": 10000, "maxLength": 500
  }]
}
```

Types: `SHORT_TEXT`, `LONG_TEXT`, `NUMBER`, `SINGLE_CHOICE`, `MULTIPLE_CHOICE`, `DROPDOWN`, `DATE`, `TIME`, `BOOLEAN`. Choice options are `{id,label}` with unique stable IDs and non-empty, distinct labels. `deadline` is an ISO instant or null. Dates are `YYYY-MM-DD`, times `HH:MM`. Answers use question IDs and actual JSON numbers/booleans/choice IDs/arrays, not translated option labels.

Submission: `{ "requestId": "UUID", "answers": { "q1": 120 } }`. No school/cluster/role field is accepted. These are derived from the current membership inside the transaction. Reusing the successful request ID from the same UID returns its stored result. Every other final attempt for that school receives `409 SCHOOL_ALREADY_SUBMITTED`.

## Notifications

`POST /devices/register` takes `{deviceId,fcmToken,language}`. `DELETE /devices/:deviceId` removes only the caller's device. `GET /notifications`, `PATCH /notifications/:id/read`, and `POST /notifications/read-all` operate only on the caller's records. There is no public send-push or outbox administration endpoint.

`POST /notifications/test` accepts the strict body `{deviceId,requestId}` where `requestId` is a UUID. It requires approved membership and a device registered to the authenticated user. It queues a labeled test only for that device and returns `202 {notificationId,status:"QUEUED"}`; delivery is asynchronous. Repeating the request ID reuses the event. The endpoint allows three calls per minute per user; an unregistered device returns `409 DEVICE_NOT_REGISTERED`.

## Pagination and errors

List APIs accept `limit` (1–100, default 50) and `after` (last document ID). They return `{items,nextCursor}`; pass the cursor unchanged for the next page. Directory search applies to the current bounded page, so continue paging when looking for additional matches. Firestore listeners show a bounded live window rather than unlimited historical records.

401: invalid/expired/revoked identity. 403: role, membership or assignment rejected. 404: resource outside scope or absent. 409: uniqueness, duplicate submission, closed/deadline or lifecycle conflict. 400: validation. 429: throttled. 503: temporary service failure. Unknown privileged body fields are rejected by strict Zod schemas.
