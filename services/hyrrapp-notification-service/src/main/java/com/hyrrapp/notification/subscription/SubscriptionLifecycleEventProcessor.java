package com.hyrrapp.notification.subscription;

import com.hyrrapp.common.contract.event.payload.SubscriptionLifecycleEventPayload;
import com.hyrrapp.notification.enforcement.SubscriptionEntitlementClient;
import com.hyrrapp.notification.service.NotificationConsumerInboxCoordinator;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.Optional;
import java.util.Set;

/**
 * Module 29: Subscription Lifecycle Event Processor.
 * Processes subscription lifecycle events from the message broker, updates the local
 * notification-side eligibility projection, enforces aggregate version fencing against
 * stale out-of-order events, and invalidates entitlement caches.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class SubscriptionLifecycleEventProcessor {

    public static final String CONSUMER_NAME = "hyrrapp-notification-service.subscription-lifecycle-processor";

    private final CompanySubscriptionProjectionRepository projectionRepository;
    private final SubscriptionEntitlementClient entitlementClient;
    private final NotificationConsumerInboxCoordinator inboxCoordinator;

    @Transactional
    public boolean processLifecycleEvent(
            String eventId,
            String eventType,
            Integer eventVersion,
            SubscriptionLifecycleEventPayload payload,
            Long aggregateVersion
    ) {
        if (payload == null || payload.getCompanyId() == null) {
            log.warn("Discarding malformed subscription event [id={}]: payload or companyId is null", eventId);
            return false;
        }

        Long companyId = payload.getCompanyId();
        Long effectiveVersion = aggregateVersion != null ? aggregateVersion
                : (payload.getPlanVersion() != null ? payload.getPlanVersion().longValue() : 1L);

        // 1. Inbox Deduplication & Monotonic Aggregate Ordering Check
        if (inboxCoordinator != null && eventId != null && !eventId.isBlank()) {
            Optional<Boolean> outcome = inboxCoordinator.executeIdempotently(
                    eventId,
                    CONSUMER_NAME,
                    eventType,
                    eventVersion != null ? eventVersion : 1,
                    String.valueOf(companyId),
                    String.valueOf(companyId),
                    effectiveVersion,
                    () -> applySubscriptionEvent(eventId, eventType, payload, effectiveVersion)
            );
            return outcome.orElse(false);
        }

        // Direct application if inboxCoordinator is bypassed
        return applySubscriptionEvent(eventId, eventType, payload, effectiveVersion);
    }

    private boolean applySubscriptionEvent(
            String eventId,
            String eventType,
            SubscriptionLifecycleEventPayload payload,
            Long eventVersion
    ) {
        Long companyId = payload.getCompanyId();
        Optional<CompanySubscriptionProjection> existingOpt = projectionRepository.findByCompanyId(companyId);

        LocalDateTime eventTime = payload.getOccurredAt() != null
                ? LocalDateTime.ofInstant(payload.getOccurredAt(), ZoneId.systemDefault())
                : LocalDateTime.now();

        if (existingOpt.isPresent()) {
            CompanySubscriptionProjection projection = existingOpt.get();

            // 2. Stale Event Protection: Fencing by aggregate version
            if (projection.getLastAppliedVersion() != null && eventVersion <= projection.getLastAppliedVersion()) {
                log.info("Suppressing stale subscription event [id={}, type={}] for company {} (incoming v{} <= applied v{})",
                        eventId, eventType, companyId, eventVersion, projection.getLastAppliedVersion());
                return false;
            }

            // 3. Stale Event Protection: Timestamp sanity check
            if (projection.getLastAppliedEventTimestamp() != null &&
                    eventTime.isBefore(projection.getLastAppliedEventTimestamp().minusSeconds(1))) {
                log.info("Suppressing out-of-order subscription event [id={}, type={}] for company {} (incoming timestamp {} < applied {})",
                        eventId, eventType, companyId, eventTime, projection.getLastAppliedEventTimestamp());
                return false;
            }

            // Update projection fields
            updateProjectionFromPayload(projection, payload, eventId, eventTime, eventVersion);
            projectionRepository.save(projection);
            log.info("Updated subscription projection for company {} to plan '{}' [status={}, version={}]",
                    companyId, projection.getPlanCode(), projection.getStatus(), eventVersion);
        } else {
            // Create initial projection
            CompanySubscriptionProjection newProjection = CompanySubscriptionProjection.builder()
                    .subscriptionId(payload.getSubscriptionId())
                    .companyId(companyId)
                    .planCode(payload.getPlanCode() != null ? payload.getPlanCode() : "STANDARD")
                    .planVersion(payload.getPlanVersion() != null ? payload.getPlanVersion() : 1)
                    .status(payload.getNewStatus() != null ? payload.getNewStatus() : "ACTIVE")
                    .subscriptionActive(isStatusActive(payload.getNewStatus()))
                    .currentPeriodStart(payload.getCurrentPeriodStart())
                    .currentPeriodEnd(payload.getCurrentPeriodEnd())
                    .cancelEffectiveAt(payload.getCancelEffectiveAt())
                    .entitledFeatures(resolveEntitledFeaturesString(payload.getPlanCode()))
                    .lastAppliedEventId(eventId)
                    .lastAppliedEventTimestamp(eventTime)
                    .lastAppliedVersion(eventVersion)
                    .reconciliationStatus("IN_SYNC")
                    .build();

            projectionRepository.save(newProjection);
            log.info("Created new subscription projection for company {} [plan={}, status={}, version={}]",
                    companyId, newProjection.getPlanCode(), newProjection.getStatus(), eventVersion);
        }

        // 4. Invalidate local entitlement cache in SubscriptionEntitlementClient
        if (entitlementClient != null) {
            entitlementClient.invalidateCache(companyId);
        }

        return true;
    }

    private void updateProjectionFromPayload(
            CompanySubscriptionProjection projection,
            SubscriptionLifecycleEventPayload payload,
            String eventId,
            LocalDateTime eventTime,
            Long eventVersion
    ) {
        if (payload.getSubscriptionId() != null) {
            projection.setSubscriptionId(payload.getSubscriptionId());
        }
        if (payload.getPlanCode() != null) {
            projection.setPlanCode(payload.getPlanCode());
            projection.setEntitledFeatures(resolveEntitledFeaturesString(payload.getPlanCode()));
        }
        if (payload.getPlanVersion() != null) {
            projection.setPlanVersion(payload.getPlanVersion());
        }
        if (payload.getNewStatus() != null) {
            projection.setStatus(payload.getNewStatus());
            projection.setSubscriptionActive(isStatusActive(payload.getNewStatus()));
        }
        if (payload.getCurrentPeriodStart() != null) {
            projection.setCurrentPeriodStart(payload.getCurrentPeriodStart());
        }
        if (payload.getCurrentPeriodEnd() != null) {
            projection.setCurrentPeriodEnd(payload.getCurrentPeriodEnd());
        }
        if (payload.getCancelEffectiveAt() != null) {
            projection.setCancelEffectiveAt(payload.getCancelEffectiveAt());
        }

        projection.setLastAppliedEventId(eventId);
        projection.setLastAppliedEventTimestamp(eventTime);
        projection.setLastAppliedVersion(eventVersion);
        projection.setReconciliationStatus("IN_SYNC");
    }

    private boolean isStatusActive(String status) {
        if (status == null) return false;
        String s = status.trim().toUpperCase();
        return "ACTIVE".equals(s) || "TRIALING".equals(s);
    }

    public String resolveEntitledFeaturesString(String planCode) {
        if (planCode == null) return "";
        String p = planCode.trim().toUpperCase();
        return switch (p) {
            case "ENTERPRISE", "CUSTOM" -> String.join(",", Set.of(
                    "ENT_NOTIFICATION_OUTBOUND_WEBHOOK",
                    "ENT_NOTIFICATION_SMS_REMINDERS",
                    "ENT_NOTIFICATION_BILLING_ALERTS",
                    "ENT_NOTIFICATION_CUSTOM_DIGEST"
            ));
            case "PROFESSIONAL", "PRO" -> String.join(",", Set.of(
                    "ENT_NOTIFICATION_BILLING_ALERTS",
                    "ENT_NOTIFICATION_CUSTOM_DIGEST"
            ));
            case "STANDARD", "GROWTH" -> "ENT_NOTIFICATION_BILLING_ALERTS";
            default -> "";
        };
    }
}

