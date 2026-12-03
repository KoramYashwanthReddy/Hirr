package com.hyrrapp.modules.auth.audit;

import jakarta.servlet.http.HttpServletRequest;
import lombok.extern.slf4j.Slf4j;
import lombok.RequiredArgsConstructor;
import org.slf4j.MDC;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.time.Instant;
import java.util.Objects;

/**
 * Enterprise Security Audit Logger for centralized Identity & Access Management (IAM).
 * Standardizes security telemetry for all authentication, credential rotation, session termination,
 * and security violation events.
 *
 * CRITICAL RULE: NEVER logs passwords, complete JWT bearer tokens, raw refresh tokens,
 * cryptographic keys, or raw OTP codes.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class AuthSecurityAuditLogger {

    private final AuthenticationAuditPersistenceService persistenceService;

    public enum EventType {
        AUTHENTICATION_SUCCESS,
        AUTHENTICATION_FAILED,
        TOKEN_ISSUED,
        TOKEN_REFRESHED,
        TOKEN_REPLAY_ATTACK_DETECTED,
        TOKEN_REVOKED,
        USER_LOGOUT,
        PASSWORD_RESET_REQUESTED,
        PASSWORD_RESET_COMPLETED,
        PASSWORD_CHANGED,
        ADMIN_PASSWORD_RESET_REQUESTED,
        ACCOUNT_LOCKED_OR_DISABLED,
        TWO_FACTOR_VERIFICATION_FAILED,
        TWO_FACTOR_VERIFICATION_SUCCESS,
        TWO_FACTOR_ENABLED,
        TWO_FACTOR_DISABLED,
        TRUSTED_DEVICE_REVOKED
    }

    public enum Outcome {
        SUCCESS,
        FAILURE,
        SECURITY_ALERT
    }

    public void logSecurityEvent(
            EventType eventType,
            String principalIdentifier,
            Outcome outcome,
            String details,
            HttpServletRequest request) {

        String correlationId = MDC.get("correlationId");
        if (correlationId == null && request != null) {
            correlationId = request.getHeader("X-Correlation-Id");
        }
        if (correlationId == null) {
            correlationId = java.util.UUID.randomUUID().toString();
        }

        String clientIp = extractClientIp(request);
        String userAgent = extractUserAgent(request);
        String maskedPrincipal = sanitize(maskPrincipal(principalIdentifier), 255);
        String safeDetails = sanitize(details, 500);
        String safeCorrelationId = sanitize(correlationId, 128);

        Runnable persistEvent = () -> persistSafely(eventType, maskedPrincipal, outcome,
                safeCorrelationId, clientIp, userAgent, safeDetails);
        if (outcome == Outcome.SUCCESS && TransactionSynchronizationManager.isSynchronizationActive()
                && TransactionSynchronizationManager.isActualTransactionActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    persistEvent.run();
                }
            });
        } else {
            persistEvent.run();
        }

        if (outcome == Outcome.SECURITY_ALERT) {
            log.error("[IAM-SECURITY-ALERT] timestamp={} event={} principal={} outcome={} correlationId={} ip={} ua={} details={}",
                    Instant.now(), eventType, maskedPrincipal, outcome, safeCorrelationId, clientIp, userAgent, safeDetails);
        } else if (outcome == Outcome.FAILURE) {
            log.warn("[IAM-SECURITY-EVENT] timestamp={} event={} principal={} outcome={} correlationId={} ip={} ua={} details={}",
                    Instant.now(), eventType, maskedPrincipal, outcome, safeCorrelationId, clientIp, userAgent, safeDetails);
        } else {
            log.info("[IAM-SECURITY-EVENT] timestamp={} event={} principal={} outcome={} correlationId={} ip={} ua={} details={}",
                    Instant.now(), eventType, maskedPrincipal, outcome, safeCorrelationId, clientIp, userAgent, safeDetails);
        }
    }

    private String maskPrincipal(String principal) {
        if (principal == null || principal.isBlank()) {
            return "anonymous";
        }
        String clean = principal.trim();
        int atIndex = clean.indexOf('@');
        if (atIndex > 1) {
            String userPart = clean.substring(0, atIndex);
            String domainPart = clean.substring(atIndex);
            return userPart.charAt(0) + "***" + domainPart;
        }
        return clean.length() > 2 ? clean.substring(0, 2) + "***" : "***";
    }

    private String extractClientIp(HttpServletRequest request) {
        if (request == null) return "unknown";
        String ip = request.getRemoteAddr();
        if ("0:0:0:0:0:0:0:1".equals(ip) || ip == null) {
            return "127.0.0.1";
        }
        if (ip.contains(",")) {
            ip = ip.split(",")[0].trim();
        }
        return sanitize(ip, 64);
    }

    private String extractUserAgent(HttpServletRequest request) {
        if (request == null) return "unknown";
        return sanitize(request.getHeader("User-Agent"), 128);
    }

    private String sanitize(String value, int maxLength) {
        if (value == null || value.isBlank()) return "unknown";
        String safe = value.replaceAll("[\\p{Cntrl}]", " ").trim();
        return safe.length() > maxLength ? safe.substring(0, maxLength) : safe;
    }

    private void persistSafely(EventType eventType, String principal, Outcome outcome, String correlationId,
                               String clientIp, String userAgent, String details) {
        try {
            persistenceService.record(eventType.name(), principal, outcome.name(), correlationId,
                    clientIp, userAgent, details);
        } catch (RuntimeException persistenceFailure) {
            log.error("Could not persist IAM audit event [{}]; application-log fallback remains active.", eventType);
        }
    }
}
