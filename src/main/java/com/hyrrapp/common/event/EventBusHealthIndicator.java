package com.hyrrapp.common.event;

import lombok.RequiredArgsConstructor;
import org.springframework.boot.health.contributor.Health;
import org.springframework.boot.health.contributor.HealthIndicator;
import org.springframework.stereotype.Component;

/**
 * Spring Boot HealthIndicator reporting Event Bus and Messaging Platform operational health.
 */
@Component("eventBusHealthIndicator")
@RequiredArgsConstructor
public class EventBusHealthIndicator implements HealthIndicator {

    private final EnterpriseEventBus eventBus;
    private final EventQuarantineRegistry quarantineRegistry;

    @Override
    public Health health() {
        long quarantineSize = quarantineRegistry != null ? quarantineRegistry.getQuarantineCount() : 0;
        long failedCount = eventBus.getTotalFailedCount();

        Health.Builder builder = Health.up()
                .withDetail("messagingPlatform", "HirrApp Enterprise Event Bus (Module 15)")
                .withDetail("transportMode", "IN_PROCESS_ENTERPRISE_DISPATCHER")
                .withDetail("registeredSubscribers", eventBus.getSubscriberCount())
                .withDetail("totalPublished", eventBus.getTotalPublishedCount())
                .withDetail("totalConsumed", eventBus.getTotalConsumedCount())
                .withDetail("totalFailed", failedCount)
                .withDetail("quarantineCount", quarantineSize)
                .withDetail("idempotencyGuard", "ACTIVE");

        return builder.build();
    }
}
