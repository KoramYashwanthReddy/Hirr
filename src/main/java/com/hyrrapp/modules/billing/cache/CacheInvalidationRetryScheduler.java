package com.hyrrapp.modules.billing.cache;

import com.hyrrapp.modules.billing.scheduler.BillingDistributedJobCoordinator;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Slf4j
@Component
@RequiredArgsConstructor
public class CacheInvalidationRetryScheduler {

    private final SubscriptionCacheService subscriptionCacheService;

    @Autowired(required = false)
    private BillingDistributedJobCoordinator jobCoordinator;

    @Value("${billing.cache-invalidation.max-retries:12}")
    private int maxRetries = 12;

    @Value("${billing.cache-invalidation.batch-size:100}")
    private int batchSize = 100;

    public void setJobCoordinator(BillingDistributedJobCoordinator jobCoordinator) {
        this.jobCoordinator = jobCoordinator;
    }

    @Scheduled(fixedDelayString = "${billing.cache-invalidation.retry-interval-ms:60000}", initialDelay = 30000)
    public void retryFailedInvalidations() {
        Runnable retry = this::retryInternal;
        if (jobCoordinator != null) {
            jobCoordinator.executeWithLock("billing-cache-invalidation-retry", 120, retry);
        } else {
            retry.run();
        }
    }

    private void retryInternal() {
        try {
            int completed = subscriptionCacheService.retryFailedInvalidations(maxRetries, batchSize);
            if (completed > 0) {
                log.info("Recovered {} failed billing cache invalidations.", completed);
            }
        } catch (Exception ex) {
            log.error("Billing cache invalidation retry sweep failed.", ex);
        }
    }
}
