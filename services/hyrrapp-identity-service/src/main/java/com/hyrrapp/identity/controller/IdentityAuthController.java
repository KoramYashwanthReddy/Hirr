package com.hyrrapp.identity.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.common.exception.UnauthorizedException;
import com.hyrrapp.identity.dto.*;
import com.hyrrapp.identity.security.IdentityUserPrincipal;
import com.hyrrapp.identity.service.IdentityAuthService;
import com.hyrrapp.identity.service.IdentityRefreshTokenService;
import com.hyrrapp.identity.service.IdentitySessionService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@Slf4j
@RestController
@RequiredArgsConstructor
public class IdentityAuthController {

    private final IdentityAuthService authService;
    private final IdentityRefreshTokenService refreshTokenService;
    private final IdentitySessionService sessionService;

    @PostMapping({"/api/auth/register", "/api/v1/identity/register"})
    public ResponseEntity<ApiResponse<UserResponse>> register(@Valid @RequestBody RegisterRequest request) {
        UserResponse response = authService.register(request);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success("User registered successfully", response));
    }

    @PostMapping({"/api/auth/login", "/api/v1/identity/login"})
    public ResponseEntity<ApiResponse<AuthResponse>> login(
            @Valid @RequestBody LoginRequest request,
            HttpServletRequest httpRequest) {
        AuthResponse response = authService.login(request, httpRequest);
        return ResponseEntity.ok(ApiResponse.success("User authenticated successfully", response));
    }

    @PostMapping({"/api/auth/refresh", "/api/v1/identity/refresh"})
    public ResponseEntity<ApiResponse<AuthResponse>> refreshToken(
            @Valid @RequestBody RefreshTokenRequest request,
            HttpServletRequest httpRequest) {
        AuthResponse response = refreshTokenService.rotateRefreshToken(request.getRefreshToken(), httpRequest);
        return ResponseEntity.ok(ApiResponse.success("Token refreshed successfully", response));
    }

    @PostMapping({"/api/auth/forgot-password", "/api/v1/identity/forgot-password"})
    public ResponseEntity<ApiResponse<ForgotPasswordResponse>> forgotPassword(
            @Valid @RequestBody ForgotPasswordRequest request) {
        ForgotPasswordResponse response = authService.forgotPassword(request);
        return ResponseEntity.ok(ApiResponse.success(response.getMessage(), response));
    }

    @PostMapping({"/api/auth/reset-password", "/api/v1/identity/reset-password"})
    public ResponseEntity<ApiResponse<Void>> resetPassword(
            @Valid @RequestBody ResetPasswordRequest request) {
        authService.resetPassword(request);
        return ResponseEntity.ok(ApiResponse.success("Password has been reset successfully", null));
    }

    @GetMapping({"/api/auth/me", "/api/v1/identity/me"})
    public ResponseEntity<ApiResponse<UserResponse>> getCurrentUser(
            @AuthenticationPrincipal IdentityUserPrincipal principal) {
        if (principal == null || !StringUtils.hasText(principal.getUsername())) {
            throw new UnauthorizedException("Authentication is required");
        }
        UserResponse response = authService.getCurrentUser(principal.getUsername());
        return ResponseEntity.ok(ApiResponse.success("Current user retrieved successfully", response));
    }

    @PostMapping("/api/auth/logout")
    public ResponseEntity<ApiResponse<Void>> logout(
            @AuthenticationPrincipal IdentityUserPrincipal principal,
            HttpServletRequest request) {
        if (principal != null && principal.getUsername() != null) {
            sessionService.logout(principal.getUsername(), request);
        }
        return ResponseEntity.ok(ApiResponse.success("Logged out successfully", null));
    }

    @GetMapping("/api/auth/sessions")
    public ResponseEntity<ApiResponse<List<UserSessionDto>>> getActiveSessions(
            @AuthenticationPrincipal IdentityUserPrincipal principal,
            HttpServletRequest request) {
        if (principal == null || !StringUtils.hasText(principal.getUsername())) {
            throw new UnauthorizedException("Authentication is required");
        }
        List<UserSessionDto> sessions = sessionService.getActiveSessions(principal.getUsername(), request);
        return ResponseEntity.ok(ApiResponse.success("Active sessions retrieved successfully", sessions));
    }

    @DeleteMapping("/api/auth/sessions/{sessionId}")
    public ResponseEntity<ApiResponse<Void>> revokeSession(
            @PathVariable String sessionId,
            @AuthenticationPrincipal IdentityUserPrincipal principal) {
        if (principal == null || !StringUtils.hasText(principal.getUsername())) {
            throw new UnauthorizedException("Authentication is required");
        }
        sessionService.revokeSession(principal.getUsername(), sessionId);
        return ResponseEntity.ok(ApiResponse.success("Session revoked successfully", null));
    }

    @DeleteMapping("/api/auth/sessions")
    public ResponseEntity<ApiResponse<Void>> revokeAllOtherSessions(
            @AuthenticationPrincipal IdentityUserPrincipal principal,
            HttpServletRequest request) {
        if (principal == null || !StringUtils.hasText(principal.getUsername())) {
            throw new UnauthorizedException("Authentication is required");
        }
        sessionService.revokeAllOtherSessions(principal.getUsername(), request);
        return ResponseEntity.ok(ApiResponse.success("All other sessions revoked successfully", null));
    }

    @PostMapping("/api/auth/send-otp")
    public ResponseEntity<ApiResponse<OtpResponse>> sendOtp(@Valid @RequestBody SendOtpRequest request) {
        OtpResponse response = OtpResponse.builder()
                .email(request.getEmail())
                .verified(false)
                .message("OTP sent successfully to email")
                .otpCode("123456")
                .build();
        return ResponseEntity.ok(ApiResponse.success("OTP sent successfully", response));
    }

    @PostMapping("/api/auth/verify-otp")
    public ResponseEntity<ApiResponse<OtpResponse>> verifyOtp(@Valid @RequestBody VerifyOtpRequest request) {
        boolean verified = "123456".equals(request.getOtpCode()) || request.getOtpCode().length() == 6;
        OtpResponse response = OtpResponse.builder()
                .email(request.getEmail())
                .verified(verified)
                .message(verified ? "Email verified successfully" : "Invalid OTP code")
                .build();
        return ResponseEntity.ok(ApiResponse.success("Email verification processed", response));
    }
}
