package com.hyrrapp.notification.enforcement;

import com.hyrrapp.notification.catalog.NotificationFeatureId;
import lombok.Builder;
import lombok.Getter;

import java.time.Instant;

/**
 * Module 28: Auditable Entitlement Enforcement Decision.
 * Encapsulates the outcome of evaluating backend feature authorization,
 * subscription tier entitlement, usage quota availability, and rate limiting.
 */
@Getter
@Builder
public class NotificationEntitlementDecision {

    private final boolean allowed;
    private final NotificationFeatureId featureId;
    private final String featureKey;
    private final Long companyId;
    private final Long userId;
    private final EntitlementReasonCode reasonCode;
    private final String message;
    private final String activePlan;
    private final String reservationId;
    private final Instant decisionTimestamp;
    private final boolean cached;
    private final boolean degraded;

    public static NotificationEntitlementDecision allow(
            NotificationFeatureId featureId,
            Long companyId,
            Long userId,
            String activePlan,
            String reservationId
    ) {
        return NotificationEntitlementDecision.builder()
                .allowed(true)
                .featureId(featureId)
                .featureKey(featureId != null ? featureId.name() : null)
                .companyId(companyId)
                .userId(userId)
                .reasonCode(EntitlementReasonCode.ALLOWED)
                .message("Notification operation is authorized and entitled")
                .activePlan(activePlan)
                .reservationId(reservationId)
                .decisionTimestamp(Instant.now())
                .cached(false)
                .degraded(false)
                .build();
    }

    public static NotificationEntitlementDecision allowSecurityBypass(
            NotificationFeatureId featureId,
            Long companyId,
            Long userId
    ) {
        return NotificationEntitlementDecision.builder()
                .allowed(true)
                .featureId(featureId)
                .featureKey(featureId != null ? featureId.name() : null)
                .companyId(companyId)
                .userId(userId)
                .reasonCode(EntitlementReasonCode.MANDATORY_SECURITY_BYPASS)
                .message("Essential security and compliance notification overrides commercial entitlement checks")
                .activePlan("SYSTEM_SECURITY")
                .decisionTimestamp(Instant.now())
                .cached(false)
                .degraded(false)
                .build();
    }

    public static NotificationEntitlementDecision deny(
            NotificationFeatureId featureId,
            Long companyId,
            Long userId,
            EntitlementReasonCode reasonCode,
            String message
    ) {
        return NotificationEntitlementDecision.builder()
                .allowed(false)
                .featureId(featureId)
                .featureKey(featureId != null ? featureId.name() : null)
                .companyId(companyId)
                .userId(userId)
                .reasonCode(reasonCode)
                .message(message)
                .decisionTimestamp(Instant.now())
                .cached(false)
                .degraded(false)
                .build();
    }

    public static NotificationEntitlementDecision denyWithDegraded(
            NotificationFeatureId featureId,
            Long companyId,
            Long userId,
            EntitlementReasonCode reasonCode,
            String message
    ) {
        return NotificationEntitlementDecision.builder()
                .allowed(false)
                .featureId(featureId)
                .featureKey(featureId != null ? featureId.name() : null)
                .companyId(companyId)
                .userId(userId)
                .reasonCode(reasonCode)
                .message(message)
                .decisionTimestamp(Instant.now())
                .cached(false)
                .degraded(true)
                .build();
    }
}

