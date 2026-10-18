package com.votingapp.auth.enums;

/**
 * Purpose of an OTP. Prevents an OTP issued for one flow being accepted for
 * another. Stored alongside the OTP hash in Redis as part of the key.
 *
 * Added in Batch 3.2 for use by OtpService in Batch 3.3.
 */
public enum OtpPurpose {
    REGISTRATION,
    LOGIN,
    RECOVERY
}