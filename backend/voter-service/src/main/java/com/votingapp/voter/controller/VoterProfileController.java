package com.votingapp.voter.controller;

import com.votingapp.voter.client.IdentityServiceClient;
import com.votingapp.voter.dto.VoterProfileResponse;
import com.votingapp.voter.dto.VoterRegistrationRequest;
import com.votingapp.voter.entity.VoterProfile;
import com.votingapp.voter.repository.VoterProfileRepository;
import com.votingapp.voter.security.AuthenticationPrincipal;
import com.votingapp.voter.security.RequestContext;
import com.votingapp.voter.selfie.SelfieImages;
import com.votingapp.voter.selfie.SelfieStorageService;
import com.votingapp.voter.service.VoterProfileService;
import com.votingapp.voter.service.VoterRegistrationService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.util.UUID;

@RestController
@RequestMapping(path = "/voters", produces = MediaType.APPLICATION_JSON_VALUE)
@Tag(name = "Voter Profile", description = "Voter registration and profile management")
public class VoterProfileController {

    private final VoterProfileService service;
    private final VoterRegistrationService registrationService;
    private final VoterProfileRepository repository;
    private final IdentityServiceClient identityClient;
    private final SelfieStorageService selfieStorage;

    public VoterProfileController(VoterProfileService service,
                                  VoterRegistrationService registrationService, VoterProfileRepository repository,
                                  IdentityServiceClient identityClient,
                                  SelfieStorageService selfieStorage) {
        this.service = service;
        this.registrationService = registrationService;
        this.repository = repository;
        this.identityClient = identityClient;
        this.selfieStorage = selfieStorage;
    }

    /**
     * Registration is multipart: the usual form fields plus a "selfie" image file.
     * The photo is validated first, stored privately, and tied to the new profile.
     * If storage fails the profile is removed so the voter can simply retry.
     */
    @PostMapping(path = "/register", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    public VoterProfileResponse register(@Valid @ModelAttribute VoterRegistrationRequest request,
                                         @RequestParam("selfie") MultipartFile selfie) throws IOException {
        if (selfie == null || selfie.isEmpty() || selfie.getSize() > SelfieImages.MAX_BYTES) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "A face photo under 2 MB is required.");
        }
        byte[] photo = selfie.getBytes();
        String photoType = SelfieImages.sniff(photo);
        if (photoType == null) {
            throw new ResponseStatusException(HttpStatus.UNSUPPORTED_MEDIA_TYPE, "Photo must be a JPEG or PNG image.");
        }

        // The account id is resolved on the server from the AIN. A client-supplied
        // request.userId() is ignored: this endpoint is public, so trusting it would let
        // anyone attach a profile to someone else's account.
        UUID effectiveUserId = identityClient
                .findUserIdByAppIdentityNumber(request.appIdentityNumber().trim())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST,
                        "Unknown application identity number. Register your identity first."));

        VoterProfile profile = registrationService.register(
                effectiveUserId,
                request.appIdentityNumber(),
                request.fullName(),
                request.registeredState(),
                request.registeredLga(),
                request.registeredWard(),
                "capture://private-upload"   // server-side marker; the real image is in private storage
        );

        try {
            profile.setSelfiePath(selfieStorage.store(profile.getId(), photo, photoType));
        } catch (RuntimeException e) {
            repository.delete(profile);
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY,
                    "We could not store your photo. Please try again.");
        }

        if (request.email() != null && !request.email().isBlank()) {
            profile.setEmail(request.email().trim().toLowerCase());
        }
        if (request.dateOfBirth() != null && !request.dateOfBirth().isBlank()) {
            profile.setDateOfBirth(request.dateOfBirth().trim());
        }
        profile = repository.saveAndFlush(profile);

        return toResponse(profile);
    }

    @GetMapping("/me")
    @Operation(summary = "Get the current voter's own profile")
    public VoterProfileResponse me() {
        AuthenticationPrincipal caller = RequestContext.requirePrincipal();
        VoterProfile profile = service.findByUserId(caller.userId())
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "No voter profile exists for this user"));
        return toResponse(profile);
    }

    private VoterProfileResponse toResponse(VoterProfile p) {
        return new VoterProfileResponse(
                p.getId(),
                p.getAppIdentityNumber(),
                p.getVoterId(),
                p.getFullName(),
                p.getDateOfBirth(), // <-- Returned to mobile
                p.getRegisteredState(),
                p.getRegisteredLga(),
                p.getRegisteredWard(),
                p.getSenatorialDistrict(),
                p.getFederalConstituency(),
                p.getVerificationStatus(),
                p.isDuplicateSuspect(),
                p.getDuplicateRiskScore(),
                p.getSuspectedOriginalId(),
                p.getSuspectedOriginalVoterId(),
                p.getDuplicateReason(),
                p.getVerifiedAt(),
                p.getRejectionReason(),
                p.getCreatedAt(),
                p.getSelfiePath() != null
        );
    }
}