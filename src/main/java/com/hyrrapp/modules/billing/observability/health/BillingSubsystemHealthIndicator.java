package com.hyrrapp.modules.billing.observability.health;

import com.hyrrapp.config.redis.CacheService;
import com.hyrrapp.modules.billing.repository.BillingSettingRepository;
import com.hyrrapp.modules.billing.repository.SubscriptionRepository;
import com.hyrrapp.modules.billing.renewal.SubscriptionRenewalRepository;
import com.hyrrapp.modules.billing.webhook.BillingWebhookEventRepository;
import com.hyrrapp.modules.billing.webhook.WebhookProcessingStatus;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.health.contributor.Health;
import org.springframework.boot.health.contributor.HealthIndicator;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.Map;

/**
 * Enterprise Subsystem Health Indicator for Billing & Payment Infrastructure (Module 59).
 * Evaluates operational readiness, database connectivity, cache availability,
 * webhook processing lag, and gateway credential presence.
 *
 * Distinguishes DEGRADED (non-critical issues like Redis or webhook queue lag) from DOWN (DB outage).
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class BillingSubsystemHealthIndicator implements HealthIndicator {

    private final JdbcTemplate jdbcTemplate;

    @Autowired(required = false)
    private CacheService cacheService;

    @Autowired(required = false)
    private BillingSettingRepository settingRepository;

    @Autowired(required = false)
    private BillingWebhookEventRepository webhookEventRepository;

    @Autowired(required = false)
    private SubscriptionRenewalRepository renewalRepository;

    @Autowired(required = false)
    private SubscriptionRepository subscriptionRepository;

    @Override
    public Health health() {
        Map<String, Object> details = new HashMap<>();
        boolean isDegraded = false;

        // 1. Critical Persistence Check: PostgreSQL
        try {
            Integer result = jdbcTemplate.queryForObject("SELECT 1", Integer.class);
            if (result == null || result != 1) {
                return Health.down().withDetail("database", "UNRESPONSIVE").build();
            }
            details.put("database", "UP");
        } catch (Exception ex) {
            log.error("Billing health check failed: Database connectivity error: {}", ex.getMessage());
            return Health.down(ex)
                    .withDetail("database", "DOWN")
                    .withDetail("error", "Database connection failed")
                    .build();
        }

        // 2. Non-Critical Component: Redis Cache & Fallback
        if (cacheService != null) {
            boolean redisUp = cacheService.isAvailable();
            details.put("redis", redisUp ? "UP" : "DEGRADED_FALLBACK_ACTIVE");
            if (!redisUp) {
                isDegraded = true;
            }
        } else {
            details.put("redis", "NOT_CONFIGURED");
        }

        // 3. Provider Configuration Check: Razorpay Webhook Secret Presence
        if (settingRepository != null) {
            boolean secretConfigured = settingRepository.findBySettingKey("razorpay_webhook_secret").isPresent();
            details.put("paymentGatewayConfig", secretConfigured ? "CONFIGURED" : "MISSING_WEBHOOK_SECRET");
            if (!secretConfigured) {
                isDegraded = true;
            }
        }

        // 4. Webhook Processing Lag Check
        if (webhookEventRepository != null) {
            long pendingCount = webhookEventRepository.countByStatus(WebhookProcessingStatus.ACCEPTED);
            long processingCount = webhookEventRepository.countByStatus(WebhookProcessingStatus.PROCESSING);
            long totalPending = pendingCount + processingCount;

            details.put("webhookQueueDepth", totalPending);

            if (totalPending > 500) {
                details.put("webhookStatus", "BACKLOG_HIGH");
                isDegraded = true;
            } else {
                details.put("webhookStatus", "HEALTHY");
            }
        }

        // 5. Subscription & Renewal Health
        if (renewalRepository != null) {
            try {
                var abandonedLeases = renewalRepository.findAbandonedProcessingLeases(LocalDateTime.now());
                int abandonedCount = abandonedLeases != null ? abandonedLeases.size() : 0;
                details.put("abandonedRenewalLeases", abandonedCount);
                if (abandonedCount > 10) {
                    details.put("renewalWorkerStatus", "STALLED_LEASES_DETECTED");
                    isDegraded = true;
                } else {
                    details.put("renewalWorkerStatus", "HEALTHY");
                }
            } catch (Exception ex) {
                log.warn("Non-fatal error inspecting renewal queue health: {}", ex.getMessage());
            }
        }

        details.put("subsystem", "HIRRAPP_BILLING");
        details.put("evaluatedAt", LocalDateTime.now().toString());

        if (isDegraded) {
            return Health.status("DEGRADED")
                    .withDetails(details)
                    .build();
        }

        return Health.up()
                .withDetails(details)
                .build();
    }
}
