package com.hyrrapp.modules.auth.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.modules.auth.dto.*;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.auth.service.AuthService;
import com.hyrrapp.modules.auth.service.EmailVerificationProofService;
import com.hyrrapp.modules.auth.service.OtpService;
import com.hyrrapp.modules.auth.service.RefreshTokenService;
import com.hyrrapp.modules.auth.service.TwoFactorService;
import com.hyrrapp.modules.auth.service.UserSessionService;
import com.hyrrapp.modules.auth.audit.AuthSecurityAuditLogger;
import com.hyrrapp.common.exception.UnauthorizedException;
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
@RequestMapping
@RequiredArgsConstructor
public class AuthController {

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private com.hyrrapp.common.security.CompromisedPasswordChecker compromisedPasswordChecker;

    private final AuthService authService;
    private final OtpService otpService;
    private final TwoFactorService twoFactorService;
    private final UserSessionService userSessionService;
    private final EmailVerificationProofService emailVerificationProofService;
    private final com.hyrrapp.config.RateLimitService rateLimitService;
    private final com.hyrrapp.config.RateLimiterProperties rateLimiterProperties;
    private final com.hyrrapp.config.JwtProperties jwtProperties;

    private final RefreshTokenService refreshTokenService;

    private final AuthSecurityAuditLogger auditLogger;

    @GetMapping("/api/auth/csrf")
    public ResponseEntity<ApiResponse<Map<String, String>>> csrfToken(
            @org.springframework.web.bind.annotation.RequestAttribute("_csrf") CsrfToken csrfToken) {
        return ResponseEntity.ok()
                .cacheControl(CacheControl.noStore())
                .body(ApiResponse.success("CSRF token issued", Map.of("token", csrfToken.getToken())));
    }

    @PostMapping({"/api/auth/send-otp", "/api/v1/identity/send-otp"})
    public ResponseEntity<ApiResponse<OtpResponse>> sendOtp(
            @Valid @RequestBody SendOtpRequest request) {
        rejectDisposableEmail(request.getEmail());
        OtpResponse response = otpService.sendOtp(request.getEmail(),
                com.hyrrapp.modules.auth.service.OtpPurpose.EMAIL_VERIFICATION);
        if (!response.isSent()) {
            HttpStatus status = response.getMessage() != null && response.getMessage().startsWith("Please wait")
                    ? HttpStatus.TOO_MANY_REQUESTS : HttpStatus.SERVICE_UNAVAILABLE;
            throw new org.springframework.web.server.ResponseStatusException(status, response.getMessage());
        }
        return ResponseEntity.ok(ApiResponse.success("OTP sent successfully", response));
    }

