package com.hyrrapp.modules.billing.service;

import com.hyrrapp.modules.billing.scheduler.BillingDistributedJobCoordinator;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.util.Map;

@Component
@RequiredArgsConstructor
@Slf4j
public class SubscriptionRenewalScheduler {

    private final SuperAdminBillingService billingService;
    private final BillingDistributedJobCoordinator jobCoordinator;

    /**
     * Daily scheduled job executing subscription renewals & expiry processing at 01:00 AM.
     * Cron: "0 0 1 * * ?"
     * Protected against multi-instance concurrent execution via BillingDistributedJobCoordinator.
     */
    @Scheduled(cron = "0 0 1 * * ?")
    public void runDailySubscriptionRenewalJob() {
        log.info("Starting automated daily subscription renewal job under distributed coordination...");
        jobCoordinator.executeWithLock("subscription-renewal-job", 300, () -> {
            try {
                Map<String, Object> summary = billingService.processScheduledRenewals();
                log.info("Completed automated daily subscription renewal job successfully: {}", summary);
            } catch (Exception e) {
                log.error("Error executing automated daily subscription renewal job", e);
                throw e;
            }
        });
    }
}
