package com.hyrrapp.modules.billing.idempotency;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Background recovery engine for distributed billing operations.
 * Periodically scans for stale worker leases, crashed processing instances,
 * and operations awaiting external outcomes that exceed lease boundaries.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class DistributedOperationRecoveryScheduler {

    private final IdempotencyService idempotencyService;

    @Scheduled(fixedDelayString = "${billing.idempotency.recovery.interval-ms:60000}", initialDelay = 30000)
    public void scanAndRecoverStaleOperations() {
        try {
            int recovered = idempotencyService.recoverStaleOperations();
            if (recovered > 0) {
                log.info("DistributedOperationRecoveryScheduler: successfully recovered {} stale operations.", recovered);
            }
        } catch (Exception ex) {
            log.error("Error during distributed operation recovery scan: {}", ex.getMessage(), ex);
        }
    }
}
