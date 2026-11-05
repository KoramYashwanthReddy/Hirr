package com.hyrrapp.modules.billing.dunning;

import com.hyrrapp.modules.billing.scheduler.BillingDistributedJobCoordinator;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Background scheduler discovering and processing due payment recovery retries
 * and reclaiming abandoned worker leases.
 * Coordinated across application instances via BillingDistributedJobCoordinator.
 */
@Component
@RequiredArgsConstructor
@Slf4j
@ConditionalOnProperty(name = "billing.dunning.scheduler.enabled", havingValue = "true", matchIfMissing = true)
public class PaymentDunningScheduler {

    private final PaymentRecoveryService recoveryService;
    private final BillingDistributedJobCoordinator jobCoordinator;

    @Scheduled(fixedDelayString = "${billing.dunning.scheduler.interval:60000}", initialDelay = 30000)
    public void processDueRetries() {
        jobCoordinator.executeWithLock("payment-dunning-batch", 60, () -> {
            try {
                int processed = recoveryService.runDunningBatch(25);
                if (processed > 0) {
                    log.info("PaymentDunningScheduler executed {} due recovery retries.", processed);
                }
            } catch (Exception ex) {
                log.error("PaymentDunningScheduler error during batch retry execution: {}", ex.getMessage(), ex);
                throw ex;
            }
        });
    }

    @Scheduled(fixedDelayString = "${billing.dunning.lease-reclaim.interval:300000}", initialDelay = 60000)
    public void reclaimStalledLeases() {
        jobCoordinator.executeWithLock("payment-dunning-lease-reclaim", 120, () -> {
            try {
                int reclaimed = recoveryService.reclaimStalledLeases();
                if (reclaimed > 0) {
                    log.warn("PaymentDunningScheduler reclaimed {} stalled recovery case leases.", reclaimed);
                }
            } catch (Exception ex) {
                log.error("PaymentDunningScheduler error during lease reclamation: {}", ex.getMessage(), ex);
                throw ex;
            }
        });
    }
}
