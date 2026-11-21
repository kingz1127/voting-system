package com.votingapp.ballot.geo;

/** The vote request has no valid location pass. Mapped to HTTP 403 with errors.code. */
public class GeoPassRequiredException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    public static final String REQUIRED = "GEO_PASS_REQUIRED";
    public static final String INVALID = "GEO_PASS_INVALID";
    public static final String EXPIRED = "GEO_PASS_EXPIRED";

    private final String code;

    public GeoPassRequiredException(String code, String message) {
        super(message);
        this.code = code;
    }

    public String code() {
        return code;
    }
}
