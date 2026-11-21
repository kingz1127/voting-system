package com.votingapp.ballot.geo.core;

import java.net.InetAddress;
import java.net.UnknownHostException;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.regex.Pattern;

/**
 * Works out the caller's IP address and never performs a DNS lookup.
 *
 * X-Forwarded-For is client-controlled at its LEFT end: anyone can send
 * "X-Forwarded-For: 41.58.0.1". Each trusted proxy APPENDS the address it saw,
 * so the trustworthy value is counted from the RIGHT (trustedProxies = 1 when
 * only the API gateway sits in front of the service).
 */
public final class ClientIp {

    private static final Pattern IPV4 = Pattern.compile("^(\\d{1,3})\\.(\\d{1,3})\\.(\\d{1,3})\\.(\\d{1,3})$");
    private static final Pattern IPV6_CHARS = Pattern.compile("^[0-9a-fA-F:.]+$");

    private ClientIp() {
    }

    public static Optional<InetAddress> resolve(String xForwardedFor, String remoteAddr, int trustedProxies) {
        List<String> hops = new ArrayList<>();
        if (xForwardedFor != null) {
            for (String part : xForwardedFor.split(",")) {
                String t = part.trim();
                if (!t.isEmpty()) {
                    hops.add(t);
                }
            }
        }
        String candidate;
        if (trustedProxies > 0 && hops.size() >= trustedProxies) {
            candidate = hops.get(hops.size() - trustedProxies);
        } else {
            candidate = remoteAddr;
        }
        return parseLiteral(candidate);
    }

    /** Parses an IP literal ("1.2.3.4", "1.2.3.4:5000", "[::1]:80", "2001:db8::1"). Returns empty for anything else. */
    public static Optional<InetAddress> parseLiteral(String raw) {
        if (raw == null) {
            return Optional.empty();
        }
        String s = raw.trim();
        if (s.isEmpty()) {
            return Optional.empty();
        }
        if (s.startsWith("[")) {
            int end = s.indexOf(']');
            if (end < 0) {
                return Optional.empty();
            }
            s = s.substring(1, end);
        } else if (s.indexOf(':') >= 0 && s.indexOf(':') == s.lastIndexOf(':') && s.contains(".")) {
            s = s.substring(0, s.indexOf(':')); // "1.2.3.4:5000"
        }
        int zone = s.indexOf('%');
        if (zone >= 0) {
            s = s.substring(0, zone);
        }
        try {
            var m = IPV4.matcher(s);
            if (m.matches()) {
                byte[] b = new byte[4];
                for (int i = 0; i < 4; i++) {
                    int v = Integer.parseInt(m.group(i + 1));
                    if (v > 255) {
                        return Optional.empty();
                    }
                    b[i] = (byte) v;
                }
                return Optional.of(InetAddress.getByAddress(b));
            }
            if (s.indexOf(':') >= 0 && IPV6_CHARS.matcher(s).matches()) {
                return Optional.of(InetAddress.getByName(s)); // a ':' literal never triggers DNS
            }
        } catch (UnknownHostException | NumberFormatException e) {
            return Optional.empty();
        }
        return Optional.empty();
    }

    /** Loopback, private, link-local, unique-local (fc00::/7), carrier-grade NAT (100.64/10) and unspecified. */
    public static boolean isPrivate(InetAddress a) {
        if (a.isAnyLocalAddress() || a.isLoopbackAddress() || a.isLinkLocalAddress()
                || a.isSiteLocalAddress() || a.isMulticastAddress()) {
            return true;
        }
        byte[] b = a.getAddress();
        if (b.length == 16) {
            return (b[0] & 0xFE) == 0xFC;
        }
        return b.length == 4 && (b[0] & 0xFF) == 100 && (b[1] & 0xC0) == 64;
    }
}
