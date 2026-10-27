package com.votingapp.auth.dto;

/**
 * Response of POST /auth/otp/resend.
 *
 * <p>Always the same message, regardless of whether the userId exists, is
 * active, or has a rate-limit exemption. This is the anti-enumeration
 * property: an attacker probing for valid userIds cannot distinguish valid
 * from invalid via the resend endpoint.
 *
 * <p>The actual OTP delivery is asynchronous (via notification.requested).
 * This response means "the request was accepted for processing," not
 * "an OTP has been sent."
 */
public record OtpResendResponse(String message) {

    public static OtpResendResponse accepted() {
        return new OtpResendResponse(
                "If the account exists, a new verification code has been sent.");
    }
}