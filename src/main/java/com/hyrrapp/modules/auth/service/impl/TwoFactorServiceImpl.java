package com.hyrrapp.modules.auth.service.impl;

import com.hyrrapp.mfa.Passkeys;

import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.modules.auth.dto.AuthResponse;
import com.hyrrapp.modules.auth.dto.OtpResponse;
import com.hyrrapp.modules.auth.dto.TwoFactorStatusResponse;
import com.hyrrapp.modules.auth.dto.UserResponse;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.auth.security.JwtTokenProvider;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.auth.service.OtpService;
import com.hyrrapp.modules.auth.service.TwoFactorService;
import com.hyrrapp.modules.auth.service.TwoFactorChallengeStore;
import com.hyrrapp.modules.auth.service.RefreshTokenService;
import com.hyrrapp.modules.auth.service.DeviceTrustService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.security.SecureRandom;
import java.util.Base64;
import jakarta.servlet.http.HttpServletRequest;

@Slf4j
@Service
public class TwoFactorServiceImpl implements TwoFactorService {
    @org.springframework.beans.factory.annotation.Autowired private com.hyrrapp.mfa.MfaPolicy mfaPolicy;
    @Autowired private Passkeys passkeys;

    @Override @Transactional
    public Passkeys.Ceremony beginPasskey(String tempToken, String origin) {
        User user = pending(tempToken);
        return passkeys.begin(new Passkeys.Account(user.getId(), user.getCredentialVersion()), "login:" + tempToken, origin);
    }

    private User pending(String tempToken) {
        var challenge = resolveSession(tempToken);
        var user = userRepository.findByIdForUpdate(challenge.userId()).orElseThrow();
        if (unavailable(user) || !user.isTwoFactorEnabled()
                || user.getCredentialVersion() != challenge.credentialVersion()
                || !challenge.equals(resolveSession(tempToken))) throw new BadRequestException("Sign in again.");
        return user;
    }

    @Override @Transactional
    public AuthResponse verifyPasskey(String tempToken, String origin, String id,
                                       tools.jackson.databind.JsonNode credential, HttpServletRequest request) {
        User user = pending(tempToken);
        passkeys.finish(new Passkeys.Account(user.getId(), user.getCredentialVersion()), "login:" + tempToken,
                origin, id, credential);
        if (challengeStore.consume(tempToken).isEmpty()) throw new BadRequestException("Sign in again.");
        return issueAfterMfa(user, request);
    }



    @Autowired(required = false)
    private DeviceTrustService deviceTrustService;

    private final OtpService otpService;
    private final UserRepository userRepository;
    private final JwtTokenProvider tokenProvider;
    private final PasswordEncoder passwordEncoder;
    private final TwoFactorChallengeStore challengeStore;
    private final RefreshTokenService refreshTokenService;
    private final com.hyrrapp.modules.auth.audit.AuthSecurityAuditLogger auditLogger;

    @Autowired(required = false)
    private com.hyrrapp.modules.auth.service.AuthenticatorService authenticatorService;

    /** Holds pending 2FA sessions: tempToken → { email, expiresAt } */
    private final SecureRandom secureRandom = new SecureRandom();
    private static final long CHALLENGE_TTL_SECONDS = 600;

    @Autowired
    public TwoFactorServiceImpl(OtpService otpService, UserRepository userRepository,
                                JwtTokenProvider tokenProvider, PasswordEncoder passwordEncoder,
                                TwoFactorChallengeStore challengeStore, RefreshTokenService refreshTokenService,
                                com.hyrrapp.modules.auth.audit.AuthSecurityAuditLogger auditLogger) {
        this.otpService = otpService;
        this.userRepository = userRepository;
        this.tokenProvider = tokenProvider;
        this.passwordEncoder = passwordEncoder;
        this.challengeStore = challengeStore;
        this.refreshTokenService = refreshTokenService;
        this.auditLogger = auditLogger;
    }

    public TwoFactorServiceImpl(OtpService otpService, UserRepository userRepository,
                                JwtTokenProvider tokenProvider, PasswordEncoder passwordEncoder,
                                TwoFactorChallengeStore challengeStore, RefreshTokenService refreshTokenService) {
        this(otpService, userRepository, tokenProvider, passwordEncoder, challengeStore,
                refreshTokenService, null);
    }

    // ── Initiate ──────────────────────────────────────────────────────────────

