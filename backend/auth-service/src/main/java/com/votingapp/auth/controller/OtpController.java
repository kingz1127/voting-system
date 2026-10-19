package com.votingapp.auth.controller;

import com.votingapp.auth.dto.OtpVerifyRequest;
import com.votingapp.auth.service.OtpService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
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
                    and purpose. On success, returns 204. On wrong code, returns
                    400. After 5 wrong attempts, the OTP is invalidated and the
                    response is 429. If the OTP expired or was never issued,
                    returns 400 with a specific message.
                    """
    )
    @ApiResponse(responseCode = "204", description = "OTP verified")
    @ApiResponse(responseCode = "400", description = "OTP expired or incorrect")
    @ApiResponse(responseCode = "429", description = "Too many incorrect attempts")
    public void verify(@Valid @RequestBody OtpVerifyRequest request) {
        otpService.verifyOtp(request.userId(), request.purpose(), request.code());
    }
}