package com.hyrrapp.modules.referral.observability.health;

import com.hyrrapp.modules.referral.credits.enums.CreditReconciliationFindingStatus;
import com.hyrrapp.modules.referral.credits.repository.HirrCreditReconciliationFindingRepository;
import com.hyrrapp.modules.referral.outbox.dto.ReferralOutboxMetricsDto;
import com.hyrrapp.modules.referral.outbox.service.ReferralOutboxRecoveryService;
import com.hyrrapp.modules.referral.workers.model.WorkerLeaseMetricsDto;
import com.hyrrapp.modules.referral.workers.service.WorkerLeaseCoordinator;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.health.contributor.Health;
import org.springframework.boot.health.contributor.HealthIndicator;
import org.springframework.stereotype.Component;

import javax.sql.DataSource;
import java.sql.Connection;
import java.util.HashMap;
import java.util.Map;

/**
 * Production Health Indicator for Referral & Hirr Credits Subsystems (Module 99).
 *
 * Integrates directly with Spring Boot Actuator `/actuator/health` to provide
 * liveness, readiness, and dependency health diagnostics for:
 * 1. Referral & Financial Database connectivity and table health
 * 2. Transactional Outbox pending backlog and dead-letter count
 * 3. Background Worker Lease Coordination and stale lease recovery status
 * 4. Cross-System Financial Reconciliation unresolved discrepancy count
 */
@Component("referralFinancialSubsystem")
@Slf4j
public class ReferralFinancialSubsystemHealthIndicator implements HealthIndicator {

    private final ObjectProvider<DataSource> dataSourceProvider;
    private final ObjectProvider<ReferralOutboxRecoveryService> outboxRecoveryServiceProvider;
    private final ObjectProvider<WorkerLeaseCoordinator> workerLeaseCoordinatorProvider;
    private final ObjectProvider<HirrCreditReconciliationFindingRepository> findingRepositoryProvider;

    public ReferralFinancialSubsystemHealthIndicator(
            ObjectProvider<DataSource> dataSourceProvider,
            ObjectProvider<ReferralOutboxRecoveryService> outboxRecoveryServiceProvider,
            ObjectProvider<WorkerLeaseCoordinator> workerLeaseCoordinatorProvider,
            ObjectProvider<HirrCreditReconciliationFindingRepository> findingRepositoryProvider
    ) {
        this.dataSourceProvider = dataSourceProvider;
        this.outboxRecoveryServiceProvider = outboxRecoveryServiceProvider;
        this.workerLeaseCoordinatorProvider = workerLeaseCoordinatorProvider;
        this.findingRepositoryProvider = findingRepositoryProvider;
    }

    @Override
    public Health health() {
        Map<String, Object> details = new HashMap<>();

        // 1. Database Connectivity Assessment
        boolean dbHealthy = checkDatabaseHealth();
        details.put("databaseConnectivity", dbHealthy ? "UP" : "DOWN");

        // 2. Transactional Outbox Health
        long outboxPending = 0;
        long outboxDeadLetter = 0;
        ReferralOutboxRecoveryService outboxService = outboxRecoveryServiceProvider.getIfAvailable();
        if (outboxService != null) {
            try {
                ReferralOutboxMetricsDto outboxMetrics = outboxService.getMetrics();
                if (outboxMetrics != null) {
                    outboxPending = outboxMetrics.getPendingCount();
                    outboxDeadLetter = outboxMetrics.getDeadLetterCount();
                    details.put("outboxPendingCount", outboxPending);
                    details.put("outboxDeadLetterCount", outboxDeadLetter);
                    details.put("outboxOldestPendingAgeSec",
                            outboxMetrics.getOldestUnpublishedAgeSeconds() != null ? outboxMetrics.getOldestUnpublishedAgeSeconds() : 0);
                    details.put("outboxStatus", outboxDeadLetter > 0 ? "DEGRADED" : "OPERATIONAL");
                }
            } catch (Exception ex) {
                log.warn("Health check: failed to query outbox metrics: {}", ex.getMessage());
                details.put("outboxStatus", "QUERY_FAILED");
            }
        } else {
            details.put("outboxStatus", "STANDALONE_OR_MOCKED");
        }

        // 3. Background Worker Lease Coordination Health
        WorkerLeaseCoordinator leaseCoordinator = workerLeaseCoordinatorProvider.getIfAvailable();
        if (leaseCoordinator != null) {
            try {
                WorkerLeaseMetricsDto workerMetrics = leaseCoordinator.getMetrics();
                if (workerMetrics != null) {
                    details.put("workerClaimedLeases", workerMetrics.getClaimedCount());
                    details.put("workerDeadLetterCount", workerMetrics.getDeadLetterCount());
                    details.put("workerRecoveredLeases", workerMetrics.getTotalRecoveredLeases());
                    details.put("workerStatus", workerMetrics.getDeadLetterCount() > 0 ? "DEGRADED" : "OPERATIONAL");
                }
            } catch (Exception ex) {
                log.warn("Health check: failed to query worker lease metrics: {}", ex.getMessage());
                details.put("workerStatus", "QUERY_FAILED");
            }
        } else {
            details.put("workerStatus", "STANDALONE_OR_MOCKED");
        }

        // 4. Cross-System Financial Reconciliation Discrepancy Health
        long openDiscrepancies = 0;
        long reviewRequiredDiscrepancies = 0;
        HirrCreditReconciliationFindingRepository findingRepo = findingRepositoryProvider.getIfAvailable();
        if (findingRepo != null) {
            try {
                openDiscrepancies = findingRepo.countByResolutionStatus(CreditReconciliationFindingStatus.OPEN);
                reviewRequiredDiscrepancies = findingRepo.countByResolutionStatus(CreditReconciliationFindingStatus.MANUAL_REVIEW_REQUIRED);
                details.put("openDiscrepanciesCount", openDiscrepancies);
                details.put("manualReviewRequiredCount", reviewRequiredDiscrepancies);
                details.put("reconciliationStatus", (openDiscrepancies > 0 || reviewRequiredDiscrepancies > 0) ? "ACTION_REQUIRED" : "CLEAN");
            } catch (Exception ex) {
                log.warn("Health check: failed to query reconciliation findings: {}", ex.getMessage());
                details.put("reconciliationStatus", "QUERY_FAILED");
            }
        } else {
            details.put("reconciliationStatus", "STANDALONE_OR_MOCKED");
        }

        // Health state determination
        if (!dbHealthy) {
            return Health.down().withDetails(details).build();
        }

        if (outboxDeadLetter > 0 || (openDiscrepancies + reviewRequiredDiscrepancies) > 20) {
            return Health.status("DEGRADED").withDetails(details).build();
        }

        return Health.up().withDetails(details).build();
    }

    private boolean checkDatabaseHealth() {
        DataSource dataSource = dataSourceProvider.getIfAvailable();
        if (dataSource == null) {
            return true; // Test mock / in-memory environment
        }
        try (Connection conn = dataSource.getConnection()) {
            return conn.isValid(2);
        } catch (Exception ex) {
            log.warn("Database health probe failed for referral subsystem: {}", ex.getMessage());
            return false;
        }
    }
}

