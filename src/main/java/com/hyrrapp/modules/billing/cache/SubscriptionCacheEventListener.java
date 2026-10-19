package com.hyrrapp.modules.billing.cache;

import com.hyrrapp.modules.automation.event.DomainEvent;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.event.EventListener;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

@Slf4j
@Component
@RequiredArgsConstructor
public class SubscriptionCacheEventListener {

    private final SubscriptionCacheService subscriptionCacheService;

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onDomainEventCommitted(DomainEvent event) {
        if (event == null || event.getEventType() == null) return;
        processEvent(event);
    }

    @EventListener
    public void onStandardEvent(DomainEvent event) {
        // Fallback listener for non-transactional or synchronous events
        if (event == null || event.getEventType() == null) return;
        processEvent(event);
    }

    private void processEvent(DomainEvent event) {
        try {
            switch (event.getEventType()) {
                case SUBSCRIPTION_PLAN_CHANGED -> {
                    log.info("Received SUBSCRIPTION_PLAN_CHANGED event. Invalidating catalog and subscription caches.");
                    subscriptionCacheService.invalidateCatalog("Domain Event: SUBSCRIPTION_PLAN_CHANGED", "outbox-listener");
                    if (event.getAggregateId() != null) {
                        subscriptionCacheService.invalidateSubscription(event.getAggregateId(), event.getUserId(), "Plan changed", "outbox-listener");
                    }
                }
                case SUBSCRIPTION_ACTIVATED, SUBSCRIPTION_RENEWED, SUBSCRIPTION_CANCELLED, SUBSCRIPTION_EXPIRED -> {
                    log.info("Received subscription lifecycle event {}. Invalidating subscription and entitlement caches.", event.getEventType());
                    if (event.getAggregateId() != null) {
                        subscriptionCacheService.invalidateSubscription(event.getAggregateId(), event.getUserId(), event.getEventType().name(), "outbox-listener");
                    }
                    if (event.getUserId() != null) {
                        subscriptionCacheService.invalidateEntitlements(event.getUserId(), event.getEventType().name(), "outbox-listener");
                    }
                }
                case ENTITLEMENT_CHANGED -> {
                    log.info("Received ENTITLEMENT_CHANGED event. Invalidating entitlement cache.");
                    if (event.getUserId() != null) {
                        subscriptionCacheService.invalidateEntitlements(event.getUserId(), "Domain Event: ENTITLEMENT_CHANGED", "outbox-listener");
                    } else if (event.getAggregateId() != null) {
                        subscriptionCacheService.invalidateEntitlements(event.getAggregateId(), "Domain Event: ENTITLEMENT_CHANGED", "outbox-listener");
                    }
                }
                case COMPANY_SEAT_ALLOCATION_CHANGED, ENTERPRISE_CONTRACT_PUBLISHED -> {
                    log.info("Received organization/contract event {}. Invalidating organization billing cache.", event.getEventType());
                    subscriptionCacheService.invalidateCategory(CacheCategory.ORGANIZATION_BILLING, event.getEventType().name(), "outbox-listener");
                }
                default -> {
                    // Ignore unrelated domain events
                }
            }
        } catch (Exception ex) {
            log.error("Error processing domain event {} for cache invalidation: {}", event.getEventType(), ex.getMessage(), ex);
        }
    }
}
