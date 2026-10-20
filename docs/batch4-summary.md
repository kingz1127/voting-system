# Batch 4 Summary — Election and Candidate Services

**Date:** October 2026
**Status:** Complete

## What was built

Two additional Spring Boot microservices:

- **election-service** (port 8084): owns `ElectionCycle`, `Office`, and `Party`.
  Provides endpoints for Super Admin to create cycles and offices, schedule
  automatic closure at end time, and force-close early with a mandatory reason.
  Uses gateway-header authentication (`X-User-Id`, `X-User-Role`) — JWTs are
  validated at the API Gateway (Batch 9), not here.

- **candidate-service** (port 8085): owns `Candidate`. Provides endpoints for
  Admins to register candidates within their assigned scope (verified via a
  call to `auth-service`'s `/admin/assignments/{id}/has-scope` endpoint), and
  for Super Admins to approve or reject candidates.

Additionally, `auth-service` gained a `has-scope` endpoint used by
`candidate-service` to verify admin scope without duplicating the
`admin_assignment` table.

## Test counts

| Service | Tests |
|---|---|
| votingapp-common | 16 |
| identity-service | 18 |
| auth-service | 100 (was 96, +4 for has-scope) |
| election-service | 38 |
| candidate-service | 21 |
| **Total** | **193** |

## Key design decisions

- **Gateway-header authentication:** downstream services trust `X-User-Id`
  and `X-User-Role` headers. In production, the API Gateway validates the
  JWT and sets these headers. Before Batch 9, downstream services must not
  be exposed to the public internet. This is documented in `README.md`.

- **Cross-service references use UUIDs, not foreign keys.** `closed_by` in
  `election_cycle` and `party_id`, `office_id`, `election_cycle_id` in
  `candidate` store UUIDs from other services. There are no database-level
  FKs across services.

- **Fail-closed cross-service scope check.** `AuthServiceClientImpl` returns
  `false` if `auth-service` is unreachable, times out, or returns an
  unexpected response. The registration is then denied. This is
  deliberately conservative.

- **`has-scope` endpoint authorization:** currently requires `SUPER_ADMIN`
  role. In production, this should be restricted to services acting with a
  dedicated `SERVICE` role. That separation is introduced in Batch 9.

## Known limitations (Batch 4 scope)

- `candidate-service`'s integration tests mock `AuthServiceClient`. The
  real HTTP behavior of `AuthServiceClientImpl` is tested separately with
  `MockWebServer` (Batch 4.8), but the two services are not run together
  against a live `auth-service` in CI. That combined end-to-end test is
  deferred to Batch 9 when the API Gateway orchestrates them.

- `election-service` and `candidate-service` do not emit Kafka events yet.
  Kafka is added to the infrastructure when the first service that needs it
  is built (likely voter-service or ballot-service in Batches 5–6).

- The `has-scope` endpoint is a GET, which means it is cacheable. It should
  not be cached at any layer that might serve stale data after an admin's
  scope changes. For now, no caching layer exists. When one is added, it
  must be configured to bypass this endpoint.