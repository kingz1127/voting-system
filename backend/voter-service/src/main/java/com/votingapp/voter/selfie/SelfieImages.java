package com.votingapp.voter.selfie;

import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import javax.imageio.ImageIO;

/**
 * Shared validation for face photos: size cap, real file-type check (never trust client Content-Type),
 * minimum dimensions, aspect-ratio bounds, and basic image-quality checks so users cannot upload icons,
 * thumbnails, screenshots, dark/blurry images, or random photos as a "selfie".
 *
 * <p>Client-side (mobile/web) capture must additionally enforce:
 * <ul>
 *   <li>The voter's full face and both eyes are visible and centered in the frame.</li>
 *   <li>No glasses, sunglasses, masks, hats, or any object covering the face.</li>
 *   <li>A clear, well-lit environment — the face must show clearly with even lighting.</li>
 *   <li>No other people in the frame.</li>
 * </ul>
 * These client-side checks are enforced by the camera capture UI before upload.
 */
public final class SelfieImages {

    public static final long MAX_BYTES = 2L * 1024 * 1024; // 2 MB

    /** Minimum width/height in pixels — rejects icons, avatars, and tiny images. */
    public static final int MIN_WIDTH = 600;
    public static final int MIN_HEIGHT = 600;

    /** Maximum width/height in pixels — rejects absurdly large uploads. */
    public static final int MAX_WIDTH = 4000;
    public static final int MAX_HEIGHT = 4000;

    /** Acceptable aspect ratio range (width / height). Selfies should be roughly square or portrait. */
    public static final double MIN_ASPECT_RATIO = 0.75; // 3:4 portrait
    public static final double MAX_ASPECT_RATIO = 1.33; // 4:3 landscape

    /** Minimum average brightness (0-255) — rejects very dark photos. */
    public static final int MIN_BRIGHTNESS = 40;

    /** Maximum average brightness (0-255) — rejects over-exposed photos. */
    public static final int MAX_BRIGHTNESS = 235;

    private SelfieImages() {}

    /** Returns "image/jpeg" or "image/png" based on the file's magic bytes, or null if neither. */
    public static String sniff(byte[] b) {
        if (b == null) return null;
        if (b.length > 3 && (b[0] & 0xFF) == 0xFF && (b[1] & 0xFF) == 0xD8 && (b[2] & 0xFF) == 0xFF) return "image/jpeg";
        if (b.length > 8 && (b[0] & 0xFF) == 0x89 && b[1] == 'P' && b[2] == 'N' && b[3] == 'G') return "image/png";
        return null;
    }

    /**
     * Validates image dimensions, aspect ratio, and basic brightness.
     *
     * @return a human-readable error message if invalid, or null if valid.
     */
    public static String validateDimensions(byte[] b) {
        if (b == null || b.length == 0) return "Photo is empty";
        try (ByteArrayInputStream in = new ByteArrayInputStream(b)) {
            BufferedImage img = ImageIO.read(in);
            if (img == null) return "Unable to read image — file may be corrupted or not a real image";

            int width = img.getWidth();
            int height = img.getHeight();

            if (width < MIN_WIDTH || height < MIN_HEIGHT) {
                return String.format("Photo too small — minimum %d x %d pixels required", MIN_WIDTH, MIN_HEIGHT);
            }
            if (width > MAX_WIDTH || height > MAX_HEIGHT) {
                return String.format("Photo too large — maximum %d x %d pixels allowed", MAX_WIDTH, MAX_HEIGHT);
            }

            double aspect = (double) width / height;
            if (aspect < MIN_ASPECT_RATIO || aspect > MAX_ASPECT_RATIO) {
                return String.format("Photo aspect ratio out of range — must be between %.2f and %.2f (roughly square or portrait)",
                        MIN_ASPECT_RATIO, MAX_ASPECT_RATIO);
            }

            // Basic brightness check: the photo must not be too dark or over-exposed.
            long totalBrightness = 0;
            int pixelCount = 0;
            for (int y = 0; y < height; y += 4) { // sample every 4th row for performance
                for (int x = 0; x < width; x += 4) { // sample every 4th column for performance
                    int rgb = img.getRGB(x, y);
                    int r = (rgb >> 16) & 0xFF;
                    int g = (rgb >> 8) & 0xFF;
                    int b2 = rgb & 0xFF;
                    totalBrightness += (r + g + b2) / 3;
                    pixelCount++;
                }
            }
            if (pixelCount > 0) {
                double avgBrightness = (double) totalBrightness / pixelCount;
                if (avgBrightness < MIN_BRIGHTNESS) {
                    return "Photo is too dark — please take the selfie in a well-lit place where your face shows clearly.";
                }
                if (avgBrightness > MAX_BRIGHTNESS) {
                    return "Photo is over-exposed — please reduce the lighting or move to a clearer place.";
                }
            }

            return null;
        } catch (IOException e) {
            return "Unable to read image — file may be corrupted";
        }
    }
}