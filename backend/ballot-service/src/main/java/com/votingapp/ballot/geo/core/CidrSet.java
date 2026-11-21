package com.votingapp.ballot.geo.core;

import java.net.InetAddress;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;

/** A set of IPv4/IPv6 addresses and CIDR ranges (Tor exit nodes, datacenter/VPN hosting ranges). */
public final class CidrSet {

    private record Net(byte[] network, int prefix) {
        boolean matches(byte[] addr) {
            if (addr.length != network.length) {
                return false;
            }
            int full = prefix / 8;
            for (int i = 0; i < full; i++) {
                if (addr[i] != network[i]) {
                    return false;
                }
            }
            int rem = prefix % 8;
            if (rem == 0) {
                return true;
            }
            int mask = (0xFF << (8 - rem)) & 0xFF;
            return (addr[full] & mask) == (network[full] & mask);
        }
    }

    private final List<Net> nets;

    private CidrSet(List<Net> nets) {
        this.nets = nets;
    }

    public static CidrSet empty() {
        return new CidrSet(List.of());
    }

    /**
     * One entry per line: "203.0.113.7" or "203.0.113.0/24" or "2001:db8::/32".
     * Blank lines and '#' comments are ignored; malformed lines are skipped.
     */
    public static CidrSet parse(Collection<String> lines) {
        List<Net> out = new ArrayList<>();
        for (String raw : lines) {
            String line = raw == null ? "" : raw.trim();
            int hash = line.indexOf('#');
            if (hash >= 0) {
                line = line.substring(0, hash).trim();
            }
            if (line.isEmpty()) {
                continue;
            }
            String addr = line;
            Integer prefix = null;
            int slash = line.indexOf('/');
            if (slash >= 0) {
                addr = line.substring(0, slash).trim();
                try {
                    prefix = Integer.parseInt(line.substring(slash + 1).trim());
                } catch (NumberFormatException e) {
                    continue;
                }
            }
            var parsed = ClientIp.parseLiteral(addr);
            if (parsed.isEmpty()) {
                continue;
            }
            byte[] bytes = parsed.get().getAddress();
            int max = bytes.length * 8;
            int p = prefix == null ? max : prefix;
            if (p < 0 || p > max) {
                continue;
            }
            out.add(new Net(bytes, p));
        }
        return new CidrSet(out);
    }

    public boolean contains(InetAddress ip) {
        byte[] b = ip.getAddress();
        for (Net n : nets) {
            if (n.matches(b)) {
                return true;
            }
        }
        return false;
    }

    public int size() {
        return nets.size();
    }
}
