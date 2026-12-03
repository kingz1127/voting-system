package com.votingapp.voter.selfie;

/** Shared validation for face photos: size cap and real file-type check (never trust client Content-Type). */
public final class SelfieImages {

    public static final long MAX_BYTES = 2L * 1024 * 1024; // 2 MB

    private SelfieImages() {}

    /** Returns "image/jpeg" or "image/png" based on the file's magic bytes, or null if neither. */
    public static String sniff(byte[] b) {
        if (b == null) return null;
        if (b.length > 3 && (b[0] & 0xFF) == 0xFF && (b[1] & 0xFF) == 0xD8 && (b[2] & 0xFF) == 0xFF) return "image/jpeg";
        if (b.length > 8 && (b[0] & 0xFF) == 0x89 && b[1] == 'P' && b[2] == 'N' && b[3] == 'G') return "image/png";
        return null;
    }
}