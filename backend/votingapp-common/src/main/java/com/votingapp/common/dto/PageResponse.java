package com.votingapp.common.dto;

import java.util.List;

/**
 * Generic paginated response.
 *
 * Controllers MUST cap `size` at a service-defined maximum (typically 100).
 * This record does not enforce that — the controller does.
 *
 * Invariants (enforced at construction):
 *   - size > 0
 *   - page >= 0
 *   - totalElements >= 0
 *   - content is non-null and contains no null elements
 *   - totalPages is derived, never supplied
 *
 * The static factory validates BEFORE performing arithmetic, so an invalid
 * `size` produces IllegalArgumentException, not ArithmeticException.
 */
public record PageResponse<T>(
        List<T> content,
        int page,
        int size,
        long totalElements,
        int totalPages
) {

    public PageResponse {
        if (content == null) {
            throw new IllegalArgumentException("content must not be null");
        }
        if (size <= 0) {
            throw new IllegalArgumentException("size must be positive");
        }
        if (page < 0) {
            throw new IllegalArgumentException("page must be zero or greater");
        }
        if (totalElements < 0) {
            throw new IllegalArgumentException("totalElements must be zero or greater");
        }
        if (totalPages < 0) {
            throw new IllegalArgumentException("totalPages must be zero or greater");
        }
        // Rejects null elements; returns an unmodifiable copy.
        content = List.copyOf(content);
    }

    /**
     * Build a page, deriving {@code totalPages} from {@code totalElements} and {@code size}.
     *
     * Validates inputs before computing totalPages so that invalid input
     * always surfaces as IllegalArgumentException.
     */
    public static <T> PageResponse<T> of(List<T> content,
                                         int page,
                                         int size,
                                         long totalElements) {
        if (content == null) {
            throw new IllegalArgumentException("content must not be null");
        }
        if (size <= 0) {
            throw new IllegalArgumentException("size must be positive");
        }
        if (page < 0) {
            throw new IllegalArgumentException("page must be zero or greater");
        }
        if (totalElements < 0) {
            throw new IllegalArgumentException("totalElements must be zero or greater");
        }
        long pages = (totalElements + size - 1) / size;
        // Defensive: an absurd totalElements could overflow int. Cap at Integer.MAX_VALUE.
        int totalPages = pages > Integer.MAX_VALUE ? Integer.MAX_VALUE : (int) pages;
        return new PageResponse<>(content, page, size, totalElements, totalPages);
    }
}