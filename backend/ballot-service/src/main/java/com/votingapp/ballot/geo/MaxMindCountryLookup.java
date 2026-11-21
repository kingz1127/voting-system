package com.votingapp.ballot.geo;

import com.maxmind.geoip2.DatabaseReader;
import com.maxmind.geoip2.exception.GeoIp2Exception;
import com.maxmind.geoip2.model.CountryResponse;
import com.votingapp.ballot.geo.core.IpCountryLookup;

import java.io.Closeable;
import java.io.File;
import java.io.IOException;
import java.net.InetAddress;
import java.util.Optional;

/**
 * Country lookup from a MaxMind GeoLite2-Country (or GeoIP2-Country) .mmdb file.
 * Fully offline: no IP address ever leaves this server.
 */
public final class MaxMindCountryLookup implements IpCountryLookup, Closeable {

    private final DatabaseReader reader;

    public MaxMindCountryLookup(File mmdb) throws IOException {
        this.reader = new DatabaseReader.Builder(mmdb).build();
    }

    @Override
    public Optional<String> country(InetAddress ip) {
        try {
            Optional<CountryResponse> response = reader.tryCountry(ip);
            return response.map(r -> r.getCountry().getIsoCode());
        } catch (IOException | GeoIp2Exception e) {
            return Optional.empty();
        }
    }

    @Override
    public void close() throws IOException {
        reader.close();
    }
}
