package com.hyrrapp.modules.billing.service;

import com.hyrrapp.modules.billing.scheduler.BillingDistributedJobCoordinator;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.util.Map;

@Slf4j
@Component
@RequiredArgsConstructor
public class BillingNotificationScheduler {

    private final BillingNotificationService billingNotificationService;
    private final BillingDistributedJobCoordinator jobCoordinator;

    /**
     * Executes every 15 minutes to retry failed/scheduled billing notifications.
     * Coordinated across instances via BillingDistributedJobCoordinator.
     */
    @Scheduled(cron = "0 */15 * * * ?")
    public void processScheduledNotificationRetries() {
        jobCoordinator.executeWithLock("billing-notification-retries", 300, () -> {
            log.info("Executing scheduled retry job for billing notifications under distributed coordination...");
            try {
                Map<String, Object> result = billingNotificationService.processScheduledRetries();
                log.info("Billing notification retry job complete. Attempted: {}, Succeeded: {}, Failed: {}",
                        result.get("attempted"), result.get("succeeded"), result.get("failed"));
            } catch (Exception e) {
                log.error("Error during scheduled billing notification retry job execution: {}", e.getMessage(), e);
                throw e;
            }
        });
    }
}
