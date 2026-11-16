package com.votingapp.auth.identity.dto;

import java.util.List;
import java.util.Map;

public record AdminIdentityPage(
        List<AdminIdentityResponse> items,
        int page,
        int size,
        long totalItems,
        int totalPages,
        Map<String, Long> countsByStatus
) {}
