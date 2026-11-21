package com.votingapp.ballot.geo.core;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CidrSetTest {

    private static boolean has(CidrSet set, String ip) {
        return set.contains(ClientIp.parseLiteral(ip).orElseThrow());
    }

    @Test
    void matchesSingleAddressesAndRanges() {
        CidrSet set = CidrSet.parse(List.of("203.0.113.7", "198.51.100.0/24", "10.16.0.0/20"));
        assertTrue(has(set, "203.0.113.7"));
        assertFalse(has(set, "203.0.113.8"));
        assertTrue(has(set, "198.51.100.200"));
        assertFalse(has(set, "198.51.101.1"));
        // /20 is not byte aligned: 10.16.0.0 - 10.16.15.255
        assertTrue(has(set, "10.16.15.255"));
        assertFalse(has(set, "10.16.16.0"));
    }

    @Test
    void matchesIpv6RangesAndKeepsFamiliesApart() {
        CidrSet set = CidrSet.parse(List.of("2001:db8::/32"));
        assertTrue(has(set, "2001:db8:ffff::1"));
        assertFalse(has(set, "2001:db9::1"));
        assertFalse(has(set, "32.1.13.184"), "an IPv4 address must never match an IPv6 range");
    }

    @Test
    void ignoresCommentsBlankLinesAndMalformedEntries() {
        CidrSet set = CidrSet.parse(List.of("# tor exit nodes", "", "  ", "not-an-ip", "1.2.3.4/99", "1.2.3.4/x", "5.6.7.8 # trailing comment"));
        assertEquals(1, set.size());
        assertTrue(has(set, "5.6.7.8"));
    }

    @Test
    void emptySetMatchesNothing() {
        assertFalse(has(CidrSet.empty(), "8.8.8.8"));
    }
}
