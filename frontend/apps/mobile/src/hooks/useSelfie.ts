import { useQuery } from '@tanstack/react-query';
import { api } from '../api/client';
import { fetchSelfieDataUri } from '../utils/selfie';

/** The signed-in voter's own face photo as a data URI (undefined while loading / if none). */
export function useSelfieDataUri(voterId?: string, hasSelfie?: boolean) {
  const q = useQuery({
    queryKey: ['voter', 'selfie', voterId],
    queryFn: () => fetchSelfieDataUri(api, voterId!),
    enabled: !!voterId && !!hasSelfie,
    staleTime: 5 * 60_000,
    retry: 1,
  });
  return q.data;
}