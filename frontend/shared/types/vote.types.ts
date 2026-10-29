/**
 * Contract: POST /votes (api-reference.md).
 *
 * `clientIdempotencyKey` is accepted by the backend but NOT yet used
 * for deduplication — the doc says: "Retries after network failures
 * should therefore be handled carefully until idempotency support is
 * implemented."
 *
 * Our client generates a fresh key per submit action so that when the
 * backend starts honoring it, dedup will be correct without a client
 * change. The client does NOT auto-retry on network failure — it shows
 * an honest uncertainty screen. See VoteConfirmPage.
 */
export interface CastVoteRequest {
  electionCycleId: string;
  officeId: string;
  candidateId: string;
  clientIdempotencyKey?: string;
}

export interface CastVoteResponse {
  ballotToken: string;
  acceptedAt: string; // ISO 8601
}