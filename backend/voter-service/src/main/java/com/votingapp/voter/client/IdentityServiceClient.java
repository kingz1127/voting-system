//package com.votingapp.voter.client;
//
///**
// * Client for identity-service's /identity/verify endpoint.
// *
// * Used during voter registration to cross-check the submitted name against
// * the identity record on file. The result decides whether the voter profile
// * proceeds to admin review (MANUAL_REVIEW), is rejected (NAME_MISMATCH), or
// * is discarded as not-found (NOT_FOUND).
// *
// * Fail-closed policy: if identity-service is unreachable, times out, or
// * returns an unexpected response, verify() throws. Registration must NOT
// * proceed with a fallback "assume verified" — that would be a security hole.
// */
//public interface IdentityServiceClient {
//
//    /**
//     * Verify a name + selfie-ref against an App Identity Number.
//     *
//     * @throws IdentityServiceUnavailableException if the call fails for any
//     *         reason (network, timeout, 5xx, malformed response). The caller
//     *         must NOT swallow this exception — it should surface as an
//     *         internal error to the voter.
//     */
//    VerificationResult verify(String appIdentityNumber, String fullName, String selfieRef);

    /** Login account id for an App Identity Number, or empty if the number is unknown. */
    java.util.Optional<java.util.UUID> findUserIdByAppIdentityNumber(String appIdentityNumber);
//
//    /**
//     * The endpoint's response, mapped to a record the caller can act on.
//     */
//    record VerificationResult(
//            Decision decision,
//            boolean nameMatch,
//            String message
//    ) {}
//
//    enum Decision {
//        NOT_FOUND,
//        NAME_MISMATCH,
//        MANUAL_REVIEW,
//        MATCH
//    }
//
//    class IdentityServiceUnavailableException extends RuntimeException {
//        public IdentityServiceUnavailableException(String message, Throwable cause) {
//            super(message, cause);
//        }
//    }
//}


package com.votingapp.voter.client;

public interface IdentityServiceClient {

    VerificationResult verify(String appIdentityNumber, String fullName, String selfieRef);

    record VerificationResult(
            Decision decision,
            boolean nameMatch,
            String message
    ) {}

    enum Decision {
        NOT_FOUND,
        NAME_MISMATCH,
        MANUAL_REVIEW,
        MATCH,
        EMAIL_NOT_VERIFIED
    }

    class IdentityServiceUnavailableException extends RuntimeException {
        public IdentityServiceUnavailableException(String message, Throwable cause) {
            super(message, cause);
        }
    }
}