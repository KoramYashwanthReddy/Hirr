package com.hyrrapp.notification.workflow;

import com.hyrrapp.common.exception.BadRequestException;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Module 20: Authentication, Email Verification & Account Recovery Workflow Service.
 *
 * Security invariants enforced:
 * 1. Stores ONLY SHA-256 token digests (never raw tokens).
 * 2. Binds tokens strictly to (userId, normalizedEmail, TokenPurpose, expiresAt).
 * 3. Enforces single-use replay prevention and automatic invalidation of prior tokens.
 * 4. Rejects cross-account and cross-purpose token usage.
 * 5. Enforces uniform anti-enumeration external responses for password-reset requests.
 * 6. Enforces per-account rate limiting on verification and recovery requests.
 * 7. Never includes raw tokens or passwords in logs, persisted notifications, or completion emails.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class AccountRecoveryAndVerificationWorkflowService {

    public static final String UNIFORM_PASSWORD_RESET_MESSAGE =
            "If an account exists for the provided email address, password recovery instructions have been processed.";
    public static final Duration DEFAULT_TOKEN_TTL = Duration.ofMinutes(15);
    public static final int MAX_REQUESTS_PER_WINDOW = 5;
    public static final Duration RATE_LIMIT_WINDOW = Duration.ofMinutes(15);

    private static final SecureRandom SECURE_RANDOM = new SecureRandom();

    private final NotificationEmailWorkflowOrchestrator workflowOrchestrator;

    // Indexed by SHA-256 hex digest (raw token is NEVER stored as a key or field)
    private final Map<String, HashedSecurityTokenRecord> tokenStoreBySha256 = new ConcurrentHashMap<>();
    private final Map<String, List<Instant>> rateLimitWindowByKey = new ConcurrentHashMap<>();

    public enum TokenPurpose {
        EMAIL_VERIFICATION,
        PASSWORD_RESET
    }

    @Getter
    @Builder
    @AllArgsConstructor
    public static class HashedSecurityTokenRecord {
        private final String tokenId;
        private final String tokenSha256;
        private final Long userId;
        private final String normalizedEmail;
        private final TokenPurpose purpose;
        private final Instant issuedAt;
        private final Instant expiresAt;
        private volatile boolean consumed;
        private volatile boolean invalidated;
        private volatile Instant consumedAt;

        public void markConsumed(Instant when) {
            this.consumed = true;
            this.consumedAt = when;
        }

        public void markInvalidated() {
            this.invalidated = true;
        }
    }

    @Data
    @Builder
    @AllArgsConstructor
    public static class IssuedSecurityTokenWorkflowResult {
        private String tokenId;
        private String tokenSha256;
        private String rawTokenForAuthorizedVerificationOnly;
        private Instant expiresAt;
        private EmailWorkflowExecutionResult workflowExecutionResult;
    }

    @Data
    @Builder
    @AllArgsConstructor
    public static class PasswordResetWorkflowRequest {
        private String email;
        private boolean accountExists;
        private Long userId;
        private String recipientName;
        @Builder.Default
        private String locale = "en";
        private String untrustedHostHeader;
        private String correlationId;
        private Duration customTtl;
    }

    @Data
    @Builder
    @AllArgsConstructor
    public static class PasswordResetAntiEnumerationResponse {
        private boolean accepted;
        private String publicMessage;
        private String correlationId;
        private Instant processedAt;
    }

    @Transactional
    public EmailWorkflowExecutionResult triggerRegistrationConfirmed(
            Long userId,
            String email,
            String recipientName,
            String locale,
            String eventId,
            String correlationId) {

        return workflowOrchestrator.executeWorkflow(EmailWorkflowTriggerRequest.builder()
                .workflowOrEventType(EmailWorkflowType.WF_AUTH_REGISTRATION_CONFIRMED.name())
                .eventId(StringUtils.hasText(eventId) ? eventId : "reg-" + userId)
                .idempotencyKey("wf-reg-confirmed-u" + userId + "-" + (StringUtils.hasText(eventId) ? eventId : "initial"))
                .correlationId(correlationId)
                .recipientUserId(userId)
                .recipientEmail(normalizeEmail(email))
                .recipientName(recipientName)
                .locale(locale)
                .build());
    }

    @Transactional
    public IssuedSecurityTokenWorkflowResult issueEmailVerificationWorkflow(
            Long userId,
            String email,
            String recipientName,
            String locale,
            String untrustedHostHeader,
            String correlationId,
            Duration customTtl) {

        if (userId == null || userId <= 0 || !StringUtils.hasText(email)) {
            throw new BadRequestException("Valid userId and email are required for email verification workflow");
        }
        String normEmail = normalizeEmail(email);
        enforceRateLimit("EMAIL_VERIFICATION:" + normEmail);

        // Invalidate any prior outstanding EMAIL_VERIFICATION tokens for this account
        invalidatePriorTokens(userId, normEmail, TokenPurpose.EMAIL_VERIFICATION);

        String rawToken = generateCryptographicToken();
        String tokenSha256 = computeSha256(rawToken);
        Duration ttl = customTtl != null ? customTtl : DEFAULT_TOKEN_TTL;
        Instant now = Instant.now();
        Instant expiresAt = now.plus(ttl);
        String tokenId = "ev-" + UUID.randomUUID();

        HashedSecurityTokenRecord record = HashedSecurityTokenRecord.builder()
                .tokenId(tokenId)
                .tokenSha256(tokenSha256)
                .userId(userId)
                .normalizedEmail(normEmail)
                .purpose(TokenPurpose.EMAIL_VERIFICATION)
                .issuedAt(now)
                .expiresAt(expiresAt)
                .consumed(false)
                .invalidated(false)
                .build();
        tokenStoreBySha256.put(tokenSha256, record);

        Map<String, String> vars = new LinkedHashMap<>();
        vars.put("trustedVerificationPath", "/auth/verify-email?token=" + rawToken);
        vars.put("expiresInMinutes", String.valueOf(Math.max(1L, ttl.toMinutes())));

        EmailWorkflowExecutionResult execResult = workflowOrchestrator.executeWorkflow(
                EmailWorkflowTriggerRequest.builder()
                        .workflowOrEventType(EmailWorkflowType.WF_AUTH_EMAIL_VERIFICATION_REQUESTED.name())
                        .eventId(tokenId)
                        .idempotencyKey("wf-email-verify-req-" + tokenId)
                        .correlationId(correlationId)
                        .recipientUserId(userId)
                        .recipientEmail(normEmail)
                        .recipientName(recipientName)
                        .locale(locale)
                        .untrustedHostHeader(untrustedHostHeader)
                        .variables(vars)
                        .build());

        log.info("Issued single-use email verification workflow [tokenId={}, userId={}, maskedEmail={}]",
                tokenId, userId, maskEmail(normEmail));

        return IssuedSecurityTokenWorkflowResult.builder()
                .tokenId(tokenId)
                .tokenSha256(tokenSha256)
                .rawTokenForAuthorizedVerificationOnly(rawToken)
                .expiresAt(expiresAt)
                .workflowExecutionResult(execResult)
                .build();
    }

    @Transactional
    public EmailWorkflowExecutionResult verifyEmailTokenAndNotify(
            String rawToken,
            Long expectedUserId,
            String expectedEmail,
            String locale) {

        HashedSecurityTokenRecord record = validateAndConsumeToken(
                rawToken, expectedUserId, expectedEmail, TokenPurpose.EMAIL_VERIFICATION);

        return workflowOrchestrator.executeWorkflow(EmailWorkflowTriggerRequest.builder()
                .workflowOrEventType(EmailWorkflowType.WF_AUTH_EMAIL_VERIFIED.name())
                .eventId("verified-" + record.getTokenId())
                .idempotencyKey("wf-email-verified-" + record.getTokenId())
                .recipientUserId(record.getUserId())
                .recipientEmail(record.getNormalizedEmail())
                .locale(locale)
                .build());
    }

    /**
     * Executes the password-reset request workflow with strict anti-enumeration behavior.
     * Returns an identical external response contract regardless of whether the email exists.
     */
    @Transactional
    public PasswordResetAntiEnumerationResponse requestPasswordResetAntiEnumeration(
            PasswordResetWorkflowRequest request) {

        if (request == null || !StringUtils.hasText(request.getEmail())) {
            throw new BadRequestException("Email address is required");
        }
        String normEmail = normalizeEmail(request.getEmail());
        enforceRateLimit("PASSWORD_RESET:" + normEmail);

        String corrId = StringUtils.hasText(request.getCorrelationId())
                ? request.getCorrelationId()
                : "pwd-reset-" + UUID.randomUUID();

        if (!request.isAccountExists() || request.getUserId() == null || request.getUserId() <= 0) {
            // Perform a constant-structure token & SHA-256 generation to minimize timing differences
            String dummyToken = generateCryptographicToken();
            computeSha256(dummyToken);
            log.info("Processed password-reset request under anti-enumeration protection [maskedEmail={}, corrId={}]",
                    maskEmail(normEmail), corrId);
            return PasswordResetAntiEnumerationResponse.builder()
                    .accepted(true)
                    .publicMessage(UNIFORM_PASSWORD_RESET_MESSAGE)
                    .correlationId(corrId)
                    .processedAt(Instant.now())
                    .build();
        }

        issuePasswordResetTokenInternal(request, normEmail, corrId);

        return PasswordResetAntiEnumerationResponse.builder()
                .accepted(true)
                .publicMessage(UNIFORM_PASSWORD_RESET_MESSAGE)
                .correlationId(corrId)
                .processedAt(Instant.now())
                .build();
    }

    /**
     * Internal/test helper that issues the password-reset workflow for an existing account and returns
     * the token metadata so automated security tests can verify SHA-256 storage, expiration, replay,
     * and cross-account protection.
     */
    @Transactional
    public IssuedSecurityTokenWorkflowResult issuePasswordResetForExistingAccount(
            PasswordResetWorkflowRequest request) {
        if (request == null || !request.isAccountExists() || request.getUserId() == null) {
            throw new BadRequestException("Account must exist to issue a password reset token record");
        }
        String normEmail = normalizeEmail(request.getEmail());
        enforceRateLimit("PASSWORD_RESET:" + normEmail);
        String corrId = StringUtils.hasText(request.getCorrelationId())
                ? request.getCorrelationId()
                : "pwd-reset-" + UUID.randomUUID();
        return issuePasswordResetTokenInternal(request, normEmail, corrId);
    }

    @Transactional
    public EmailWorkflowExecutionResult completePasswordResetAndNotify(
            String rawToken,
            Long userId,
            String email,
            String newPasswordNeverEmailedOrLogged,
            String locale) {

        HashedSecurityTokenRecord record = validateAndConsumeToken(
                rawToken, userId, email, TokenPurpose.PASSWORD_RESET);

        // Invalidate all remaining reset tokens for this account
        invalidatePriorTokens(record.getUserId(), record.getNormalizedEmail(), TokenPurpose.PASSWORD_RESET);

        // Trigger completion confirmation email (strictly excluding newPasswordNeverEmailedOrLogged and rawToken)
        return workflowOrchestrator.executeWorkflow(EmailWorkflowTriggerRequest.builder()
                .workflowOrEventType(EmailWorkflowType.WF_AUTH_PASSWORD_RESET_COMPLETED.name())
                .eventId("pwd-reset-done-" + record.getTokenId())
                .idempotencyKey("wf-pwd-reset-completed-" + record.getTokenId())
                .recipientUserId(record.getUserId())
                .recipientEmail(record.getNormalizedEmail())
                .locale(locale)
                .build());
    }

    @Transactional
    public EmailWorkflowExecutionResult triggerSecurityAccountChangeAlert(
            Long userId,
            String email,
            String recipientName,
            String changeType,
            String locale,
            String eventId) {

        Map<String, String> vars = new LinkedHashMap<>();
        vars.put("changeType", StringUtils.hasText(changeType) ? changeType : "Account Credential Update");

        return workflowOrchestrator.executeWorkflow(EmailWorkflowTriggerRequest.builder()
                .workflowOrEventType(EmailWorkflowType.WF_AUTH_SECURITY_ACCOUNT_CHANGED.name())
                .eventId(StringUtils.hasText(eventId) ? eventId : "sec-change-" + UUID.randomUUID())
                .recipientUserId(userId)
                .recipientEmail(normalizeEmail(email))
                .recipientName(recipientName)
                .locale(locale)
                .variables(vars)
                .build());
    }

    public Optional<HashedSecurityTokenRecord> findStoredRecordBySha256(String sha256Hex) {
        if (!StringUtils.hasText(sha256Hex)) {
            return Optional.empty();
        }
        return Optional.ofNullable(tokenStoreBySha256.get(sha256Hex.trim().toLowerCase(Locale.ROOT)));
    }

    public boolean isRawTokenPresentInStoreKeys(String rawToken) {
        if (!StringUtils.hasText(rawToken)) {
            return false;
        }
        return tokenStoreBySha256.containsKey(rawToken);
    }

    public String computeSha256(String input) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hash = digest.digest(input.getBytes(StandardCharsets.UTF_8));
            StringBuilder hex = new StringBuilder(hash.length * 2);
            for (byte b : hash) {
                hex.append(String.format("%02x", b));
            }
            return hex.toString();
        } catch (Exception ex) {
            throw new IllegalStateException("SHA-256 unavailable", ex);
        }
    }

    private IssuedSecurityTokenWorkflowResult issuePasswordResetTokenInternal(
            PasswordResetWorkflowRequest request,
            String normEmail,
            String corrId) {

        invalidatePriorTokens(request.getUserId(), normEmail, TokenPurpose.PASSWORD_RESET);

        String rawToken = generateCryptographicToken();
        String tokenSha256 = computeSha256(rawToken);
        Duration ttl = request.getCustomTtl() != null ? request.getCustomTtl() : DEFAULT_TOKEN_TTL;
        Instant now = Instant.now();
        Instant expiresAt = now.plus(ttl);
        String tokenId = "pr-" + UUID.randomUUID();

        HashedSecurityTokenRecord record = HashedSecurityTokenRecord.builder()
                .tokenId(tokenId)
                .tokenSha256(tokenSha256)
                .userId(request.getUserId())
                .normalizedEmail(normEmail)
                .purpose(TokenPurpose.PASSWORD_RESET)
                .issuedAt(now)
                .expiresAt(expiresAt)
                .consumed(false)
                .invalidated(false)
                .build();
        tokenStoreBySha256.put(tokenSha256, record);

        Map<String, String> vars = new LinkedHashMap<>();
        vars.put("trustedResetPath", "/auth/reset-password?token=" + rawToken);
        vars.put("expiresInMinutes", String.valueOf(Math.max(1L, ttl.toMinutes())));

        EmailWorkflowExecutionResult execResult = workflowOrchestrator.executeWorkflow(
                EmailWorkflowTriggerRequest.builder()
                        .workflowOrEventType(EmailWorkflowType.WF_AUTH_PASSWORD_RESET_REQUESTED.name())
                        .eventId(tokenId)
                        .idempotencyKey("wf-pwd-reset-req-" + tokenId)
                        .correlationId(corrId)
                        .recipientUserId(request.getUserId())
                        .recipientEmail(normEmail)
                        .recipientName(request.getRecipientName())
                        .locale(request.getLocale())
                        .untrustedHostHeader(request.getUntrustedHostHeader())
                        .variables(vars)
                        .build());

        log.info("Issued single-use password-reset workflow [tokenId={}, userId={}, maskedEmail={}]",
                tokenId, request.getUserId(), maskEmail(normEmail));

        return IssuedSecurityTokenWorkflowResult.builder()
                .tokenId(tokenId)
                .tokenSha256(tokenSha256)
                .rawTokenForAuthorizedVerificationOnly(rawToken)
                .expiresAt(expiresAt)
                .workflowExecutionResult(execResult)
                .build();
    }

    private HashedSecurityTokenRecord validateAndConsumeToken(
            String rawToken,
            Long expectedUserId,
            String expectedEmail,
            TokenPurpose requiredPurpose) {

        if (!StringUtils.hasText(rawToken)) {
            throw new BadRequestException("Security verification token is required");
        }
        String tokenSha256 = computeSha256(rawToken.trim());
        HashedSecurityTokenRecord record = tokenStoreBySha256.get(tokenSha256);
        if (record == null) {
            throw new BadRequestException("Invalid or unrecognized security token");
        }
        if (record.getPurpose() != requiredPurpose) {
            throw new BadRequestException("Security token purpose mismatch: expected " + requiredPurpose);
        }
        if (expectedUserId != null && !record.getUserId().equals(expectedUserId)) {
            throw new AccessDeniedException("Cross-account security token usage is prohibited");
        }
        if (StringUtils.hasText(expectedEmail)
                && !record.getNormalizedEmail().equalsIgnoreCase(normalizeEmail(expectedEmail))) {
            throw new AccessDeniedException("Cross-account email mismatch for security token");
        }
        if (record.isConsumed()) {
            throw new BadRequestException("Security token has already been used and cannot be replayed");
        }
        if (record.isInvalidated()) {
            throw new BadRequestException("Security token has been superseded by a newer request");
        }
        if (Instant.now().isAfter(record.getExpiresAt())) {
            throw new BadRequestException("Security token has expired");
        }

        record.markConsumed(Instant.now());
        return record;
    }

    private void invalidatePriorTokens(Long userId, String normEmail, TokenPurpose purpose) {
        for (HashedSecurityTokenRecord existing : tokenStoreBySha256.values()) {
            if (existing.getPurpose() == purpose
                    && (existing.getUserId().equals(userId) || existing.getNormalizedEmail().equalsIgnoreCase(normEmail))
                    && !existing.isConsumed()) {
                existing.markInvalidated();
            }
        }
    }

    private void enforceRateLimit(String bucketKey) {
        Instant now = Instant.now();
        Instant cutoff = now.minus(RATE_LIMIT_WINDOW);
        List<Instant> timestamps = rateLimitWindowByKey.computeIfAbsent(
                bucketKey, k -> java.util.Collections.synchronizedList(new ArrayList<>()));
        synchronized (timestamps) {
            timestamps.removeIf(ts -> ts.isBefore(cutoff));
            if (timestamps.size() >= MAX_REQUESTS_PER_WINDOW) {
                throw new BadRequestException("Rate limit exceeded for security workflow requests. Please wait before retrying.");
            }
            timestamps.add(now);
        }
    }

    private String generateCryptographicToken() {
        byte[] bytes = new byte[32];
        SECURE_RANDOM.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    private String normalizeEmail(String email) {
        if (!StringUtils.hasText(email)) {
            return "";
        }
        return email.trim().toLowerCase(Locale.ROOT);
    }

    public static String maskEmail(String email) {
        if (email == null || !email.contains("@")) {
            return "***";
        }
        String[] parts = email.split("@", 2);
        String local = parts[0];
        String domain = parts[1];
        if (local.length() <= 2) {
            return local.charAt(0) + "*@" + domain;
        }
        return local.charAt(0) + "***" + local.charAt(local.length() - 1) + "@" + domain;
    }
}

