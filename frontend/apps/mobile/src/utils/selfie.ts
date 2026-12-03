import type { AxiosInstance } from 'axios';

/**
 * Placeholder sent wherever the old API still expects a "selfieRef" string
 * (e.g. /identity/register). The real photo is uploaded privately with the voter
 * application; the device file path must never be sent as text.
 */
export const SELFIE_UPLOAD_MARKER = 'capture://private-upload';

/** Replace the photo while the application is still pending (needs a logged-in voter). */
export async function uploadSelfie(api: AxiosInstance, voterId: string, localUri: string): Promise<void> {
  const form = new FormData();
  form.append('file', { uri: localUri, name: 'selfie.jpg', type: 'image/jpeg' } as any);
  await api.post(`/voters/${voterId}/selfie`, form, {
    headers: { 'Content-Type': 'multipart/form-data' },
  });
}

/**
 * Fetch the voter's own photo as a data URI (for <Image> and the PDF card).
 * Returns undefined if the voter has no photo.
 */
export async function fetchSelfieDataUri(api: AxiosInstance, voterId: string): Promise<string | undefined> {
  try {
    const res = await api.get<ArrayBuffer>(`/voters/${voterId}/selfie`, { responseType: 'arraybuffer' });
    const type = (res.headers?.['content-type'] as string) || 'image/jpeg';
    return `data:${type};base64,${toBase64(new Uint8Array(res.data))}`;
  } catch (e: any) {
    if (e?.response?.status === 404) return undefined;
    throw e;
  }
}

function toBase64(bytes: Uint8Array): string {
  let bin = '';
  const chunk = 0x8000;
  for (let i = 0; i < bytes.length; i += chunk) {
    bin += String.fromCharCode(...bytes.subarray(i, i + chunk));
  }
  return btoa(bin);
}