package com.votingapp.auth.identity.service.impl;

import com.votingapp.auth.identity.dto.AdminIdentityPage;
import com.votingapp.auth.identity.dto.AdminIdentityResponse;
import com.votingapp.auth.identity.dto.AdminIdentityReviewRequest;
import com.votingapp.auth.identity.dto.IdentityEmailResendResponse;
import com.votingapp.auth.identity.entity.IdentityRegistration;
import com.votingapp.auth.identity.enums.IdentityStatus;
import com.votingapp.auth.identity.exception.IdentityNotFoundException;
import com.votingapp.auth.identity.repository.IdentityRegistrationRepository;
import com.votingapp.auth.identity.service.AdminIdentityService;
import com.votingapp.auth.identity.service.EmailVerificationService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.util.Arrays;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Service
public class AdminIdentityServiceImpl implements AdminIdentityService {

    private static final Logger log = LoggerFactory.getLogger(AdminIdentityServiceImpl.class);
    private static final int MAX_PAGE_SIZE = 100;

    private final IdentityRegistrationRepository identities;
    private final EmailVerificationService emailVerification;
    private final Clock clock;

    public AdminIdentityServiceImpl(IdentityRegistrationRepository identities,
                                    EmailVerificationService emailVerification,
                                    Clock clock) {
        this.identities = identities;
        this.emailVerification = emailVerification;
        this.clock = clock;
    }

    @Override
    @Transactional(readOnly = true)
    public AdminIdentityPage list(String status, String search, int page, int size) {
        List<IdentityStatus> statuses = parseStatus(status);
        String q = "%" + (search == null ? "" : search.trim().toLowerCase()) + "%";
        int safeSize = Math.min(Math.max(size, 1), MAX_PAGE_SIZE);

        Page<IdentityRegistration> result = identities.search(
                statuses, q,
                PageRequest.of(Math.max(page, 0), safeSize, Sort.by(Sort.Direction.DESC, "createdAt")));

        Map<String, Long> counts = new LinkedHashMap<>();
        Arrays.stream(IdentityStatus.values()).forEach(s -> counts.put(s.name(), 0L));
        identities.countByStatus().forEach(c -> counts.put(c.getStatus().name(), c.getTotal()));

        return new AdminIdentityPage(
                result.getContent().stream().map(AdminIdentityResponse::from).toList(),
                result.getNumber(), result.getSize(), result.getTotalElements(),
                result.getTotalPages(), counts);
    }

    @Override
    @Transactional(readOnly = true)
    public AdminIdentityResponse get(UUID id) {
        return AdminIdentityResponse.from(find(id));
    }

    @Override
    @Transactional
    public AdminIdentityResponse review(UUID id, AdminIdentityReviewRequest request, UUID reviewerId) {
        IdentityRegistration identity = find(id);
        Instant now = Instant.now(clock);
        String note = request.note() == null ? null : request.note().trim();

        if (request.action() != AdminIdentityReviewRequest.Action.RESTORE
                && (note == null || note.isEmpty())) {
            throw new IllegalArgumentException("A note is required to flag or revoke an identity");
        }

        switch (request.action()) {
            case FLAG_DUPLICATE -> identity.flagDuplicate(note, reviewerId, now);
            case REVOKE -> identity.revoke(note, reviewerId, now);
            case RESTORE -> identity.restore(note, reviewerId, now);
        }
        identities.save(identity);
        log.info("AUDIT identity review: id={} ain={} action={} by={}",
                id, identity.getAppIdentityNumber(), request.action(), reviewerId);
        return AdminIdentityResponse.from(identity);
    }

    @Override
    public IdentityEmailResendResponse resendVerification(UUID id, String correlationId) {
        find(id); // 404 if missing
        return emailVerification.resend(id, correlationId);
    }

    private IdentityRegistration find(UUID id) {
        return identities.findById(id)
                .orElseThrow(() -> new IdentityNotFoundException("No identity found for id " + id));
    }

    private static List<IdentityStatus> parseStatus(String status) {
        if (status == null || status.isBlank() || status.equalsIgnoreCase("ALL")) {
            return Arrays.asList(IdentityStatus.values());
        }
        try {
            return List.of(IdentityStatus.valueOf(status.trim().toUpperCase()));
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException("Unknown status: " + status);
        }
    }
}
