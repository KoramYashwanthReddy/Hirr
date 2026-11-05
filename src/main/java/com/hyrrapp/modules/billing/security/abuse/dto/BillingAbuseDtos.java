package com.hyrrapp.modules.billing.security.abuse.dto;

import lombok.*;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/**
 * Data Transfer Objects for Module 19: Billing Advanced Abuse Detection, Rate Limiting & Security Incident Response.
 */
public final class BillingAbuseDtos {

    private BillingAbuseDtos() {}

    public enum BillingIncidentSeverity {
        INFORMATIONAL,
        LOW,
        MEDIUM,
        HIGH,
        CRITICAL
    }

    public enum BillingIncidentStatus {
        NEW,
        INVESTIGATING,
        RESOLVED,
        FALSE_POSITIVE
    }

    public enum BillingIncidentType {
        PAYMENT_VERIFICATION_ABUSE,
        WEBHOOK_SIGNATURE_TAMPERING,
        CROSS_TENANT_ACCESS_ATTEMPT,
        PAYMENT_AMOUNT_MISMATCH,
        CHECKOUT_BURST_ABUSE,
        IDEMPOTENCY_KEY_ABUSE,
        BILLING_EXPORT_SCRAPING,
        ADMIN_ENDPOINT_PROBING,
        CIRCUIT_BREAKER_TRIPPED
    }

    public enum RestrictionScope {
        ALL_BILLING,
        CHECKOUT,
        PAYMENT_VERIFY,
        EXPORTS,
        ADMIN_OPERATIONS
    }

    public enum RestrictionType {
        IP,
        USER,
        TENANT
    }

    @Getter
    @Setter
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class BillingSecurityIncidentDto {
        private String incidentId;
        private String incidentType;
        private String severity;
        private String actorId;
        private String actorEmail;
        private String tenantId;
        private String clientIp;
        private String endpoint;
        private String correlationId;
        private String summary;
        private String detailsJson;
        private String status;
        private int eventCount;
        private LocalDateTime lastObservedAt;
        private String investigatedBy;
        private String investigationNotes;
        private LocalDateTime resolvedAt;
        private LocalDateTime createdAt;
    }

    @Getter
    @Setter
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class UpdateIncidentStatusRequest {
        private String status; // INVESTIGATING, RESOLVED, FALSE_POSITIVE
        private String investigationNotes;
    }

    @Getter
    @Setter
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class BillingRestrictionDto {
        private String restrictionId;
        private String restrictionType;
        private String targetIdentifier;
        private String scope;
        private String reason;
        private String severity;
        private LocalDateTime expiresAt;
        private boolean active;
        private long secondsRemaining;
        private String releasedBy;
        private LocalDateTime releasedAt;
        private String releaseReason;
        private LocalDateTime createdAt;
    }

    @Getter
    @Setter
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class CreateRestrictionRequest {
        private String restrictionType; // IP, USER, TENANT
        private String targetIdentifier;
        private String scope; // CHECKOUT, PAYMENT_VERIFY, EXPORTS, ALL_BILLING
        private String reason;
        private int durationMinutes;
        private String severity;
    }

    @Getter
    @Setter
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class ReleaseRestrictionRequest {
        private String reason;
    }

    @Getter
    @Setter
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class BillingSecurityMetricsDto {
        private long totalIncidents;
        private long openIncidents;
        private long highOrCriticalIncidents;
        private long activeRestrictions;
        private Map<String, Long> incidentsBySeverity;
        private Map<String, Long> incidentsByType;
        private CircuitBreakerStatusDto circuitBreakerStatus;
    }

    @Getter
    @Setter
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class CircuitBreakerStatusDto {
        private String serviceName;
        private String state; // CLOSED, OPEN, HALF_OPEN
        private int consecutiveFailures;
        private int failureThreshold;
        private long totalCalls;
        private long successfulCalls;
        private long failedCalls;
        private long rejectedCalls;
        private String lastFailureTime;
    }
}

