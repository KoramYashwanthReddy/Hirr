package com.hyrrapp.modules.billing.service;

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

    /**
     * Daily scheduled job executing subscription renewals & expiry processing at 01:00 AM.
     * Cron: "0 0 1 * * ?"
     */
    @Scheduled(cron = "0 0 1 * * ?")
    public void runDailySubscriptionRenewalJob() {
        log.info("Starting automated daily subscription renewal job...");
        try {
            Map<String, Object> summary = billingService.processScheduledRenewals();
            log.info("Completed automated daily subscription renewal job successfully: {}", summary);
        } catch (Exception e) {
            log.error("Error executing automated daily subscription renewal job", e);
        }
    }
}
