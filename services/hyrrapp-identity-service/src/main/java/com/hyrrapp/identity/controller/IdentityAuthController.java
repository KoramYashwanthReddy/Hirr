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
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@Slf4j
@RestController
@RequiredArgsConstructor
public class IdentityAuthController {

    private final IdentityAuthService authService;
    private final IdentityRefreshTokenService refreshTokenService;
    private final IdentitySessionService sessionService;

    @GetMapping("/api/auth/csrf")
    public ResponseEntity<ApiResponse<Map<String, String>>> csrfToken(
            @org.springframework.web.bind.annotation.RequestAttribute("_csrf") CsrfToken csrfToken) {
        return ResponseEntity.ok()
                .cacheControl(CacheControl.noStore())
                .body(ApiResponse.success("CSRF token issued", Map.of("token", csrfToken.getToken())));
    }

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

    @PostMapping("/api/auth/2fa/verify")
    public ResponseEntity<ApiResponse<AuthResponse>> verifyTwoFactor(
            @Valid @RequestBody TwoFactorVerifyRequest request,
            HttpServletRequest httpRequest) {
        AuthResponse response = authService.verifyTwoFactor(request.getTempToken(), request.getCode(), httpRequest);
        return ResponseEntity.ok(ApiResponse.success("Two-factor authentication verified successfully", response));
    }

    @PostMapping("/api/auth/2fa/resend")
    public ResponseEntity<ApiResponse<Void>> resendTwoFactor(@Valid @RequestBody TwoFactorResendRequest request) {
        authService.resendTwoFactor(request.getTempToken());
        return ResponseEntity.ok(ApiResponse.success("Verification code resent successfully", null));
    }

    @GetMapping("/api/auth/2fa/status")
    public ResponseEntity<ApiResponse<TwoFactorStatusResponse>> getTwoFactorStatus(
            @AuthenticationPrincipal IdentityUserPrincipal principal) {
        String email = requireAuthenticatedEmail(principal);
        return ResponseEntity.ok().cacheControl(CacheControl.noStore())
                .body(ApiResponse.success("Two-factor status retrieved", authService.getTwoFactorStatus(email)));
    }

    @PostMapping("/api/auth/2fa/enable")
    public ResponseEntity<ApiResponse<TwoFactorStatusResponse>> enableTwoFactor(
            @AuthenticationPrincipal IdentityUserPrincipal principal,
            @Valid @RequestBody TwoFactorToggleRequest request,
            HttpServletRequest httpRequest) {
        String email = requireAuthenticatedEmail(principal);
        TwoFactorStatusResponse status = authService.enableTwoFactor(email, request.password(), httpRequest);
        return ResponseEntity.ok().cacheControl(CacheControl.noStore())
                .body(ApiResponse.success("Verification code sent; confirm it to enable two-factor authentication", status));
    }

    @PostMapping("/api/auth/2fa/enable/verify")
    public ResponseEntity<ApiResponse<TwoFactorStatusResponse>> confirmEnableTwoFactor(
            @AuthenticationPrincipal IdentityUserPrincipal principal,
            @Valid @RequestBody TwoFactorEnrollmentVerifyRequest request,
            HttpServletRequest httpRequest) {
        String email = requireAuthenticatedEmail(principal);
        TwoFactorStatusResponse status = authService.confirmEnableTwoFactor(email, request.code(), httpRequest);
        return ResponseEntity.ok().cacheControl(CacheControl.noStore())
                .body(ApiResponse.success("Two-factor authentication enabled", status));
    }

    @PostMapping("/api/auth/2fa/disable")
    public ResponseEntity<ApiResponse<TwoFactorStatusResponse>> disableTwoFactor(
            @AuthenticationPrincipal IdentityUserPrincipal principal,
            @Valid @RequestBody TwoFactorToggleRequest request,
            HttpServletRequest httpRequest) {
        String email = requireAuthenticatedEmail(principal);
        TwoFactorStatusResponse status = authService.beginDisableTwoFactor(email, request.password(), httpRequest);
        return ResponseEntity.ok().cacheControl(CacheControl.noStore())
                .body(ApiResponse.success("Verification code sent; confirm it to disable two-factor authentication", status));
    }

