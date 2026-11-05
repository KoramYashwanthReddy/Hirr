package com.hyrrapp.modules.billing.security.abuse;

import com.hyrrapp.modules.billing.security.abuse.dto.BillingAbuseDtos.*;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Deterministic, multi-signal billing abuse detection engine (Module 19).
 * Evaluates payment verification, webhook signatures, cross-tenant violations,
 * checkout bursts, idempotency thrashing, and administrative access anomalies.
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class BillingAbuseDetectionEngine {

    private final BillingSecurityIncidentService incidentService;
    private final BillingRestrictionService restrictionService;

    // Sliding-window counters for signal tracking: Key -> Tracker
    private final Map<String, SlidingWindowTracker> trackers = new ConcurrentHashMap<>();

    private static class SlidingWindowTracker {
        private final AtomicInteger count = new AtomicInteger(0);
        private volatile Instant windowStart = Instant.now();

        int increment(Duration windowDuration) {
            Instant now = Instant.now();
            if (Duration.between(windowStart, now).compareTo(windowDuration) > 0) {
                synchronized (this) {
                    if (Duration.between(windowStart, now).compareTo(windowDuration) > 0) {
                        count.set(0);
                        windowStart = now;
                    }
                }
            }
            return count.incrementAndGet();
        }

        void reset() {
            count.set(0);
            windowStart = Instant.now();
        }
    }

    private SlidingWindowTracker getTracker(String key) {
        return trackers.computeIfAbsent(key, k -> new SlidingWindowTracker());
    }

    /**
     * Rule 1: Repeated Payment Verification Failures
     * Threshold: >= 5 failures in 5 minutes -> HIGH severity incident, 15m cooling-off restriction
     */
    public boolean recordPaymentVerificationFailure(
            String actorId,
            String clientIp,
            String tenantId,
            String paymentId,
            String orderId,
            String failureReason
    ) {
        String target = (actorId != null && !actorId.isBlank()) ? "user:" + actorId : "ip:" + clientIp;
        String trackKey = "verify_fail:" + target;
        int count = getTracker(trackKey).increment(Duration.ofMinutes(5));

        log.warn("Payment verification failure [count={}] for target [{}]: orderId={}, paymentId={}, reason='{}'",
                count, target, orderId, paymentId, failureReason);

        if (count >= 5) {
            getTracker(trackKey).reset();
            String summary = String.format("Repeated payment verification failures (%d attempts in 5m): orderId=%s, reason=%s",
                    count, orderId, failureReason);

            incidentService.recordIncident(BillingSecurityIncidentDto.builder()
                    .incidentType(BillingIncidentType.PAYMENT_VERIFICATION_ABUSE.name())
                    .severity(BillingIncidentSeverity.HIGH.name())
                    .actorId(actorId)
                    .tenantId(tenantId)
                    .clientIp(clientIp)
                    .endpoint("/api/v1/billing/payments/verify")
                    .summary(summary)
                    .detailsJson(String.format("{\"orderId\":\"%s\",\"paymentId\":\"%s\",\"reason\":\"%s\",\"count\":%d}",
                            orderId, paymentId, failureReason, count))
                    .build());

            restrictionService.applyAutomatedRestriction(
                    (actorId != null && !actorId.isBlank()) ? "USER" : "IP",
                    (actorId != null && !actorId.isBlank()) ? actorId : clientIp,
                    "PAYMENT_VERIFY",
                    "Automated cooling-off restriction due to 5+ payment verification failures",
                    15,
                    "HIGH"
            );
            return true;
        }
        return false;
    }

    /**
     * Rule 2: Repeated Webhook Signature Validation Failures
     * Threshold: >= 5 failures in 10 minutes from same IP -> CRITICAL severity incident, 30m IP block
     */
    public boolean recordWebhookSignatureFailure(String clientIp, String endpoint, String failureDetail) {
        String trackKey = "webhook_sig_fail:" + clientIp;
        int count = getTracker(trackKey).increment(Duration.ofMinutes(10));

        log.warn("Webhook signature validation failure [count={}] from IP [{}]: endpoint='{}', detail='{}'",
                count, clientIp, endpoint, failureDetail);

        if (count >= 5) {
            getTracker(trackKey).reset();
            String summary = String.format("Repeated webhook signature forgery/tampering attempts (%d failures in 10m) from IP %s",
                    count, clientIp);

            incidentService.recordIncident(BillingSecurityIncidentDto.builder()
                    .incidentType(BillingIncidentType.WEBHOOK_SIGNATURE_TAMPERING.name())
                    .severity(BillingIncidentSeverity.CRITICAL.name())
                    .clientIp(clientIp)
                    .endpoint(endpoint != null ? endpoint : "/api/v1/billing/webhooks/razorpay")
                    .summary(summary)
                    .detailsJson(String.format("{\"detail\":\"%s\",\"count\":%d}", failureDetail, count))
                    .build());

            restrictionService.applyAutomatedRestriction(
                    "IP",
                    clientIp,
                    "ALL_BILLING",
                    "Automated IP ban due to repeated forged/invalid webhook signatures",
                    30,
                    "CRITICAL"
            );
            return true;
        }
        return false;
    }

    /**
     * Rule 3: Repeated Cross-Tenant Access Attempts
     * Threshold: >= 3 cross-tenant attempts in 15 minutes -> CRITICAL severity, 30m restriction
     */
    public boolean recordCrossTenantAccessAttempt(
            String actorId,
            String actorEmail,
            String requestedTenantId,
            String actualTenantId,
            String resourceType,
            String resourceId,
            String clientIp
    ) {
        String trackKey = "cross_tenant:" + (actorId != null ? actorId : clientIp);
        int count = getTracker(trackKey).increment(Duration.ofMinutes(15));

        log.warn("Cross-tenant access attempt [count={}] by actor [{}] (email: {}): actualTenant={}, requestedTenant={}, resource={}:{}",
                count, actorId, actorEmail, actualTenantId, requestedTenantId, resourceType, resourceId);

        if (count >= 3) {
            getTracker(trackKey).reset();
            String summary = String.format("Suspicious cross-tenant data access burst (%d attempts in 15m) by actor %s: targeted %s:%s",
                    count, actorId, resourceType, resourceId);

            incidentService.recordIncident(BillingSecurityIncidentDto.builder()
                    .incidentType(BillingIncidentType.CROSS_TENANT_ACCESS_ATTEMPT.name())
                    .severity(BillingIncidentSeverity.CRITICAL.name())
                    .actorId(actorId)
                    .actorEmail(actorEmail)
                    .tenantId(actualTenantId)
                    .clientIp(clientIp)
                    .endpoint("/billing/" + resourceType.toLowerCase())
                    .summary(summary)
                    .detailsJson(String.format("{\"requestedTenant\":\"%s\",\"actualTenant\":\"%s\",\"resourceType\":\"%s\",\"resourceId\":\"%s\"}",
                            requestedTenantId, actualTenantId, resourceType, resourceId))
                    .build());

            restrictionService.applyAutomatedRestriction(
                    "USER",
                    actorId != null ? actorId : clientIp,
                    "ALL_BILLING",
                    "Automated security restriction due to multiple cross-tenant access attempts",
                    30,
                    "CRITICAL"
            );
            return true;
        }
        return false;
    }

    /**
     * Rule 4: Payment Amount / Currency Mismatch
     * Threshold: >= 3 mismatches in 10 minutes -> CRITICAL severity incident
     */
    public boolean recordAmountOrCurrencyMismatch(
            String actorId,
            String clientIp,
            String tenantId,
            String orderId,
            String mismatchDetails
    ) {
        String trackKey = "amt_mismatch:" + (actorId != null ? actorId : clientIp);
        int count = getTracker(trackKey).increment(Duration.ofMinutes(10));

        log.warn("Payment amount/currency mismatch [count={}] for order [{}]: {}", count, orderId, mismatchDetails);

        if (count >= 3) {
            getTracker(trackKey).reset();
            String summary = String.format("Payment tampering detected: repeated amount/currency discrepancies (%d in 10m) on order %s",
                    count, orderId);

            incidentService.recordIncident(BillingSecurityIncidentDto.builder()
                    .incidentType(BillingIncidentType.PAYMENT_AMOUNT_MISMATCH.name())
                    .severity(BillingIncidentSeverity.CRITICAL.name())
                    .actorId(actorId)
                    .tenantId(tenantId)
                    .clientIp(clientIp)
                    .summary(summary)
                    .detailsJson(String.format("{\"orderId\":\"%s\",\"mismatch\":\"%s\",\"count\":%d}",
                            orderId, mismatchDetails, count))
                    .build());
            return true;
        }
        return false;
    }

    /**
     * Rule 5: Automated Checkout Velocity (Card Testing)
     * Threshold: > 10 order creations in 2 minutes without payment completion -> HIGH severity, 10m checkout cooldown
     */
    public boolean recordCheckoutCreation(String actorId, String clientIp, String tenantId) {
        String target = (actorId != null && !actorId.isBlank()) ? "user:" + actorId : "ip:" + clientIp;
        String trackKey = "checkout_burst:" + target;
        int count = getTracker(trackKey).increment(Duration.ofMinutes(2));

        if (count > 10) {
            getTracker(trackKey).reset();
            String summary = String.format("Automated checkout creation burst (>10 orders in 2m) detected for %s", target);

            incidentService.recordIncident(BillingSecurityIncidentDto.builder()
                    .incidentType(BillingIncidentType.CHECKOUT_BURST_ABUSE.name())
                    .severity(BillingIncidentSeverity.HIGH.name())
                    .actorId(actorId)
                    .tenantId(tenantId)
                    .clientIp(clientIp)
                    .endpoint("/api/v1/customer/checkout/order")
                    .summary(summary)
                    .detailsJson(String.format("{\"orderAttempts\":%d,\"windowSeconds\":120}", count))
                    .build());

            restrictionService.applyAutomatedRestriction(
                    (actorId != null && !actorId.isBlank()) ? "USER" : "IP",
                    (actorId != null && !actorId.isBlank()) ? actorId : clientIp,
                    "CHECKOUT",
                    "Automated cooldown due to excessive checkout creation velocity",
                    10,
                    "HIGH"
            );
            return true;
        }
        return false;
    }

    /**
     * Rule 6: Idempotency Key Abuse / Payload Thrashing
     * Threshold: > 5 conflicting payloads on same key in 5 minutes -> MEDIUM severity
     */
    public boolean recordIdempotencyConflict(String actorId, String clientIp, String tenantId, String key) {
        String trackKey = "idemp_abuse:" + (actorId != null ? actorId : clientIp);
        int count = getTracker(trackKey).increment(Duration.ofMinutes(5));

        if (count > 5) {
            getTracker(trackKey).reset();
            String summary = String.format("Idempotency key collision / payload thrashing (>5 in 5m) on key %s", key);

            incidentService.recordIncident(BillingSecurityIncidentDto.builder()
                    .incidentType(BillingIncidentType.IDEMPOTENCY_KEY_ABUSE.name())
                    .severity(BillingIncidentSeverity.MEDIUM.name())
                    .actorId(actorId)
                    .tenantId(tenantId)
                    .clientIp(clientIp)
                    .summary(summary)
                    .detailsJson(String.format("{\"idempotencyKey\":\"%s\",\"count\":%d}", key, count))
                    .build());
            return true;
        }
        return false;
    }

    /**
     * Rule 7: Excessive Billing Export Scraping
     * Threshold: > 5 export requests in 5 minutes -> MEDIUM severity, 15m export cooldown
     */
    public boolean recordExportRequest(String actorId, String clientIp, String tenantId, String endpoint) {
        String target = (actorId != null && !actorId.isBlank()) ? "user:" + actorId : "ip:" + clientIp;
        String trackKey = "export_scraping:" + target;
        int count = getTracker(trackKey).increment(Duration.ofMinutes(5));

        if (count > 5) {
            getTracker(trackKey).reset();
            String summary = String.format("Excessive billing export requests (>5 in 5m) detected for %s", target);

            incidentService.recordIncident(BillingSecurityIncidentDto.builder()
                    .incidentType(BillingIncidentType.BILLING_EXPORT_SCRAPING.name())
                    .severity(BillingIncidentSeverity.MEDIUM.name())
                    .actorId(actorId)
                    .tenantId(tenantId)
                    .clientIp(clientIp)
                    .endpoint(endpoint)
                    .summary(summary)
                    .detailsJson(String.format("{\"exportRequests\":%d,\"windowSeconds\":300}", count))
                    .build());

            restrictionService.applyAutomatedRestriction(
                    (actorId != null && !actorId.isBlank()) ? "USER" : "IP",
                    (actorId != null && !actorId.isBlank()) ? actorId : clientIp,
                    "EXPORTS",
                    "Temporary rate limit on bulk financial exports",
                    15,
                    "MEDIUM"
            );
            return true;
        }
        return false;
    }

    /**
     * Rule 8: Suspicious Administrative Endpoint Probing
     * Threshold: >= 3 denied privileged attempts in 5 minutes -> HIGH severity
     */
    public boolean recordAdminProbe(String actorId, String clientIp, String endpoint) {
        String trackKey = "admin_probe:" + (actorId != null ? actorId : clientIp);
        int count = getTracker(trackKey).increment(Duration.ofMinutes(5));

        if (count >= 3) {
            getTracker(trackKey).reset();
            String summary = String.format("Unauthorized administrative endpoint probing (%d attempts in 5m) on %s", count, endpoint);

            incidentService.recordIncident(BillingSecurityIncidentDto.builder()
                    .incidentType(BillingIncidentType.ADMIN_ENDPOINT_PROBING.name())
                    .severity(BillingIncidentSeverity.HIGH.name())
                    .actorId(actorId)
                    .clientIp(clientIp)
                    .endpoint(endpoint)
                    .summary(summary)
                    .detailsJson(String.format("{\"deniedAttempts\":%d,\"endpoint\":\"%s\"}", count, endpoint))
                    .build());
            return true;
        }
        return false;
    }
}

