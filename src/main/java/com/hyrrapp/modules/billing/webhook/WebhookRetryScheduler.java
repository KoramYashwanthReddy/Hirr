package com.hyrrapp.modules.billing.webhook;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Background scheduler polling for eligible retry events and reclaiming stale processing claims.
 */
@Component
@Slf4j
@RequiredArgsConstructor
@ConditionalOnProperty(name = "app.billing.webhook.scheduler-enabled", havingValue = "true", matchIfMissing = true)
public class WebhookRetryScheduler {

    private final WebhookEventProcessingService processingService;

    @Scheduled(fixedDelayString = "${app.billing.webhook.poll-ms:5000}")
    public void pollAndProcessRetries() {
        try {
            int processed = processingService.processEligibleRetries();
            if (processed > 0) {
                log.info("Webhook retry scheduler successfully processed {} pending/stale webhook events", processed);
            }
        } catch (Exception e) {
            log.error("Unhandled error in webhook retry scheduler: {}", e.getMessage(), e);
        }
    }
}
