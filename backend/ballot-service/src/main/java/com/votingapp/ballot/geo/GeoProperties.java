package com.votingapp.ballot.geo;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.time.Duration;

/** app.geo.* settings (see application.yml). */
@Component
public class GeoProperties {

    private final boolean enforcement;
    private final String passSecret;
    private final Duration passTtl;
    private final double maxAccuracyMeters;
    private final Duration maxFixAge;
    private final double borderBufferMeters;
    private final double countryBufferMeters;
    private final String countryCode;
    private final int trustedProxies;
    private final String geoipDbPath;
    private final boolean requireIpDatabase;
    private final String torExitListPath;
    private final String datacenterCidrsPath;
    private final String boundariesDir;
    private final boolean allowPrivateIp;

    public GeoProperties(
            @Value("${app.geo.enforcement:false}") boolean enforcement,
            @Value("${app.geo.pass-secret:}") String passSecret,
            @Value("${app.geo.pass-ttl:PT5M}") Duration passTtl,
            @Value("${app.geo.max-accuracy-m:500}") double maxAccuracyMeters,
            @Value("${app.geo.max-fix-age:PT2M}") Duration maxFixAge,
            @Value("${app.geo.border-buffer-m:300}") double borderBufferMeters,
            @Value("${app.geo.country-buffer-m:5000}") double countryBufferMeters,
            @Value("${app.geo.country-code:NG}") String countryCode,
            @Value("${app.geo.trusted-proxies:1}") int trustedProxies,
            @Value("${app.geo.geoip-db-path:}") String geoipDbPath,
            @Value("${app.geo.require-ip-database:true}") boolean requireIpDatabase,
            @Value("${app.geo.tor-exit-list-path:}") String torExitListPath,
            @Value("${app.geo.datacenter-cidrs-path:}") String datacenterCidrsPath,
            @Value("${app.geo.boundaries-dir:}") String boundariesDir,
            @Value("${app.geo.allow-private-ip:false}") boolean allowPrivateIp) {
        this.enforcement = enforcement;
        this.passSecret = passSecret;
        this.passTtl = passTtl;
        this.maxAccuracyMeters = maxAccuracyMeters;
        this.maxFixAge = maxFixAge;
        this.borderBufferMeters = borderBufferMeters;
        this.countryBufferMeters = countryBufferMeters;
        this.countryCode = countryCode;
        this.trustedProxies = trustedProxies;
        this.geoipDbPath = geoipDbPath;
        this.requireIpDatabase = requireIpDatabase;
        this.torExitListPath = torExitListPath;
        this.datacenterCidrsPath = datacenterCidrsPath;
        this.boundariesDir = boundariesDir;
        this.allowPrivateIp = allowPrivateIp;
    }

    public boolean enforcement() { return enforcement; }
    public String passSecret() { return passSecret; }
    public Duration passTtl() { return passTtl; }
    public double maxAccuracyMeters() { return maxAccuracyMeters; }
    public Duration maxFixAge() { return maxFixAge; }
    public double borderBufferMeters() { return borderBufferMeters; }
    public double countryBufferMeters() { return countryBufferMeters; }
    public String countryCode() { return countryCode; }
    public int trustedProxies() { return trustedProxies; }
    public String geoipDbPath() { return geoipDbPath; }
    public boolean requireIpDatabase() { return requireIpDatabase; }
    public String torExitListPath() { return torExitListPath; }
    public String datacenterCidrsPath() { return datacenterCidrsPath; }
    public String boundariesDir() { return boundariesDir; }
    public boolean allowPrivateIp() { return allowPrivateIp; }
}
