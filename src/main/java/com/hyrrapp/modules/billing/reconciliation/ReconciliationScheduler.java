package com.hyrrapp.modules.billing.reconciliation;

import com.hyrrapp.modules.billing.scheduler.BillingDistributedJobCoordinator;
import com.hyrrapp.modules.billing.entitlement.EntitlementProvisioningService;
import com.hyrrapp.modules.billing.dto.EntitlementReconciliationReportDto;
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
    private final EntitlementProvisioningService entitlementProvisioningService;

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
            log.error("Scheduled subscription reconciliation encountered error: {}", ex.getMessage(), ex);
        }

        // The general reconciliation rules do not repair every entitlement provisioning failure.
        // Run the idempotent active-subscription sweep under the same distributed job lock so
        // paid access is restored automatically in multi-instance deployments, even if another
        // reconciliation rule fails during this run.
        try {
            EntitlementReconciliationReportDto entitlementReport =
                    entitlementProvisioningService.reconcileAllActiveSubscriptions();
            if (entitlementReport.getSubscriptionsWithDiscrepancies() > 0) {
                log.warn("Scheduled entitlement reconciliation found {} subscriptions with discrepancies across {} active subscriptions; repaired {} entitlement records, {} subscriptions failed and will be retried. Omitted {} detail rows from the report. Details: {}",
                        entitlementReport.getSubscriptionsWithDiscrepancies(),
                        entitlementReport.getTotalSubscriptionsScanned(),
                        entitlementReport.getEntitlementsRepaired(),
                        entitlementReport.getSubscriptionsFailed(),
                        entitlementReport.getDetailsOmitted(),
                        entitlementReport.getDetails());
            } else {
                log.info("Scheduled entitlement reconciliation completed with no entitlement discrepancies across {} active subscriptions.",
                        entitlementReport.getTotalSubscriptionsScanned());
            }
        } catch (Exception ex) {
            log.error("Scheduled entitlement reconciliation encountered error: {}", ex.getMessage(), ex);
        }
    }
}
