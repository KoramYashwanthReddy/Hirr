package com.hyrrapp.modules.auth.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.modules.auth.dto.*;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.auth.service.AuthService;
import com.hyrrapp.modules.auth.service.OtpService;
import com.hyrrapp.modules.auth.service.TwoFactorService;
import com.hyrrapp.modules.auth.service.UserSessionService;
import com.hyrrapp.common.exception.UnauthorizedException;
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
@RequestMapping
@RequiredArgsConstructor
public class AuthController {

    private final AuthService authService;
    private final OtpService otpService;
    private final TwoFactorService twoFactorService;
    private final UserSessionService userSessionService;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private com.hyrrapp.modules.auth.service.RefreshTokenService refreshTokenService;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private com.hyrrapp.modules.auth.audit.AuthSecurityAuditLogger auditLogger;

    @PostMapping("/api/auth/send-otp")
    public ResponseEntity<ApiResponse<OtpResponse>> sendOtp(
            @Valid @RequestBody SendOtpRequest request) {
        OtpResponse response = otpService.sendOtp(request.getEmail());
        return ResponseEntity.ok(ApiResponse.success("OTP sent successfully", response));
    }

    @PostMapping("/api/auth/verify-otp")
    public ResponseEntity<ApiResponse<OtpResponse>> verifyOtp(
            @Valid @RequestBody VerifyOtpRequest request) {
        OtpResponse response = otpService.verifyOtp(request.getEmail(), request.getOtpCode());
        if (!response.isVerified()) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                    .body(ApiResponse.<OtpResponse>builder()
                            .success(false)
                            .message(response.getMessage())
                            .data(response)
                            .build());
        }
        return ResponseEntity.ok(ApiResponse.success("Email verified successfully", response));
    }

    @PostMapping("/api/auth/register")
    public ResponseEntity<ApiResponse<UserResponse>> register(@Valid @RequestBody RegisterRequest request) {
        UserResponse response = authService.register(request);
        return ResponseEntity
                .status(HttpStatus.CREATED)
                .body(ApiResponse.success("User registered successfully", response));
    }

    @PostMapping("/api/auth/login")
    public ResponseEntity<ApiResponse<AuthResponse>> login(@Valid @RequestBody LoginRequest request) {
        AuthResponse response = authService.login(request);

        // If the user has 2FA enabled, initiate the 2FA flow instead of returning a JWT
        if (response.isRequiresTwoFactor()) {
            String email = response.getTwoFactorEmail(); // raw email stored temporarily
            String tempToken = twoFactorService.initiate(email);
            String maskedEmail = response.getTwoFactorEmail(); // will be overwritten below
            // Build the 2FA-pending response with masked email
            AuthResponse twoFaResponse = AuthResponse.twoFactorRequired(
                    tempToken,
                    com.hyrrapp.modules.auth.service.impl.TwoFactorServiceImpl.maskEmail(email)
            );
            return ResponseEntity.ok(ApiResponse.success("Two-factor authentication required", twoFaResponse));
        }

        return ResponseEntity.ok(ApiResponse.success("User authenticated successfully", response));
    }

    @PostMapping("/api/auth/refresh")
    public ResponseEntity<ApiResponse<AuthResponse>> refreshToken(
            @Valid @RequestBody RefreshTokenRequest request,
            HttpServletRequest httpRequest) {
        if (refreshTokenService == null) {
            throw new IllegalStateException("Refresh token service is unavailable");
        }
        AuthResponse response = refreshTokenService.rotateRefreshToken(request.getRefreshToken(), httpRequest);
        return ResponseEntity.ok(ApiResponse.success("Token refreshed successfully", response));
    }

    @PostMapping("/api/auth/forgot-password")
    public ResponseEntity<ApiResponse<ForgotPasswordResponse>> forgotPassword(
            @Valid @RequestBody ForgotPasswordRequest request) {
        ForgotPasswordResponse response = authService.forgotPassword(request);
        return ResponseEntity.ok(ApiResponse.success(response.getMessage(), response));
    }

    @PostMapping("/api/auth/reset-password")
    public ResponseEntity<ApiResponse<Void>> resetPassword(
            @Valid @RequestBody ResetPasswordRequest request) {
        authService.resetPassword(request);
        return ResponseEntity.ok(ApiResponse.success("Password has been reset successfully", null));
    }

    @GetMapping("/api/auth/me")
    public ResponseEntity<ApiResponse<UserResponse>> getCurrentUser(@AuthenticationPrincipal UserPrincipal userPrincipal) {
        String username = requireAuthenticatedUsername(userPrincipal);
        UserResponse response = authService.getCurrentUser(username);
        return ResponseEntity
                .ok(ApiResponse.success("Current user retrieved successfully", response));
    }

    @GetMapping({"/api/auth/sessions", "/api/admin/profile/sessions"})
    public ResponseEntity<ApiResponse<List<UserSessionDto>>> getActiveSessions(
            @AuthenticationPrincipal UserPrincipal userPrincipal,
            HttpServletRequest request) {
        String username = requireAuthenticatedUsername(userPrincipal);
        List<UserSessionDto> sessions = userSessionService.getActiveSessions(username, request);
        return ResponseEntity.ok(ApiResponse.success("Active sessions retrieved successfully", sessions));
    }

    @DeleteMapping({"/api/auth/sessions/{sessionId}", "/api/admin/profile/sessions/{sessionId}"})
    public ResponseEntity<ApiResponse<Void>> revokeSession(
            @PathVariable String sessionId,
            @AuthenticationPrincipal UserPrincipal userPrincipal) {
        String username = requireAuthenticatedUsername(userPrincipal);
        userSessionService.revokeSession(username, sessionId);
        return ResponseEntity.ok(ApiResponse.success("Session revoked successfully", null));
    }

    @DeleteMapping("/api/auth/sessions")
    public ResponseEntity<ApiResponse<Void>> revokeAllOtherSessions(
            @AuthenticationPrincipal UserPrincipal userPrincipal,
            HttpServletRequest request) {
        String username = requireAuthenticatedUsername(userPrincipal);
        userSessionService.revokeAllOtherSessions(username, request);
        return ResponseEntity.ok(ApiResponse.success("All other sessions revoked successfully", null));
    }

    @PostMapping("/api/auth/logout")
    public ResponseEntity<ApiResponse<Void>> logout(
            @AuthenticationPrincipal UserPrincipal userPrincipal,
            HttpServletRequest request) {
        String username = requireAuthenticatedUsername(userPrincipal);
        String token = extractJwtFromRequest(request);
        if (!StringUtils.hasText(token)) {
            throw new UnauthorizedException("A valid bearer token is required to log out");
        }

        userSessionService.logout(username, token, request);

        if (refreshTokenService != null && userPrincipal != null && userPrincipal.getId() != null) {
            try {
                refreshTokenService.revokeAllUserTokens(userPrincipal.getId(), "USER_LOGOUT");
            } catch (Exception ex) {
                log.warn("Could not revoke refresh tokens on logout for user {}: {}", username, ex.getMessage());
            }
        }

        if (auditLogger != null) {
            auditLogger.logSecurityEvent(
                    com.hyrrapp.modules.auth.audit.AuthSecurityAuditLogger.EventType.USER_LOGOUT,
                    username,
                    com.hyrrapp.modules.auth.audit.AuthSecurityAuditLogger.Outcome.SUCCESS,
                    "User logged out successfully and credentials invalidated",
                    request
            );
        }

        log.info("User logged out: {}", username);
        return ResponseEntity.ok(ApiResponse.success("Logged out successfully", null));
    }

    private String requireAuthenticatedUsername(UserPrincipal principal) {
        if (principal == null || !StringUtils.hasText(principal.getUsername())) {
            throw new UnauthorizedException("Authentication is required");
        }
        return principal.getUsername();
    }

    private String extractJwtFromRequest(HttpServletRequest request) {
        if (request == null) return null;
        String bearer = request.getHeader("Authorization");
        if (StringUtils.hasText(bearer) && bearer.length() > 7 && bearer.substring(0, 7).equalsIgnoreCase("Bearer ")) {
            return bearer.substring(7).trim();
        }
        return null;
    }
}
