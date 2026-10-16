package com.votingapp.common.dto;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class PageResponseTest {

    @Test
    void computesTotalPagesWithRemainder() {
        PageResponse<String> p = PageResponse.of(List.of("a", "b"), 0, 10, 25);
        assertEquals(3, p.totalPages());
        assertEquals(25, p.totalElements());
        assertEquals(2, p.content().size());
    }

    @Test
    void computesTotalPagesExactlyDivisible() {
        PageResponse<String> p = PageResponse.of(List.of("a"), 0, 10, 20);
        assertEquals(2, p.totalPages());
    }

    @Test
    void computesZeroPagesForEmpty() {
        PageResponse<String> p = PageResponse.of(List.of(), 0, 10, 0);
        assertEquals(0, p.totalPages());
    }

    @Test
    void rejectsZeroSize() {
        assertThrows(IllegalArgumentException.class,
                () -> PageResponse.of(List.of(), 0, 0, 0));
    }

    @Test
    void rejectsNegativeSize() {
        assertThrows(IllegalArgumentException.class,
                () -> PageResponse.of(List.of(), 0, -5, 0));
    }

    @Test
    void rejectsNegativePage() {
        assertThrows(IllegalArgumentException.class,
                () -> PageResponse.of(List.of(), -1, 10, 0));
    }

    @Test
    void rejectsNegativeTotal() {
        assertThrows(IllegalArgumentException.class,
                () -> PageResponse.of(List.of(), 0, 10, -1));
    }

    @Test
    void copiesContentImmutably() {
        List<String> mutable = new ArrayList<>();
        mutable.add("x");
        PageResponse<String> p = PageResponse.of(mutable, 0, 10, 1);
        mutable.add("y");
        assertEquals(1, p.content().size());
    }
}