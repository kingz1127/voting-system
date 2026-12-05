package com.votingapp.voter.selfie;

import com.votingapp.common.enums.UserRole;
import com.votingapp.voter.entity.VoterProfile;
import com.votingapp.voter.enums.VerificationStatus;
import com.votingapp.voter.repository.VoterProfileRepository;
import com.votingapp.voter.security.AuthenticationPrincipal;
import com.votingapp.voter.security.RequestContext;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

import java.io.IOException;
import java.util.UUID;

/**
 * Face photo endpoints. Access: the voter who owns the profile, or ADMIN / SUPER_ADMIN.
 * The first photo is uploaded as part of POST /voters/register; POST here lets the owner
 * replace it while the application is still pending.
 */
@RestController
@RequestMapping("/voters/{id}/selfie")
public class VoterSelfieController {

    private final SelfieStorageService storage;
    private final VoterProfileRepository voters;

    public VoterSelfieController(SelfieStorageService storage, VoterProfileRepository voters) {
        this.storage = storage;
        this.voters = voters;
    }

    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<Void> replace(@PathVariable UUID id,
                                        @RequestParam("file") MultipartFile file) throws IOException {
        VoterProfile voter = find(id);
        requireOwnerOrReviewer(voter);
        if (voter.getVerificationStatus() != VerificationStatus.PENDING_VERIFICATION) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Photo can only be changed while the application is pending");
        }
        if (file.isEmpty() || file.getSize() > SelfieImages.MAX_BYTES) {
            throw new ResponseStatusException(HttpStatus.PAYLOAD_TOO_LARGE, "Photo must be under 2 MB");
        }
        byte[] bytes = file.getBytes();
        String type = SelfieImages.sniff(bytes);
        if (type == null) {
            throw new ResponseStatusException(HttpStatus.UNSUPPORTED_MEDIA_TYPE, "Only JPEG or PNG allowed");
        }
        String dimError = SelfieImages.validateDimensions(bytes);
        if (dimError != null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, dimError);
        }
        String oldPath = voter.getSelfiePath();
        String newPath = storage.store(id, bytes, type);
        if (oldPath != null && !oldPath.equals(newPath)) storage.delete(oldPath);
        voter.setSelfiePath(newPath);
        voters.save(voter);
        return ResponseEntity.noContent().build();
    }

    @GetMapping
    public ResponseEntity<byte[]> get(@PathVariable UUID id) {
        VoterProfile voter = find(id);
        requireOwnerOrReviewer(voter);
        if (voter.getSelfiePath() == null) throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        byte[] bytes = storage.load(voter.getSelfiePath())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        String type = SelfieImages.sniff(bytes);
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(type == null ? "image/jpeg" : type))
                .cacheControl(CacheControl.noStore())
                .header("X-Content-Type-Options", "nosniff")
                .body(bytes);
    }

    @DeleteMapping
    public ResponseEntity<Void> delete(@PathVariable UUID id) {
        VoterProfile voter = find(id);
        requireOwnerOrReviewer(voter);
        if (voter.getSelfiePath() != null) {
            storage.delete(voter.getSelfiePath());
            voter.setSelfiePath(null);
            voters.save(voter);
        }
        return ResponseEntity.noContent().build();
    }

    private VoterProfile find(UUID id) {
        return voters.findById(id).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
    }

    private void requireOwnerOrReviewer(VoterProfile voter) {
        AuthenticationPrincipal caller = RequestContext.currentPrincipal();
        if (caller == null) throw new ResponseStatusException(HttpStatus.UNAUTHORIZED);
        // SUPPORT owns the voter review queue and needs to view selfies to verify identity.
        boolean reviewer = caller.role() == UserRole.ADMIN
                || caller.role() == UserRole.SUPER_ADMIN
                || caller.role() == UserRole.SUPPORT;
        boolean owner = voter.getUserId() != null && voter.getUserId().equals(caller.userId());
        if (!reviewer && !owner) throw new ResponseStatusException(HttpStatus.FORBIDDEN);
    }
}