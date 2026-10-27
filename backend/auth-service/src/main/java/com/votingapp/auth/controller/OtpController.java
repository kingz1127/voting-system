package com.votingapp.auth.controller;

import com.votingapp.auth.dto.OtpResendRequest;
import com.votingapp.auth.dto.OtpResendResponse;
import com.votingapp.auth.dto.OtpVerifyRequest;
import com.votingapp.auth.service.OtpService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping(path = "/auth/otp", produces = MediaType.APPLICATION_JSON_VALUE)
@Tag(name = "OTP", description = "One-time code verification")
public class OtpController {

    private final OtpService otpService;

    public OtpController(OtpService otpService) {
        this.otpService = otpService;
    }

    @PostMapping(path = "/verify", consumes = MediaType.APPLICATION_JSON_VALUE)
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(
            summary = "Verify an OTP for a given user and purpose",
            description = """
                    Verifies a 6-digit OTP previously issued for the given userId
                    and purpose. On success: 204. On wrong code: 400. After 5
                    wrong attempts: 429 (code invalidated). If expired or never
                    issued: 400.
                    """
    )
    @ApiResponse(responseCode = "204", description = "OTP verified")
    @ApiResponse(responseCode = "400", description = "OTP expired or incorrect")
    @ApiResponse(responseCode = "429", description = "Too many incorrect attempts")
    public void verify(@Valid @RequestBody OtpVerifyRequest request) {
        otpService.verifyOtp(request.userId(), request.purpose(), request.code());
    }

    @PostMapping(path = "/resend", consumes = MediaType.APPLICATION_JSON_VALUE)
    @ResponseStatus(HttpStatus.ACCEPTED)
    @Operation(
            summary = "Request a new OTP for an existing user and purpose",
            description = """
                    Invalidates any existing OTP for the given (userId, purpose)
                    and issues a new one. The response is always 202, regardless
                    of whether the userId exists, to prevent account enumeration.

                    Rate-limited to 3 resends per 15 minutes per account+purpose.
                    A 429 response with a Retry-After header is returned when the
                    limit is exceeded.

                    For dev-only visibility, if AUTH_DEV_LOG_OTP=true, the new OTP
                    is logged. It is never returned in the response body.
                    """
    )
    @ApiResponses({
            @ApiResponse(responseCode = "202", description = "Request accepted"),
            @ApiResponse(responseCode = "400", description = "Validation error"),
            @ApiResponse(responseCode = "429", description = "Rate limit exceeded")
    })
    public OtpResendResponse resend(@Valid @RequestBody OtpResendRequest request) {
        otpService.resendOtp(request.userId(), request.purpose());
        return OtpResendResponse.accepted();
    }
}