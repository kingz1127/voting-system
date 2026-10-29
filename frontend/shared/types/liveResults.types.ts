/**
 * Contract: WS /ws topic /topic/live-results/{cycleId}/{officeId}
 * and GET /live-results/{cycleId}/{officeId}/snapshot.
 *
 * Per api-reference.md: while an election is open, only aggregate
 * turnout is broadcast (no per-candidate counts) unless the backend's
 * `results-visible-before-close=true` is set. After close, per-
 * candidate counts are included. Our UI must handle both shapes.
 */
export interface LiveResultsMessage {
  electionCycleId: string;
  officeId: string;
  candidateId: string;
  newCount: number;
  currentHash: string;
  updatedAt: string;
}

export type LiveConnectionStatus =
  | 'connecting'
  | 'connected'
  | 'reconnecting'
  | 'disconnected';