package com.hyrrapp.modules.auth.audit;

import jakarta.servlet.http.HttpServletRequest;
import lombok.extern.slf4j.Slf4j;
import org.slf4j.MDC;
import org.springframework.stereotype.Component;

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
public class AuthSecurityAuditLogger {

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
        ACCOUNT_LOCKED_OR_DISABLED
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
            correlationId = "none";
        }

        String clientIp = extractClientIp(request);
        String userAgent = extractUserAgent(request);
        String maskedPrincipal = maskPrincipal(principalIdentifier);

        if (outcome == Outcome.SECURITY_ALERT) {
            log.error("[IAM-SECURITY-ALERT] timestamp={} event={} principal={} outcome={} correlationId={} ip={} ua={} details={}",
                    Instant.now(), eventType, maskedPrincipal, outcome, correlationId, clientIp, userAgent, details);
        } else if (outcome == Outcome.FAILURE) {
            log.warn("[IAM-SECURITY-EVENT] timestamp={} event={} principal={} outcome={} correlationId={} ip={} ua={} details={}",
                    Instant.now(), eventType, maskedPrincipal, outcome, correlationId, clientIp, userAgent, details);
        } else {
            log.info("[IAM-SECURITY-EVENT] timestamp={} event={} principal={} outcome={} correlationId={} ip={} ua={} details={}",
                    Instant.now(), eventType, maskedPrincipal, outcome, correlationId, clientIp, userAgent, details);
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
        String ip = request.getHeader("X-Forwarded-For");
        if (ip == null || ip.isBlank() || "unknown".equalsIgnoreCase(ip)) {
            ip = request.getHeader("X-Real-IP");
        }
        if (ip == null || ip.isBlank() || "unknown".equalsIgnoreCase(ip)) {
            ip = request.getRemoteAddr();
        }
        if ("0:0:0:0:0:0:0:1".equals(ip) || ip == null) {
            return "127.0.0.1";
        }
        if (ip.contains(",")) {
            ip = ip.split(",")[0].trim();
        }
        return ip;
    }

    private String extractUserAgent(HttpServletRequest request) {
        if (request == null) return "unknown";
        String ua = request.getHeader("User-Agent");
        if (ua == null || ua.isBlank()) return "unknown";
        return ua.length() > 100 ? ua.substring(0, 100) + "..." : ua;
    }
}
