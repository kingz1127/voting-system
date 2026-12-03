import { useQuery } from '@tanstack/react-query';
import { api } from '../api/client';

/** Fetch the signed-in voter's selfie photo as a base64 data URI. Returns undefined if none. */
export function useSelfieDataUri(voterId?: string, hasSelfie?: boolean) {
  const q = useQuery({
    queryKey: ['voter', 'selfie', voterId],
    queryFn: async () => {
      if (!voterId || !hasSelfie) return undefined;
      const res = await api.get<ArrayBuffer>(`/voters/${voterId}/selfie`, {
        responseType: 'arraybuffer',
      });
      const type = (res.headers?.['content-type'] as string) || 'image/jpeg';
      return `data:${type};base64,${toBase64(new Uint8Array(res.data))}`;
    },
    enabled: !!voterId && !!hasSelfie,
    staleTime: 5 * 60_000,
    retry: 1,
  });
  return q.data;
}

function toBase64(bytes: Uint8Array): string {
  let bin = '';
  const chunk = 0x8000;
  for (let i = 0; i < bytes.length; i += chunk) {
    bin += String.fromCharCode(...bytes.subarray(i, i + chunk));
  }
  return btoa(bin);
}
