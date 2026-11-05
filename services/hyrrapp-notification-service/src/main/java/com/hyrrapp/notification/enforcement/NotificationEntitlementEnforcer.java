package com.hyrrapp.notification.enforcement;

import com.hyrrapp.common.communication.InternalTenantContext;
import com.hyrrapp.notification.catalog.NotificationFeatureCatalog;
import com.hyrrapp.notification.catalog.NotificationFeatureDefinition;
import com.hyrrapp.notification.catalog.NotificationFeatureId;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.Optional;

/**
 * Module 28: Authoritative Backend Notification Entitlement Enforcer.
 * Central backend boundary enforcing:
 * 1. Principal & Tenant Authorization.
 * 2. Mandatory Security Exemptions.
 * 3. Subscription Plan Feature Entitlement.
 * 4. Concurrency-Safe Usage Quotas & Reservations.
 * 5. High-Throughput Scoped Rate Limiting.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class NotificationEntitlementEnforcer {

    private final NotificationFeatureCatalog featureCatalog;
    private final SubscriptionEntitlementClient entitlementClient;
    private final NotificationUsageAccountingService usageAccountingService;
    private final NotificationRateLimiter rateLimiter;

    public NotificationEntitlementDecision enforce(
            NotificationFeatureId featureId,
            Long tenantId,
            Long userId,
            String idempotencyKey
    ) {
        if (featureId == null) {
            return NotificationEntitlementDecision.deny(
                    null, tenantId, userId,
                    EntitlementReasonCode.FEATURE_NOT_ENTITLED,
                    "Notification feature identifier is null");
        }

        Optional<NotificationFeatureDefinition> featureOpt = featureCatalog.getFeature(featureId);
        if (featureOpt.isEmpty()) {
            return NotificationEntitlementDecision.deny(
                    featureId, tenantId, userId,
                    EntitlementReasonCode.FEATURE_NOT_ENTITLED,
                    "Notification feature is not registered in canonical catalog");
        }
        NotificationFeatureDefinition feature = featureOpt.get();

        // 1. Mandatory Security & Compliance Exemptions
        if (feature.isMandatorySecurity()) {
            return NotificationEntitlementDecision.allowSecurityBypass(featureId, tenantId, userId);
        }

        // 2. Tenant Context & Isolation Validation
        Long effectiveTenantId = resolveEffectiveTenantId(tenantId);
        Long boundTenantId = InternalTenantContext.getCompanyId();
        if (boundTenantId != null && tenantId != null && !boundTenantId.equals(tenantId)) {
            log.warn("Cross-tenant entitlement violation: requested tenant {} != bound tenant {}",
                    tenantId, boundTenantId);
            return NotificationEntitlementDecision.deny(
                    featureId, tenantId, userId,
                    EntitlementReasonCode.TENANT_CONTEXT_INVALID,
                    "Cross-tenant access violation: requested tenant does not match active security context");
        }

        // 3. Rate Limit Enforcement
        NotificationRateLimitResult rateLimitResult = rateLimiter.evaluateTenantRateLimit(
                effectiveTenantId, feature.getFeatureKey(), feature.getRateLimitPolicyKey());
        if (!rateLimitResult.isAllowed()) {
            log.warn("Rate limit exceeded for tenant {} on feature {} [tier={}, resetSeconds={}]",
                    effectiveTenantId, feature.getFeatureKey(), rateLimitResult.getTier(), rateLimitResult.getResetSeconds());
            return NotificationEntitlementDecision.deny(
                    featureId, effectiveTenantId, userId,
                    EntitlementReasonCode.RATE_LIMIT_EXCEEDED,
                    "Rate limit exceeded for tier " + rateLimitResult.getTier() + ". Retry after " + rateLimitResult.getResetSeconds() + " seconds");
        }

        // 4. Feature Entitlement Validation
        if (!feature.hasEntitlementDependency()) {
            // Standard inclusion feature with no billing entitlement requirement
            return NotificationEntitlementDecision.allow(
                    featureId, effectiveTenantId, userId, "STANDARD", null);
        }

        // Resolve Authoritative Subscription State from Billing Domain
        Optional<CompanyEntitlementDto> entitlementOpt = entitlementClient.resolveCompanyEntitlements(effectiveTenantId);
        if (entitlementOpt.isEmpty()) {
            log.warn("Authoritative subscription entitlements unavailable for tenant {}. Failing closed.", effectiveTenantId);
            return NotificationEntitlementDecision.deny(
                    featureId, effectiveTenantId, userId,
                    EntitlementReasonCode.ENTITLEMENT_STATE_UNAVAILABLE,
                    "Authoritative subscription entitlement state is temporarily unavailable");
        }

        CompanyEntitlementDto companyEntitlements = entitlementOpt.get();
        if (!companyEntitlements.isSubscriptionActive()) {
            log.info("Subscription inactive for tenant {}. Denying feature {}", effectiveTenantId, feature.getDisplayName());
            return NotificationEntitlementDecision.deny(
                    featureId, effectiveTenantId, userId,
                    EntitlementReasonCode.SUBSCRIPTION_INACTIVE,
                    "Company subscription is expired, suspended, or inactive");
        }

        String requiredEntitlement = feature.getRequiredEntitlementId();
        if (!companyEntitlements.isFeatureEntitled(requiredEntitlement)) {
            log.info("Tenant {} plan '{}' is not entitled to feature '{}' (requires '{}')",
                    effectiveTenantId, companyEntitlements.getActivePlan(), feature.getDisplayName(), requiredEntitlement);
            return NotificationEntitlementDecision.deny(
                    featureId, effectiveTenantId, userId,
                    EntitlementReasonCode.FEATURE_NOT_ENTITLED,
                    "Feature '" + feature.getDisplayName() + "' requires entitlement '" +
                            requiredEntitlement + "' which is not included in the active plan '" +
                            companyEntitlements.getActivePlan() + "'");
        }

        // 5. Concurrency-Safe Usage Quota Reservation
        UsageReservationResult reservationResult = usageAccountingService.reserveUsage(
                effectiveTenantId, requiredEntitlement, 1, idempotencyKey);

        if (!reservationResult.isReserved()) {
            return NotificationEntitlementDecision.deny(
                    featureId, effectiveTenantId, userId,
                    EntitlementReasonCode.USAGE_LIMIT_REACHED,
                    reservationResult.getMessage());
        }

        // Allowed and Reserved
        return NotificationEntitlementDecision.allow(
                featureId, effectiveTenantId, userId,
                companyEntitlements.getActivePlan(),
                reservationResult.getReservationId());
    }

    public void commitReservation(String reservationId) {
        usageAccountingService.commitUsage(reservationId);
    }

    public void releaseReservation(String reservationId, String reason) {
        usageAccountingService.releaseUsage(reservationId, reason);
    }

    private Long resolveEffectiveTenantId(Long tenantId) {
        if (tenantId != null) {
            return tenantId;
        }
        Long contextTenantId = InternalTenantContext.getCompanyId();
        return contextTenantId != null ? contextTenantId : 0L;
    }
}

