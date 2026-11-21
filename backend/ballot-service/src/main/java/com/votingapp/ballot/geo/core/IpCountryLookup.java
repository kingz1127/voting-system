package com.votingapp.ballot.geo.core;

import java.net.InetAddress;
import java.util.Optional;

/** ISO country code (e.g. "NG") for an IP address, from an OFFLINE database. */
public interface IpCountryLookup {
    Optional<String> country(InetAddress ip);
}