    @PostMapping("/api/auth/2fa/disable/verify")
    public ResponseEntity<ApiResponse<TwoFactorStatusResponse>> confirmDisableTwoFactor(
            @AuthenticationPrincipal IdentityUserPrincipal principal,
            @Valid @RequestBody TwoFactorEnrollmentVerifyRequest request,
            HttpServletRequest httpRequest) {
        String email = requireAuthenticatedEmail(principal);
        TwoFactorStatusResponse status = authService.confirmDisableTwoFactor(email, request.code(), httpRequest);
        return ResponseEntity.ok().cacheControl(CacheControl.noStore())
                .body(ApiResponse.success("Two-factor authentication disabled", status));
    }

    @PostMapping({"/api/auth/refresh", "/api/v1/identity/refresh"})
    public ResponseEntity<ApiResponse<AuthResponse>> refreshToken(
            @Valid @RequestBody(required = false) RefreshTokenRequest request,
            @CookieValue(value = "HYRR_REFRESH_TOKEN", required = false) String refreshCookie,
            HttpServletRequest httpRequest) {
        String refreshToken = StringUtils.hasText(refreshCookie)
                ? refreshCookie
                : request != null ? request.getRefreshToken() : null;
        AuthResponse response = refreshTokenService.rotateRefreshToken(refreshToken, httpRequest);
        return ResponseEntity.ok(ApiResponse.success("Token refreshed successfully", response));
    }

    @PostMapping({"/api/auth/forgot-password", "/api/v1/identity/forgot-password"})
    public ResponseEntity<ApiResponse<ForgotPasswordResponse>> forgotPassword(
            @Valid @RequestBody ForgotPasswordRequest request) {
        ForgotPasswordResponse response = authService.forgotPassword(request);
        return ResponseEntity.ok().cacheControl(CacheControl.noStore())
                .body(ApiResponse.success(response.getMessage(), response));
    }

    @PostMapping({"/api/auth/reset-password", "/api/v1/identity/reset-password"})
    public ResponseEntity<ApiResponse<Void>> resetPassword(
            @Valid @RequestBody ResetPasswordRequest request) {
        authService.resetPassword(request);
        return ResponseEntity.ok().cacheControl(CacheControl.noStore())
                .body(ApiResponse.success("Password has been reset successfully", null));
    }

    @GetMapping({"/api/auth/me", "/api/v1/identity/me"})
    public ResponseEntity<ApiResponse<UserResponse>> getCurrentUser(
            @AuthenticationPrincipal IdentityUserPrincipal principal) {
        if (principal == null || !StringUtils.hasText(principal.getUsername())) {
            throw new UnauthorizedException("Authentication is required");
        }
        UserResponse response = authService.getCurrentUser(principal.getUsername());
        return ResponseEntity.ok().cacheControl(CacheControl.noStore())
                .body(ApiResponse.success("Current user retrieved successfully", response));
    }

    private String requireAuthenticatedEmail(IdentityUserPrincipal principal) {
        if (principal == null || !StringUtils.hasText(principal.getUsername())) {
            throw new UnauthorizedException("Authentication is required to manage two-factor settings.");
        }
        return principal.getUsername();
    }

    @PostMapping("/api/auth/logout")
    public ResponseEntity<ApiResponse<Void>> logout(
            @AuthenticationPrincipal IdentityUserPrincipal principal,
            @CookieValue(value = "HYRR_REFRESH_TOKEN", required = false) String refreshCookie,
            HttpServletRequest request) {
        if (principal != null && principal.getUsername() != null) {
            sessionService.logout(principal.getUsername(), request);
        } else if (StringUtils.hasText(refreshCookie)) {
            refreshTokenService.revokeToken(refreshCookie, "USER_LOGOUT");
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
        return ResponseEntity.ok().cacheControl(CacheControl.noStore())
                .body(ApiResponse.success("Active sessions retrieved successfully", sessions));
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
        OtpResponse response = authService.sendEmailVerificationCode(request.getEmail());
        return ResponseEntity.ok(ApiResponse.success(response.getMessage(), response));
    }

    @PostMapping("/api/auth/verify-otp")
    public ResponseEntity<ApiResponse<OtpResponse>> verifyOtp(@Valid @RequestBody VerifyOtpRequest request) {
        OtpResponse response = authService.verifyEmailCode(request.getEmail(), request.getOtpCode());
        if (!response.isVerified()) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(ApiResponse.error(response.getMessage()));
        }
        return ResponseEntity.ok()
                .cacheControl(CacheControl.noStore())
                .body(ApiResponse.success("Email verification processed", response));
    }
}
