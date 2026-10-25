package com.hyrrapp.common.tenant;

import jakarta.servlet.http.HttpServletRequest;
import lombok.extern.slf4j.Slf4j;
import org.slf4j.MDC;
import org.springframework.stereotype.Component;

import java.time.Instant;

/**
 * Enterprise Audit Logger for Multi-Tenant Context Resolution & Cross-Service Authorization.
 * Standardizes audit telemetry for tenant isolation events, unauthorized cross-tenant attempts,
 * and privileged cross-tenant administrator operations.
 *
 * CRITICAL RULE: Never logs passwords, tokens, secrets, or sensitive resume contents.
 */
@Slf4j
@Component
public class TenantSecurityAuditLogger {

    public enum EventType {
        TENANT_CONTEXT_RESOLVED,
        TENANT_ACCESS_DENIED,
        CROSS_TENANT_ADMIN_ACCESS,
        TENANT_DATA_ACCESS_DENIED,
        TENANT_MEMBERSHIP_REVOKED
    }

    public enum Outcome {
        SUCCESS,
        DENIED,
        SECURITY_ALERT
    }

    public void logTenantEvent(
            EventType eventType,
            Long tenantId,
            String principalEmail,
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
        String maskedPrincipal = maskPrincipal(principalEmail);

        if (outcome == Outcome.SECURITY_ALERT || outcome == Outcome.DENIED) {
            log.warn("[TENANT-SECURITY] timestamp={} event={} tenantId={} principal={} outcome={} correlationId={} ip={} details={}",
                    Instant.now(), eventType, tenantId, maskedPrincipal, outcome, correlationId, clientIp, details);
        } else {
            log.info("[TENANT-SECURITY] timestamp={} event={} tenantId={} principal={} outcome={} correlationId={} ip={} details={}",
                    Instant.now(), eventType, tenantId, maskedPrincipal, outcome, correlationId, clientIp, details);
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
        if (request == null) return "internal";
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
}
