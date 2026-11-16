package com.votingapp.election.storage;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.regex.Pattern;

/**
 * Deletes uploaded files (candidate photos) that were stored by UploadController.
 * UploadController names files {@code <uuid>.<png|jpg|webp>} and stores the
 * public URL {@code <public-base>/<filename>} in candidate.photo_ref, so a
 * photo_ref maps back to exactly one file.
 *
 * Only filenames matching that exact pattern are ever deleted (no path
 * traversal: the name is taken after the last '/', validated, then resolved
 * under the upload directory and checked to stay inside it).
 */
@Component
public class UploadStorage {

    private static final Logger log = LoggerFactory.getLogger(UploadStorage.class);
    private static final Pattern SAFE_NAME =
            Pattern.compile("^[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}\\.(png|jpg|webp)$");

    private final Path root;

    public UploadStorage(@Value("${app.uploads.dir:./uploads/candidate-photos}") String uploadDir) {
        this.root = Paths.get(uploadDir).toAbsolutePath().normalize();
    }

    /** @return true if a file was deleted. Never throws; failures are logged. */
    public boolean deleteByRef(String photoRef) {
        if (photoRef == null || photoRef.isBlank()) {
            return false;
        }
        String ref = photoRef.trim();
        String name = ref.substring(ref.lastIndexOf('/') + 1);
        if (!SAFE_NAME.matcher(name).matches()) {
            log.warn("Skipping upload delete: unexpected file name in photo_ref");
            return false;
        }
        Path target = root.resolve(name).normalize();
        if (!target.startsWith(root)) {
            log.warn("Skipping upload delete: path escapes upload dir");
            return false;
        }
        try {
            return Files.deleteIfExists(target);
        } catch (IOException e) {
            log.error("Could not delete upload {}: {}", name, e.getMessage());
            return false;
        }
    }
}
