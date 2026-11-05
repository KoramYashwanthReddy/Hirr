package com.hyrrapp.modules.billing.reconciliation;

import com.hyrrapp.modules.billing.scheduler.BillingDistributedJobCoordinator;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Slf4j
@Component
@RequiredArgsConstructor
public class ReconciliationScheduler {

    private final ReconciliationOrchestrationService orchestrationService;

    @Autowired(required = false)
    private BillingDistributedJobCoordinator jobCoordinator;

    public void setJobCoordinator(BillingDistributedJobCoordinator jobCoordinator) {
        this.jobCoordinator = jobCoordinator;
    }

    /**
     * Executes automated periodic reconciliation sweep every 30 minutes.
     * Initial delay of 90 seconds to allow container initialization.
     * Protected by BillingDistributedJobCoordinator to avoid duplicate multi-pod execution.
     */
    @Scheduled(initialDelay = 90000, fixedRate = 1800000)
    public void executeScheduledSweep() {
        if (jobCoordinator != null) {
            jobCoordinator.executeWithLock("billing-reconciliation-sweep", 600, this::runSweepInternal);
        } else {
            runSweepInternal();
        }
    }

    private void runSweepInternal() {
        log.info("Starting scheduled subscription & billing reconciliation sweep...");
        try {
            ReconciliationRunRequestDto request = ReconciliationRunRequestDto.builder()
                    .runType(ReconciliationRunType.SCHEDULED)
                    .scope(ReconciliationScope.GLOBAL)
                    .dryRun(false)
                    .triggeredBy("SCHEDULED_RECONCILIATION_WORKER")
                    .build();

            ReconciliationRunResponseDto response = orchestrationService.startReconciliationRun(request, "SCHEDULED_RECONCILIATION_WORKER");
            log.info("Scheduled reconciliation sweep completed. RunRef: {}, Scanned: {}, Discrepancies: {}, Repaired: {}",
                    response.getRunRef(), response.getItemsScanned(), response.getDiscrepanciesDetected(), response.getDiscrepanciesRepaired());
        } catch (Exception ex) {
            log.error("Scheduled reconciliation sweep encountered error: {}", ex.getMessage(), ex);
        }
    }
}
