package com.hyrrapp.modules.billing.exception.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
@Slf4j
public class SubscriptionExceptionSchedulerService {

    private final SubscriptionExceptionLifecycleService lifecycleService;

    /**
     * Hourly scheduler to auto-activate scheduled exceptions and expire elapsed exceptions.
     */
    @Scheduled(cron = "0 0 * * * *")
    public void runHourlyExceptionLifecycleSync() {
        log.info("Starting automated subscription exception lifecycle sync...");
        try {
            lifecycleService.processScheduledActivations();
        } catch (Exception e) {
            log.error("Error processing scheduled exception activations: {}", e.getMessage(), e);
        }

        try {
            lifecycleService.processExpirations();
        } catch (Exception e) {
            log.error("Error processing subscription exception expirations: {}", e.getMessage(), e);
        }
        log.info("Automated subscription exception lifecycle sync completed.");
    }
}
