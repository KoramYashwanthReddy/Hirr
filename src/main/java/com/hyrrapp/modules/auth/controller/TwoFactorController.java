package com.hyrrapp.modules.auth.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.modules.auth.dto.*;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.auth.service.TwoFactorService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@Slf4j
@RestController
@RequestMapping("/api/auth/2fa")
@RequiredArgsConstructor
public class TwoFactorController {

    private final TwoFactorService twoFactorService;

    /**
     * Verify the 6-digit OTP and exchange the tempToken for a real JWT.
     * Public endpoint — authenticated via tempToken, not JWT.
     */
    @PostMapping("/verify")
    public ResponseEntity<ApiResponse<AuthResponse>> verify(
            @Valid @RequestBody TwoFactorVerifyRequest request) {
        AuthResponse response = twoFactorService.verifyAndIssueToken(request.getTempToken(), request.getCode());
        return ResponseEntity.ok(ApiResponse.success("Two-factor authentication verified successfully", response));
    }

    /**
     * Re-send the OTP for a pending 2FA session.
     * Public endpoint — identified by tempToken.
     */
    @PostMapping("/resend")
    public ResponseEntity<ApiResponse<Void>> resend(
            @Valid @RequestBody TwoFactorResendRequest request) {
        twoFactorService.resend(request.getTempToken());
        return ResponseEntity.ok(ApiResponse.success("Verification code resent successfully", null));
    }

    /**
     * Get 2FA status for the currently authenticated user.
     */
    @GetMapping("/status")
    public ResponseEntity<ApiResponse<TwoFactorStatusResponse>> getStatus(
            @AuthenticationPrincipal UserPrincipal userPrincipal) {
        String email = resolveEmail(userPrincipal);
        TwoFactorStatusResponse status = twoFactorService.getStatus(email);
        return ResponseEntity.ok(ApiResponse.success("2FA status retrieved", status));
    }

    /**
     * Enable 2FA for the currently authenticated user.
     */
    @PostMapping("/enable")
    public ResponseEntity<ApiResponse<TwoFactorStatusResponse>> enable(
            @AuthenticationPrincipal UserPrincipal userPrincipal) {
        String email = resolveEmail(userPrincipal);
        TwoFactorStatusResponse status = twoFactorService.enable(email);
        return ResponseEntity.ok(ApiResponse.success("Two-factor authentication has been enabled", status));
    }

    /**
     * Disable 2FA. Requires current password for confirmation.
     */
    @PostMapping("/disable")
    public ResponseEntity<ApiResponse<TwoFactorStatusResponse>> disable(
            @AuthenticationPrincipal UserPrincipal userPrincipal,
            @RequestBody TwoFactorToggleRequest request) {
        String email = resolveEmail(userPrincipal);
        TwoFactorStatusResponse status = twoFactorService.disable(email, request.getPassword());
        return ResponseEntity.ok(ApiResponse.success("Two-factor authentication has been disabled", status));
    }

    private String resolveEmail(UserPrincipal principal) {
        return (principal != null) ? principal.getUsername() : "admin@hyrr.io";
    }
}
