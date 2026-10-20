package com.votingapp.auth.controller;

import com.votingapp.auth.dto.RecoveryCompleteRequest;
import com.votingapp.auth.dto.RecoveryCompleteResponse;
import com.votingapp.auth.dto.RecoveryConfirmBiometricRequest;
import com.votingapp.auth.dto.RecoveryConfirmOtpRequest;
import com.votingapp.auth.dto.RecoveryStartRequest;
import com.votingapp.auth.dto.RecoveryStartResponse;
import com.votingapp.auth.service.RecoveryService;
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

import java.util.UUID;

@RestController
@RequestMapping(path = "/auth/recovery", produces = MediaType.APPLICATION_JSON_VALUE)
@Tag(name = "Account Recovery",
        description = "Multi-stage recovery with email OTP, biometric confirmation, and cooling-off")
public class RecoveryController {

    private final RecoveryService recoveryService;

    public RecoveryController(RecoveryService recoveryService) {
        this.recoveryService = recoveryService;
    }

    @PostMapping(path = "/start", consumes = MediaType.APPLICATION_JSON_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(
            summary = "Start account recovery",
            description = """
                    Initiates a recovery attempt. Issues an email OTP and returns
                    a recovery id. The user's original email is notified.
                    """
    )
    @ApiResponse(responseCode = "201", description = "Recovery started")
    @ApiResponse(responseCode = "400", description = "Invalid email or no account")
    public RecoveryStartResponse start(@Valid @RequestBody RecoveryStartRequest request) {
        UUID id = recoveryService.startRecovery(request.email());
        return new RecoveryStartResponse(id, "REQUESTED",
                "OTP has been sent to the registered email address.");
    }

    @PostMapping(path = "/confirm-otp", consumes = MediaType.APPLICATION_JSON_VALUE)
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Confirm the email OTP for a recovery")
    @ApiResponse(responseCode = "204", description = "OTP confirmed")
    @ApiResponse(responseCode = "400", description = "OTP incorrect or expired")
    @ApiResponse(responseCode = "404", description = "Recovery not found")
    @ApiResponse(responseCode = "409", description = "Recovery in wrong stage")
    public void confirmOtp(@Valid @RequestBody RecoveryConfirmOtpRequest request) {
        recoveryService.confirmOtp(request.recoveryId(), request.otp());
    }

    @PostMapping(path = "/confirm-biometric", consumes = MediaType.APPLICATION_JSON_VALUE)
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(
            summary = "Confirm biometric re-enrollment for a recovery",
            description = """
                    Records the new device identifier and starts the cooling-off
                    period. The biometric challenge itself is performed by the
                    client; this endpoint trusts that it succeeded.
                    (Server-side biometric challenge verification is deferred —
                    see ADR-011.)
                    """
    )
    @ApiResponse(responseCode = "204", description = "Biometric confirmed; cooling-off started")
    @ApiResponse(responseCode = "404", description = "Recovery not found")
    @ApiResponse(responseCode = "409", description = "Recovery in wrong stage")
    public void confirmBiometric(@Valid @RequestBody RecoveryConfirmBiometricRequest request) {
        recoveryService.confirmBiometric(request.recoveryId(), request.newDeviceId());
    }

    @PostMapping(path = "/complete", consumes = MediaType.APPLICATION_JSON_VALUE)
    @ResponseStatus(HttpStatus.OK)
    @Operation(
            summary = "Complete the recovery after cooling-off",
            description = """
                    Only succeeds after the cooling-off period has elapsed.
                    Returns the user's new session parameters. A 409 with a
                    Retry-After header is returned if cooling-off has not
                    elapsed.
                    """
    )
    @ApiResponse(responseCode = "200", description = "Recovery completed")
    @ApiResponse(responseCode = "404", description = "Recovery not found")
    @ApiResponse(responseCode = "409", description = "Cooling-off not elapsed or wrong stage")
    public RecoveryCompleteResponse complete(@Valid @RequestBody RecoveryCompleteRequest request) {
        RecoveryService.RecoveryCompletion result =
                recoveryService.completeRecovery(request.recoveryId());
        return new RecoveryCompleteResponse(
                result.userId(),
                result.userEmail(),
                result.newDeviceId(),
                "Recovery complete. Log in on the new device with your new credentials."
        );
    }
}