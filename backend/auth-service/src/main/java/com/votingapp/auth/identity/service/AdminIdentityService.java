package com.votingapp.auth.identity.service;

import com.votingapp.auth.identity.dto.AdminIdentityPage;
import com.votingapp.auth.identity.dto.AdminIdentityResponse;
import com.votingapp.auth.identity.dto.AdminIdentityReviewRequest;
import com.votingapp.auth.identity.dto.IdentityEmailResendResponse;

import java.util.UUID;

public interface AdminIdentityService {
    AdminIdentityPage list(String status, String search, int page, int size);
    AdminIdentityResponse get(UUID id);
    AdminIdentityResponse review(UUID id, AdminIdentityReviewRequest request, UUID reviewerId);
    IdentityEmailResendResponse resendVerification(UUID id, String correlationId);
}
