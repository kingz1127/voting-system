/**
 * Contract: GET /parties (api-reference.md, Batch 11.3).
 * `logoRef` is an S3 URI (`s3://bucket/key`) — an unresolved upload story
 * for the frontend. Display placeholder if undefined.
 */
export interface Party {
  id: string;
  name: string;
  logoRef?: string | null;
}