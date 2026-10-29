/**
 * Error shape per api-reference.md "Error response shape"
 * (RFC 9457 Problem Details + timestamp + correlationId + errors).
 * Backend contract: Batch 11.3.
 */
export interface ApiErrorResponse {
  type: string;                 // e.g. "about:blank"
  title: string;                // e.g. "Unauthorized"
  status: number;
  detail: string;               // user-safe message — display this
  instance: string;             // request path
  timestamp: string;            // ISO 8601
  correlationId: string;        // for support; echo in bug reports
  errors?: Record<string, string>; // field name → message (validation)
}

/**
 * Paginated list per api-reference.md (/voters/pending-review, /audit).
 * Backend returns content + totalElements + totalPages only.
 * `page` and `size` are optional — the backend doesn't echo them today.
 */
export interface PageResponse<T> {
  content: T[];
  totalElements: number;
  totalPages: number;
  page?: number;
  size?: number;
}