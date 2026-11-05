package com.hyrrapp.billing.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Slf4j
@Component
@RequiredArgsConstructor
@ConditionalOnProperty(name = "hyrrapp.billing.scheduling.enabled", havingValue = "true", matchIfMissing = false)
public class SubscriptionExpiryScheduler {

    private final BillingService billingService;

    @Scheduled(cron = "${hyrrapp.billing.expiry-cron:0 0 * * * *}")
    public void sweepExpiredSubscriptions() {
        log.info("[SubscriptionExpiryScheduler] Starting scheduled subscription expiration sweep...");
        try {
            int expiredCount = billingService.expireDueSubscriptions();
            log.info("[SubscriptionExpiryScheduler] Completed expiration sweep: {} subscriptions transitioned to EXPIRED", expiredCount);
        } catch (Exception e) {
            log.error("[SubscriptionExpiryScheduler] Error during subscription expiration sweep: {}", e.getMessage(), e);
        }
    }
}

