import type { AxiosInstance } from 'axios';

/**
 * Placeholder sent wherever the old API still expects a "selfieRef" string
 * (e.g. /identity/register). The real photo is uploaded privately with the voter
 * application; the device file path must never be sent as text.
 */
export const SELFIE_UPLOAD_MARKER = 'capture://private-upload';

/** Minimum selfie dimensions in pixels (mirrors backend SelfieImages). */
export const SELFIE_MIN_WIDTH = 300;
export const SELFIE_MIN_HEIGHT = 300;
/** Maximum selfie dimensions in pixels. */
export const SELFIE_MAX_WIDTH = 4000;
export const SELFIE_MAX_HEIGHT = 4000;
/** Acceptable aspect-ratio range (width / height). */
export const SELFIE_MIN_ASPECT = 0.75;
export const SELFIE_MAX_ASPECT = 1.33;

/** Client-side pre-validation of a selfie image before upload. Returns null if valid, or an error message. */
export function validateSelfieImage(file: File): string | null {
  if (file.size === 0) return 'Photo is empty';
  if (file.size > 2 * 1024 * 1024) return 'Photo must be under 2 MB';
  const type = file.type.toLowerCase();
  if (type !== 'image/jpeg' && type !== 'image/jpg' && type !== 'image/png') {
    return 'Only JPEG or PNG photos are allowed';
  }
  return null;
}

/** Client-side dimension validation using the browser's Image API. Returns null if valid, or an error message. */
export async function validateSelfieDimensions(file: File): Promise<string | null> {
  return new Promise((resolve) => {
    const img = new Image();
    img.onload = () => {
      const { width, height } = img;
      if (width < SELFIE_MIN_WIDTH || height < SELFIE_MIN_HEIGHT) {
        resolve(`Photo too small — minimum ${SELFIE_MIN_WIDTH} x ${SELFIE_MIN_HEIGHT} pixels required`);
        return;
      }
      if (width > SELFIE_MAX_WIDTH || height > SELFIE_MAX_HEIGHT) {
        resolve(`Photo too large — maximum ${SELFIE_MAX_WIDTH} x ${SELFIE_MAX_HEIGHT} pixels allowed`);
        return;
      }
      const aspect = width / height;
      if (aspect < SELFIE_MIN_ASPECT || aspect > SELFIE_MAX_ASPECT) {
        resolve(`Photo aspect ratio out of range — must be between ${SELFIE_MIN_ASPECT.toFixed(2)} and ${SELFIE_MAX_ASPECT.toFixed(2)} (roughly square or portrait)`);
        return;
      }
      resolve(null);
    };
    img.onerror = () => resolve('Unable to read image — file may be corrupted or not a real image');
    img.src = URL.createObjectURL(file);
  });
}

/** Replace the photo while the application is still pending (needs a logged-in voter). */
export async function uploadSelfie(api: AxiosInstance, voterId: string, localUri: string): Promise<void> {
  // Fetch the file from the local URI so we can validate it client-side first
  const res = await fetch(localUri);
  if (!res.ok) throw new Error('Could not read the selected photo');
  const blob = await res.blob();
  const file = new File([blob], 'selfie.jpg', { type: 'image/jpeg' });

  const basicErr = validateSelfieImage(file);
  if (basicErr) throw new Error(basicErr);

  const dimErr = await validateSelfieDimensions(file);
  if (dimErr) throw new Error(dimErr);

  const form = new FormData();
  form.append('file', file);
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