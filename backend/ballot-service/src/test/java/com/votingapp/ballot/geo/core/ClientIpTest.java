package com.votingapp.ballot.geo.core;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ClientIpTest {

    private static String ip(String xff, String remote, int proxies) {
        return ClientIp.resolve(xff, remote, proxies).map(a -> a.getHostAddress()).orElse(null);
    }

    @Test
    void takesTheAddressTheTrustedProxyAppended_notWhatTheClientClaimed() {
        // the client sent "41.58.0.1"; the gateway appended the address it really saw
        assertEquals("203.0.113.9", ip("41.58.0.1, 203.0.113.9", "10.0.0.5", 1));
    }

    @Test
    void countsFromTheRightWhenMoreProxiesAreTrusted() {
        assertEquals("41.58.0.1", ip("41.58.0.1, 203.0.113.9", "10.0.0.5", 2));
    }

    @Test
    void fallsBackToTheSocketAddressWithoutTheHeader() {
        assertEquals("203.0.113.9", ip(null, "203.0.113.9", 1));
        assertEquals("203.0.113.9", ip("  ", "203.0.113.9", 1));
        assertEquals("203.0.113.9", ip("1.1.1.1", "203.0.113.9", 2)); // fewer hops than trusted proxies
    }

    @Test
    void parsesPortsBracketsAndIpv6() {
        assertEquals("203.0.113.9", ip("203.0.113.9:51234", "0.0.0.0", 1));
        assertEquals("0:0:0:0:0:0:0:1", ip("[::1]:8080", "0.0.0.0", 1));
        assertEquals("2001:db8:0:0:0:0:0:1", ip("2001:db8::1", "0.0.0.0", 1));
    }

    @Test
    void neverResolvesHostnamesAndRejectsGarbage() {
        assertEquals(null, ip("evil.example.com", "evil.example.com", 1));
        assertEquals(null, ip("999.1.1.1", "999.1.1.1", 1));
        assertEquals(null, ip("1.2.3", "1.2.3", 1));
        assertEquals(null, ip(null, null, 1));
    }

    @Test
    void classifiesPrivateAndPublicAddresses() {
        for (String p : new String[]{"10.0.0.1", "192.168.1.1", "172.16.5.4", "127.0.0.1", "169.254.1.1", "100.64.0.1", "::1", "fd00::1"}) {
            assertTrue(ClientIp.isPrivate(ClientIp.parseLiteral(p).orElseThrow()), p + " should be private");
        }
        for (String p : new String[]{"41.58.0.9", "8.8.8.8", "2001:4860:4860::8888", "100.128.0.1"}) {
            assertFalse(ClientIp.isPrivate(ClientIp.parseLiteral(p).orElseThrow()), p + " should be public");
        }
    }
}