    @Override
    public String initiate(String email, long expectedCredentialVersion) {
        User user = requireUser(email);
        if (user.getCredentialVersion() != expectedCredentialVersion) {
            throw new org.springframework.security.authentication.CredentialsExpiredException(
                    "Credentials changed during sign-in. Please authenticate again.");
        }
        byte[] tokenBytes = new byte[32];
        secureRandom.nextBytes(tokenBytes);
        String tempToken = Base64.getUrlEncoder().withoutPadding().encodeToString(tokenBytes);
        if (!challengeStore.store(tempToken, user.getId(), expectedCredentialVersion, CHALLENGE_TTL_SECONDS)) {
            throw new org.springframework.web.server.ResponseStatusException(
                    org.springframework.http.HttpStatus.SERVICE_UNAVAILABLE,
                    "Unable to start two-factor verification right now.");
        }
        if ("EMAIL_OTP".equals(challengeMethod(user.getId()))) {
            com.hyrrapp.modules.auth.dto.OtpResponse delivery;
            try {
                delivery = otpService.sendOtp(email, com.hyrrapp.modules.auth.service.OtpPurpose.TWO_FACTOR_LOGIN);
            } catch (RuntimeException failure) {
                challengeStore.remove(tempToken);
                throw failure;
            }
            if (!delivery.isSent()) {
                challengeStore.remove(tempToken);
                org.springframework.http.HttpStatus status = delivery.getMessage() != null
                        && delivery.getMessage().startsWith("Please wait")
                        ? org.springframework.http.HttpStatus.TOO_MANY_REQUESTS
                        : org.springframework.http.HttpStatus.SERVICE_UNAVAILABLE;
                throw new org.springframework.web.server.ResponseStatusException(status, delivery.getMessage());
            }
        }
        log.info("[2FA] Verification challenge initiated.");
        return tempToken;
    }

    @Override
    public String challengeMethod(long userId) {
        if (mfaPolicy != null && mfaPolicy.active(userId, "WEBAUTHN")) return "WEBAUTHN";
        return hasActiveTotp(userId) ? "TOTP" : "EMAIL_OTP";
    }

    // ── Verify & Issue JWT ─────────────────────────────────────────────────────

