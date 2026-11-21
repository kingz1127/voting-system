package com.votingapp.ballot.geo.core;

import com.votingapp.ballot.geo.core.GeoDecisionEngine.Input;

import java.time.Instant;

/** Test helper: a voter registered in Lagos / Ikeja, standing in Ikeja on a normal Nigerian IP. */
final class InputBuilder {

    static final Instant NOW = Instant.parse("2027-02-20T10:00:00Z");

    private Double lat = 2.5;
    private Double lng = 2.5;
    private Double accuracy = 10.0;
    private Instant capturedAt = NOW.minusSeconds(5);
    private Boolean mock = Boolean.FALSE;
    private Boolean vpn = Boolean.FALSE;
    private boolean ipPrivate = false;
    private String ipCountry = "NG";
    private boolean anonymizer = false;
    private String state = "LAGOS";
    private String lga = "Ikeja";

    static InputBuilder base() {
        return new InputBuilder();
    }

    InputBuilder at(double lat, double lng) { this.lat = lat; this.lng = lng; return this; }
    InputBuilder noFix() { this.lat = null; this.lng = null; return this; }
    InputBuilder accuracy(Double a) { this.accuracy = a; return this; }
    InputBuilder capturedAt(Instant t) { this.capturedAt = t; return this; }
    InputBuilder mock(Boolean m) { this.mock = m; return this; }
    InputBuilder vpn(Boolean v) { this.vpn = v; return this; }
    InputBuilder privateIp(boolean p) { this.ipPrivate = p; return this; }
    InputBuilder ipCountry(String c) { this.ipCountry = c; return this; }
    InputBuilder anonymizer(boolean a) { this.anonymizer = a; return this; }
    InputBuilder state(String s) { this.state = s; return this; }
    InputBuilder lga(String l) { this.lga = l; return this; }

    Input build() {
        return new Input(lat, lng, accuracy, capturedAt, mock, vpn, ipPrivate, ipCountry, anonymizer, state, lga);
    }
}
