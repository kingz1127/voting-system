# Batch 5 Summary — Voter Service

**Date:** October 2026
**Status:** Complete

## What was built

**voter-service** (port 8086) — owns voter profiles, the verification review
queue, and turnout aggregation.

Endpoints:
- `GET /voters/me` (VOTER only) — the caller's own profile
- `GET /voters/pending-review` (ADMIN or SUPER_ADMIN) — paginated queue of
  pending applications
- `POST /voters/{id}/decision` (ADMIN or SUPER_ADMIN) — approve or reject,
  terminal, reason required for REJECT
- `GET /voters/stats?state=&lga=` (any authenticated) — aggregate turnout
  statistics

**identity-service** gained a cross-service internal endpoint:
- `POST /identity/verify` — cross-check an AIN against a submitted name and
  selfie reference. Protected by `X-Service-Token` shared-secret header.
  Returns `NOT_FOUND`, `NAME_MISMATCH`, or `MANUAL_REVIEW`. Facial comparison
  is **not** implemented in this batch (deferred to a future identity-facial
  provider integration); every name-matching application goes to manual review.

## Test counts

| Service | Tests |
|---|---|
| votingapp-common | 16 |
| identity-service | 24 (was 18, +6 for verify service) |
| auth-service | 100 |
| election-service | 38 |
| candidate-service | 29 |
| voter-service | 39 (new) |
| **Total** | **246** |

## Key design decisions (also documented in README)

- **D6=C — VoterBallotStatus deferred to Batch 6.** The "has this voter
  voted for this office" table is not built in Batch 5 because there is no
  writer for it yet. It is added in Batch 6 alongside ballot-service, when
  the vote-casting path exists. Adding an empty table now would be a
  placeholder.

- **D7=A — Public aggregate stats, no per-ADMIN scope in Batch 5.**
  Aggregate turnout is public information. Per-ADMIN scope enforcement is
  deferred to Batch 9 when the gateway injects scope. Documented limitation.

- **D8 — No Kafka in Batch 5.** `voter.verified` events are not published;
  the durable record is the `voter_profile` row. Kafka arrives in Batch 6
  when ballot-service needs to publish `vote.cast` to tally-service.

- **Fail-closed identity cross-check.** Registration calls
  `identity-service`'s `/identity/verify`. If the call fails for any reason
  (network, timeout, malformed response), registration is denied with a
    503. Registration does not proceed on the assumption that the caller
         holds the AIN they claim — that would be a security hole.

- **`ResponseStatusException` handler required.** Every `GlobalExceptionHandler`
  with a catch-all `@ExceptionHandler(Exception.class)` must also have a
  specific handler for `org.springframework.web.server.ResponseStatusException`,
  or controllers cannot return custom 4xx statuses via that exception. This
  was found during Batch 5.4.

- **Shared service token for internal endpoints.** `/identity/verify` uses
  `X-Service-Token` matching `app.internal.service-token` for service-to-service
  auth. Constant-time comparison. Fail-closed if the token is unconfigured.
  This is a lightweight substitute for mTLS; Batch 9 introduces mTLS and
  network policies that supersede it.

## Known limitations (Batch 5 scope)

- **Facial verification is not implemented.** `identity-service` accepts
  a `selfieRef` but does not analyze it. Every name-matching identity check
  returns `MANUAL_REVIEW`, routing to a human reviewer who compares selfies
  manually. Real facial matching requires a third-party provider
  (AWS Rekognition, Azure Face, etc.) and is deferred.

- **`votedCount` in stats is always 0.** `VoterBallotStatus` is Batch 6.
  The field is present in the response for schema consistency.

- **No voter profile update flow.** Once a voter's jurisdiction is locked in
  at verification, there is no endpoint to change it. A future "update
  address" flow with its own re-verification will be added when needed. This
  is deliberate: a casual edit would let a voter hop jurisdictions.

- **`voter.verified` is not published.** See D8 above.

- **`identity-service` has no security config beyond `/identity/verify`'s
  service token.** The `/identity/register` endpoint is public (by design),
  but `/identity/{id}` (which does not yet exist) would need auth. That is
  addressed when the endpoint is added.