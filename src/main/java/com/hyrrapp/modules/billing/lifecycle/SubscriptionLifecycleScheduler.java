package com.hyrrapp.modules.billing.lifecycle;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.util.Map;

@Slf4j
@Component
@RequiredArgsConstructor
@ConditionalOnProperty(name = "billing.lifecycle.scheduler.enabled", havingValue = "true", matchIfMissing = true)
public class SubscriptionLifecycleScheduler {

    private final SubscriptionLifecycleManager lifecycleManager;

    @Scheduled(fixedDelayString = "${billing.lifecycle.scheduler.interval:60000}", initialDelay = 45000)
    public void runLifecycleSweep() {
        try {
            Map<String, Object> summary = lifecycleManager.executeLifecycleSweep();
            int total = (int) summary.getOrDefault("totalProcessed", 0);
            if (total > 0) {
                log.info("Subscription lifecycle background sweep processed: {}", summary);
            }
        } catch (Exception e) {
            log.error("Unhandled error in subscription lifecycle background sweep: {}", e.getMessage(), e);
        }
    }
}