    @Override
    @Transactional
    public AuthResponse verifyAndIssueToken(String tempToken, String code, HttpServletRequest request) {
        TwoFactorChallengeStore.Challenge challenge = resolveSession(tempToken);
        Long userId = challenge.userId();
        // Serialize final MFA verification with credential changes and MFA disablement.
        // confirmDisable() takes the same row lock before changing MFA state and revoking sessions.
        User user = userRepository.findByIdForUpdate(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User", "id", userId));
        if (unavailable(user) || !user.isTwoFactorEnabled()
                || user.getCredentialVersion() != challenge.credentialVersion()) {
            challengeStore.remove(tempToken);
            throw new org.springframework.security.authentication.DisabledException(
                    "Two-factor challenge is no longer valid.");
        }

        if (!challenge.equals(resolveSession(tempToken))) throw new BadRequestException("Sign in again.");
        if (mfaPolicy != null) mfaPolicy.guardFallback(userId, user.getRole(), false);
        boolean totpEnabled = hasActiveTotp(user.getId());
        boolean verified = totpEnabled
                ? authenticatorService.verifyTotpAndConsume(user.getId(), code)
                : otpService.verifyOtp(user.getEmail(), code,
                    com.hyrrapp.modules.auth.service.OtpPurpose.TWO_FACTOR_LOGIN).isVerified();
        if (!verified) {
            logSecurityEvent(
                    com.hyrrapp.modules.auth.audit.AuthSecurityAuditLogger.EventType.TWO_FACTOR_VERIFICATION_FAILED,
                    user.getEmail(),
                    com.hyrrapp.modules.auth.audit.AuthSecurityAuditLogger.Outcome.FAILURE,
                    "Two-factor verification failed",
                    request
            );
            throw new BadRequestException("Verification failed. Check the code and try again.");
        }

        if (challengeStore.consume(tempToken).isEmpty()) throw new BadRequestException("Sign in again.");
        return issueAfterMfa(user, request);
    }

    private AuthResponse issueAfterMfa(User user, HttpServletRequest request) {
        userRepository.recordSuccessfulAuthentication(user.getId(), java.time.LocalDateTime.now());

        UserPrincipal principal = UserPrincipal.create(user);
        com.hyrrapp.modules.auth.dto.RefreshTokenResult refreshToken =
                refreshTokenService.createRefreshToken(user, request);
        String jwt = tokenProvider.generateTokenFromUserDetails(principal, refreshToken.getSessionId());

        UserResponse userResponse = UserResponse.fromEntity(user);
        log.info("[2FA] Verification challenge completed; access token issued.");
        logSecurityEvent(
                com.hyrrapp.modules.auth.audit.AuthSecurityAuditLogger.EventType.TWO_FACTOR_VERIFICATION_SUCCESS,
                user.getEmail(),
                com.hyrrapp.modules.auth.audit.AuthSecurityAuditLogger.Outcome.SUCCESS,
                "Two-factor challenge completed",
                request
        );

        return AuthResponse.of(jwt, refreshToken.getRawToken(), tokenProvider.getExpirationMs(), userResponse);
    }

    @Override
    @Transactional
    public AuthResponse verifyRecoveryAndIssueToken(String tempToken, String recoveryCode, HttpServletRequest request) {
        TwoFactorChallengeStore.Challenge challenge = resolveSession(tempToken);
        User user = userRepository.findByIdForUpdate(challenge.userId())
                .orElseThrow(() -> new ResourceNotFoundException("User", "id", challenge.userId()));
        if (!challenge.equals(resolveSession(tempToken))) throw new BadRequestException("Sign in again.");
        if (mfaPolicy != null) mfaPolicy.guardFallback(user.getId(), user.getRole(), true);
        if (unavailable(user) || !user.isTwoFactorEnabled()
                || user.getCredentialVersion() != challenge.credentialVersion()
                || authenticatorService == null || !authenticatorService.consumeRecoveryCode(user.getId(), recoveryCode)) {
            throw new BadRequestException("Recovery verification failed. Check the code or restart sign-in.");
        }
        if (challengeStore.consume(tempToken).isEmpty()) throw new BadRequestException("Sign in again.");
        userRepository.recordSuccessfulAuthentication(user.getId(), java.time.LocalDateTime.now());
        logSecurityEvent(com.hyrrapp.modules.auth.audit.AuthSecurityAuditLogger.EventType.TWO_FACTOR_VERIFICATION_SUCCESS,
                user.getEmail(), com.hyrrapp.modules.auth.audit.AuthSecurityAuditLogger.Outcome.SUCCESS,
                "Single-use recovery code consumed", request);
        UserPrincipal principal = UserPrincipal.create(user);
        com.hyrrapp.modules.auth.dto.RefreshTokenResult refresh = refreshTokenService.createRefreshToken(user, request);
        String jwt = tokenProvider.generateTokenFromUserDetails(principal, refresh.getSessionId());
        return AuthResponse.of(jwt, refresh.getRawToken(), tokenProvider.getExpirationMs(), UserResponse.fromEntity(user));
    }

    // ── Resend ─────────────────────────────────────────────────────────────────

    @Override
    public void resend(String tempToken) {
        TwoFactorChallengeStore.Challenge challenge = resolveSession(tempToken);
        Long userId = challenge.userId();
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User", "id", userId));
        if (unavailable(user) || !user.isTwoFactorEnabled()
                || user.getCredentialVersion() != challenge.credentialVersion()) {
            challengeStore.remove(tempToken);
            throw new BadRequestException("Two-factor challenge is no longer valid. Please sign in again.");
        }
        if (!"EMAIL_OTP".equals(challengeMethod(user.getId()))) {
            throw new BadRequestException("Use the code from your authenticator app.");
        }
        com.hyrrapp.modules.auth.dto.OtpResponse delivery = otpService.sendOtp(user.getEmail(),
                com.hyrrapp.modules.auth.service.OtpPurpose.TWO_FACTOR_LOGIN);
        if (!delivery.isSent()) {
            org.springframework.http.HttpStatus status = delivery.getMessage() != null
                    && delivery.getMessage().startsWith("Please wait")
                    ? org.springframework.http.HttpStatus.TOO_MANY_REQUESTS
                    : org.springframework.http.HttpStatus.SERVICE_UNAVAILABLE;
            throw new org.springframework.web.server.ResponseStatusException(status, delivery.getMessage());
        }
        log.info("[2FA] Verification code resend requested.");
    }

    // ── Status / Enable / Disable ──────────────────────────────────────────────

    @Override
    @Transactional(readOnly = true)
    public TwoFactorStatusResponse getStatus(String email) {
        User user = requireUser(email);
        requireManageableAccount(user);
        return buildStatus(user);
    }

    @Override
    @Transactional(readOnly = true)
    public TwoFactorStatusResponse enable(String email, String currentPassword) {
        User user = requireUser(email);
        requireManageableAccount(user);
        verifyCurrentPassword(user, currentPassword);
        if (user.isTwoFactorEnabled()) {
            throw new BadRequestException("Two-factor authentication is already enabled.");
        }
        OtpResponse delivery = otpService.sendOtp(user.getEmail(),
                com.hyrrapp.modules.auth.service.OtpPurpose.TWO_FACTOR_ENROLLMENT);
        if (!delivery.isSent()) {
            org.springframework.http.HttpStatus status = delivery.getMessage() != null
                    && delivery.getMessage().startsWith("Please wait")
                    ? org.springframework.http.HttpStatus.TOO_MANY_REQUESTS
                    : org.springframework.http.HttpStatus.SERVICE_UNAVAILABLE;
            throw new org.springframework.web.server.ResponseStatusException(status, delivery.getMessage());
        }
        log.info("[2FA] Enrollment verification code sent.");
        return buildStatus(user);
    }

    @Override
    @Transactional
    public TwoFactorStatusResponse confirmEnable(String email, String code) {
        User user = requireUser(email);
        requireManageableAccount(user);
        if (user.isTwoFactorEnabled()) {
            throw new BadRequestException("Two-factor authentication is already enabled.");
        }
        OtpResponse verification = otpService.verifyOtp(user.getEmail(), code,
                com.hyrrapp.modules.auth.service.OtpPurpose.TWO_FACTOR_ENROLLMENT);
        if (!verification.isVerified()) {
            throw new BadRequestException(verification.getMessage());
        }
        user.setTwoFactorEnabled(true);
        userRepository.save(user);
        invalidateExistingSessions(user, "TWO_FACTOR_ENABLED");
        logSecurityEvent(
                com.hyrrapp.modules.auth.audit.AuthSecurityAuditLogger.EventType.TWO_FACTOR_ENABLED,
                user.getEmail(),
                com.hyrrapp.modules.auth.audit.AuthSecurityAuditLogger.Outcome.SUCCESS,
                "Two-factor authentication enabled",
                null
        );
        log.info("[2FA] Enrollment confirmed.");
        return buildStatus(user);
    }

    @Override
    @Transactional
    public TwoFactorStatusResponse beginDisable(String email, String password) {
        User user = requireUserForUpdate(email);
        if (mfaPolicy != null) mfaPolicy.guardDisable(user.getId(), user.getRole());
        requireManageableAccount(user);
        if (!user.isTwoFactorEnabled()) {
            throw new BadRequestException("Two-factor authentication is already disabled.");
        }
        verifyCurrentPassword(user, password);
        if (hasActiveTotp(user.getId())) return buildStatus(user);
        OtpResponse delivery = otpService.sendOtp(user.getEmail(),
                com.hyrrapp.modules.auth.service.OtpPurpose.TWO_FACTOR_DISABLE);
        if (!delivery.isSent()) {
            org.springframework.http.HttpStatus status = delivery.getMessage() != null
                    && delivery.getMessage().startsWith("Please wait")
                    ? org.springframework.http.HttpStatus.TOO_MANY_REQUESTS
                    : org.springframework.http.HttpStatus.SERVICE_UNAVAILABLE;
            throw new org.springframework.web.server.ResponseStatusException(status, delivery.getMessage());
        }
        return buildStatus(user);
    }

    @Override
    @Transactional
    public TwoFactorStatusResponse confirmDisable(String email, String code) {
        User user = requireUserForUpdate(email);
        if (mfaPolicy != null) mfaPolicy.guardDisable(user.getId(), user.getRole());
        requireManageableAccount(user);
        if (!user.isTwoFactorEnabled()) {
            throw new BadRequestException("Two-factor authentication is already disabled.");
        }
        if (hasActiveTotp(user.getId())) {
            if (authenticatorService == null || !authenticatorService.verifyTotpAndConsume(user.getId(), code)) {
                throw new BadRequestException("A current authenticator code is required to disable authenticator protection.");
            }
            authenticatorService.revokeAllTotpForUser(user.getId());
        } else {
            OtpResponse verification = otpService.verifyOtp(user.getEmail(), code,
                    com.hyrrapp.modules.auth.service.OtpPurpose.TWO_FACTOR_DISABLE);
            if (!verification.isVerified()) throw new BadRequestException(verification.getMessage());
        }
        if (authenticatorService instanceof com.hyrrapp.mfa.JdbcFactors factors) factors.clearRecovery(user.getId());
        user.setTwoFactorEnabled(false);
        userRepository.save(user);
        invalidateExistingSessions(user, "TWO_FACTOR_DISABLED");
        logSecurityEvent(
                com.hyrrapp.modules.auth.audit.AuthSecurityAuditLogger.EventType.TWO_FACTOR_DISABLED,
                user.getEmail(),
                com.hyrrapp.modules.auth.audit.AuthSecurityAuditLogger.Outcome.SUCCESS,
                "Two-factor authentication disabled",
                null
        );
        log.info("[2FA] Disabled for {}", email);
        return buildStatus(user);
    }

    // ── Helpers ───────────────────────────────────────────────────────────────

    private TwoFactorChallengeStore.Challenge resolveSession(String tempToken) {
        if (tempToken == null || tempToken.isBlank() || tempToken.length() > 128
                || !tempToken.matches("^[A-Za-z0-9_-]+$")) {
            throw new BadRequestException("Session expired or invalid. Please sign in again.");
        }
        return challengeStore.find(tempToken)
                .orElseThrow(() -> new BadRequestException("Session expired or invalid. Please sign in again."));
    }

    private User requireUser(String email) {
        return userRepository.findByEmail(email.trim().toLowerCase(java.util.Locale.ROOT))
                .orElseThrow(() -> new ResourceNotFoundException("User", "email", email));
    }

    private User requireUserForUpdate(String email) {
        User user = requireUser(email);
        return userRepository.findByIdForUpdate(user.getId())
                .orElseThrow(() -> new ResourceNotFoundException("User", "email", email));
    }

    private void verifyCurrentPassword(User user, String currentPassword) {
        if (currentPassword == null || currentPassword.isBlank()) {
            throw new BadRequestException("Current password is required to change two-factor authentication.");
        }
        if (!passwordEncoder.matches(currentPassword, user.getPassword())) {
            throw new BadRequestException("Current password is incorrect.");
        }
    }

    private boolean unavailable(User user) {
        return !user.isActive() || user.isDeleted() || !user.isEnabled()
                || (user.getLockedUntil() != null && user.getLockedUntil().isAfter(java.time.LocalDateTime.now()))
                || (user.getAccountExpiryDate() != null && user.getAccountExpiryDate().isBefore(java.time.LocalDate.now()));
    }

    private void requireManageableAccount(User user) {
        if (unavailable(user)) {
            throw new org.springframework.security.authentication.DisabledException(
                    "Two-factor settings are unavailable for an inactive account.");
        }
    }

    private void invalidateExistingSessions(User user, String reason) {
        refreshTokenService.revokeAllUserTokens(user.getId(), reason);
        userRepository.incrementCredentialVersion(user.getId());
        if (deviceTrustService != null) deviceTrustService.revokeAllForUser(user.getId());
    }

    private void logSecurityEvent(com.hyrrapp.modules.auth.audit.AuthSecurityAuditLogger.EventType eventType,
                                  String email,
                                  com.hyrrapp.modules.auth.audit.AuthSecurityAuditLogger.Outcome outcome,
                                  String details,
                                  HttpServletRequest request) {
        if (auditLogger != null) auditLogger.logSecurityEvent(eventType, email, outcome, details, request);
    }

    private TwoFactorStatusResponse buildStatus(User user) {
        return TwoFactorStatusResponse.builder()
                .twoFactorEnabled(user.isTwoFactorEnabled())
                .email(user.getEmail())
                .maskedEmail(maskEmail(user.getEmail()))
                .build();
    }

    private boolean hasActiveTotp(Long userId) {
        if (authenticatorService == null || !authenticatorService.isEnabled()) return false;
        return authenticatorService.list(userId).stream()
                .anyMatch(a -> "TOTP".equals(a.factorType()) && "ACTIVE".equals(a.status()));
    }

    public static String maskEmail(String email) {
        if (email == null || !email.contains("@")) return email;
        String[] parts = email.split("@", 2);
        String local = parts[0];
        String domain = parts[1];
        if (local.length() <= 2) return local.charAt(0) + "***@" + domain;
        return local.charAt(0) + "***" + local.charAt(local.length() - 1) + "@" + domain;
    }
}