    @PostMapping({"/api/auth/verify-otp", "/api/v1/identity/verify-otp"})
    public ResponseEntity<ApiResponse<OtpResponse>> verifyOtp(
            @Valid @RequestBody VerifyOtpRequest request) {
        OtpResponse response = otpService.verifyOtp(request.getEmail(), request.getOtpCode(),
                com.hyrrapp.modules.auth.service.OtpPurpose.EMAIL_VERIFICATION);
        if (!response.isVerified()) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                    .body(ApiResponse.<OtpResponse>builder()
                            .success(false)
                            .message(response.getMessage())
                            .data(response)
                            .build());
        }
        response.setVerificationToken(emailVerificationProofService.issue(request.getEmail()));
        return ResponseEntity.ok()
                .cacheControl(CacheControl.noStore())
                .body(ApiResponse.success("Email verified successfully", response));
    }

    @PostMapping({"/api/auth/register", "/api/v1/identity/register"})
    public ResponseEntity<ApiResponse<UserResponse>> register(@Valid @RequestBody RegisterRequest request) {
        rejectDisposableEmail(request.getEmail());
        if (!emailVerificationProofService.isValid(request.getEmail(), request.getEmailVerificationToken())) {
            throw new com.hyrrapp.common.exception.BadRequestException(
                    "Email verification is required. Request and verify a new code before registering.");
        }
        screenNewPassword(request.getPassword());
        UserResponse response = authService.register(request);
        return ResponseEntity
                .status(HttpStatus.CREATED)
                .body(ApiResponse.success("User registered successfully", response));
    }

    @PostMapping({"/api/auth/login", "/api/v1/identity/login"})
    public ResponseEntity<ApiResponse<AuthResponse>> login(@Valid @RequestBody LoginRequest request) {
        String accountKey = hashRateLimitIdentifier(request.getEmail(), jwtProperties.getSecret(), "login");
        var accountLimit = rateLimitService.checkLimit("auth_account", accountKey,
                Math.max(1, rateLimiterProperties.getLoginAttemptsPerAccountPerMinute()));
        if (!accountLimit.allowed()) {
            throw new com.hyrrapp.common.exception.RateLimitExceededException(accountLimit.resetSeconds(),
                    "Too many sign-in attempts. Please wait before trying again.");
        }
        AuthResponse response = authService.login(request);

        // If the user has 2FA enabled, initiate the 2FA flow instead of returning a JWT
        if (response.isRequiresTwoFactor()) {
            String email = response.getTwoFactorEmail(); // raw email stored temporarily
            String tempToken = twoFactorService.initiate(email, response.getTwoFactorCredentialVersion());
            String maskedEmail = response.getTwoFactorEmail(); // will be overwritten below
            // Build the 2FA-pending response with masked email
            AuthResponse twoFaResponse = AuthResponse.twoFactorRequired(
                    tempToken,
                    com.hyrrapp.modules.auth.service.impl.TwoFactorServiceImpl.maskEmail(email),
                    twoFactorService.challengeMethod(response.getTwoFactorUserId())
            );
            return ResponseEntity.ok(ApiResponse.success("Two-factor authentication required", twoFaResponse));
        }

        return ResponseEntity.ok(ApiResponse.success("User authenticated successfully", response));
    }

    static String hashRateLimitIdentifier(String identifier, String serverSecret, String purpose) {
        if (!StringUtils.hasText(serverSecret)) {
            throw new IllegalStateException("Authentication rate-limit key is unavailable");
        }
        if (!StringUtils.hasText(identifier) || !StringUtils.hasText(purpose)) {
            throw new IllegalArgumentException("Rate-limit identifier and purpose are required");
        }
        try {
            byte[] secretBytes = serverSecret.getBytes(java.nio.charset.StandardCharsets.UTF_8);
            javax.crypto.Mac keyDerivationMac = javax.crypto.Mac.getInstance("HmacSHA256");
            keyDerivationMac.init(new javax.crypto.spec.SecretKeySpec(secretBytes, "HmacSHA256"));
            byte[] derivedKey = keyDerivationMac.doFinal(
                    "hyrrapp:auth-rate-limit-key:v1".getBytes(java.nio.charset.StandardCharsets.UTF_8));

            byte[] normalizedIdentifier = ("hyrrapp:auth-account-rate-limit:v1:" + purpose.trim() + ":"
                    + identifier.trim().toLowerCase(java.util.Locale.ROOT))
                    .getBytes(java.nio.charset.StandardCharsets.UTF_8);
            javax.crypto.Mac mac = javax.crypto.Mac.getInstance("HmacSHA256");
            mac.init(new javax.crypto.spec.SecretKeySpec(derivedKey, "HmacSHA256"));
            byte[] digest = mac.doFinal(normalizedIdentifier);
            return java.util.HexFormat.of().formatHex(digest);
        } catch (java.security.GeneralSecurityException impossible) {
            throw new IllegalStateException("HMAC-SHA-256 is unavailable", impossible);
        }
    }

    private void enforceRecoveryAccountLimit(String identifier) {
        String accountKey = hashRateLimitIdentifier(identifier, jwtProperties.getSecret(), "recovery");
        var result = rateLimitService.checkLimit("auth_recovery_account", accountKey,
                Math.max(1, rateLimiterProperties.getAuthRecoveryRequestsPerMinute()));
        if (!result.allowed()) {
            throw new com.hyrrapp.common.exception.RateLimitExceededException(result.resetSeconds(),
                    "Too many recovery attempts. Please wait before trying again.");
        }
    }

    @PostMapping({"/api/auth/refresh", "/api/v1/identity/refresh"})
    public ResponseEntity<ApiResponse<AuthResponse>> refreshToken(
            @Valid @RequestBody(required = false) RefreshTokenRequest request,
            @CookieValue(value = "HYRR_REFRESH_TOKEN", required = false) String refreshCookie,
            HttpServletRequest httpRequest) {
        if (refreshTokenService == null) {
            throw new IllegalStateException("Refresh token service is unavailable");
        }
        String refreshToken = StringUtils.hasText(refreshCookie)
                ? refreshCookie
                : request != null ? request.getRefreshToken() : null;
        // Browser refresh credentials must stay in the HttpOnly cookie. Keep the
        // request-body path only for non-browser clients that do not send cookies.
        if (StringUtils.hasText(refreshCookie) && request != null
                && StringUtils.hasText(request.getRefreshToken())) {
            throw new com.hyrrapp.common.exception.BadRequestException(
                    "Provide the refresh credential through either the cookie or request body, not both.");
        }
        AuthResponse response = refreshTokenService.rotateRefreshToken(refreshToken, httpRequest);
        return ResponseEntity.ok(ApiResponse.success("Token refreshed successfully", response));
    }

    @PostMapping({"/api/auth/forgot-password", "/api/v1/identity/forgot-password"})
    public ResponseEntity<ApiResponse<ForgotPasswordResponse>> forgotPassword(
            @Valid @RequestBody ForgotPasswordRequest request) {
        enforceRecoveryAccountLimit(request.getEmail());
        ForgotPasswordResponse response = authService.forgotPassword(request);
        return ResponseEntity.ok().cacheControl(CacheControl.noStore())
                .body(ApiResponse.success(response.getMessage(), response));
    }

    @PostMapping({"/api/auth/reset-password", "/api/v1/identity/reset-password"})
    public ResponseEntity<ApiResponse<Void>> resetPassword(
            @Valid @RequestBody ResetPasswordRequest request) {
        enforceRecoveryAccountLimit(StringUtils.hasText(request.getEmail())
                ? request.getEmail() : request.getToken());
        screenNewPassword(request.getNewPassword());
        authService.resetPassword(request);
        return ResponseEntity.ok().cacheControl(CacheControl.noStore())
                .body(ApiResponse.success("Password has been reset successfully", null));
    }

    private void screenNewPassword(String password) {
        if (compromisedPasswordChecker == null) return; // direct controller unit harness; Spring runtime injects it
        try {
            if (compromisedPasswordChecker.isCompromised(password)) {
                throw new com.hyrrapp.common.exception.BadRequestException(
                        "Choose a password that has not appeared in known breach data.");
            }
        } catch (IllegalStateException unavailable) {
            throw new org.springframework.web.server.ResponseStatusException(
                    HttpStatus.SERVICE_UNAVAILABLE, "Password screening is temporarily unavailable.");
        }
    }

    private void rejectDisposableEmail(String email) {
        if (com.hyrrapp.common.security.DisposableEmailDomainPolicy.isDisposable(email)) {
            throw new com.hyrrapp.common.exception.BadRequestException(
                    "Use a non-temporary email address to create an account.");
        }
    }

    @GetMapping({"/api/auth/me", "/api/v1/identity/me"})
    public ResponseEntity<ApiResponse<UserResponse>> getCurrentUser(@AuthenticationPrincipal UserPrincipal userPrincipal) {
        String username = requireAuthenticatedUsername(userPrincipal);
        UserResponse response = authService.getCurrentUser(username);
        return ResponseEntity.ok().cacheControl(CacheControl.noStore())
                .body(ApiResponse.success("Current user retrieved successfully", response));
    }

    @GetMapping({"/api/auth/sessions", "/api/admin/profile/sessions"})
    public ResponseEntity<ApiResponse<List<UserSessionDto>>> getActiveSessions(
            @AuthenticationPrincipal UserPrincipal userPrincipal,
            HttpServletRequest request) {
        String username = requireAuthenticatedUsername(userPrincipal);
        List<UserSessionDto> sessions = userSessionService.getActiveSessions(username, request);
        return ResponseEntity.ok().cacheControl(CacheControl.noStore())
                .body(ApiResponse.success("Active sessions retrieved successfully", sessions));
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
            @CookieValue(value = "HYRR_REFRESH_TOKEN", required = false) String refreshCookie,
            HttpServletRequest request) {
        String token = extractJwtFromRequest(request);
        String username = userPrincipal != null ? userPrincipal.getUsername() : "anonymous";
        boolean credentialRevoked = false;

        if (userPrincipal != null && StringUtils.hasText(token)) {
            userSessionService.logout(username, token, request);
            credentialRevoked = true;
        }

        if (refreshTokenService != null && StringUtils.hasText(refreshCookie)) {
            refreshTokenService.revokeToken(refreshCookie, "USER_LOGOUT");
            credentialRevoked = true;
            if (userPrincipal == null) {
                username = "authenticated-session";
            }
        }

        if (auditLogger != null && credentialRevoked) {
            auditLogger.logSecurityEvent(
                    com.hyrrapp.modules.auth.audit.AuthSecurityAuditLogger.EventType.USER_LOGOUT,
                    username,
                    com.hyrrapp.modules.auth.audit.AuthSecurityAuditLogger.Outcome.SUCCESS,
                    "User logged out successfully and credentials invalidated",
                    request
            );
        }

        if (credentialRevoked) log.info("User logged out: {}", username);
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
