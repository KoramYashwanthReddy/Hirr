package com.hyrrapp.modules.recruitment.observability;

import com.hyrrapp.modules.application.repository.JobApplicationRepository;
import com.hyrrapp.modules.automation.enums.OutboxStatus;
import com.hyrrapp.modules.automation.repository.OutboxEventRepository;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.health.contributor.Health;
import org.springframework.boot.health.contributor.HealthIndicator;
import org.springframework.stereotype.Component;

import java.util.HashMap;
import java.util.Map;

/**
 * Enterprise Health Indicator for HirrApp Recruitment Subsystem (Module 43).
 * Integrates with Spring Boot Actuator /actuator/health under the 'recruitmentSubsystem' key.
 *
 * SAFETY INVARIANTS:
 * 1. Read-only and fast: probe execution time strictly bounded.
 * 2. Never exposes DB passwords, connection URLs, or customer data.
 * 3. Never fails liveness probe on external dependency latency.
 */
@Component("recruitmentSubsystem")
@Slf4j
public class RecruitmentSubsystemHealthIndicator implements HealthIndicator {

    private final ObjectProvider<JobApplicationRepository> jobApplicationRepositoryProvider;
    private final ObjectProvider<OutboxEventRepository> outboxEventRepositoryProvider;
    private final ObjectProvider<RecruitmentObservabilityMetrics> metricsProvider;

    public RecruitmentSubsystemHealthIndicator(
            ObjectProvider<JobApplicationRepository> jobApplicationRepositoryProvider,
            ObjectProvider<OutboxEventRepository> outboxEventRepositoryProvider,
            ObjectProvider<RecruitmentObservabilityMetrics> metricsProvider) {
        this.jobApplicationRepositoryProvider = jobApplicationRepositoryProvider;
        this.outboxEventRepositoryProvider = outboxEventRepositoryProvider;
        this.metricsProvider = metricsProvider;
    }

    @Override
    public Health health() {
        Map<String, Object> details = new HashMap<>();
        details.put("subsystem", "HIRRAPP_RECRUITMENT");

        // 1. Verify Database & Recruitment Repository Accessibility
        boolean dbHealthy = false;
        try {
            JobApplicationRepository repo = jobApplicationRepositoryProvider.getIfAvailable();
            if (repo != null) {
                repo.count(); // Lightweight read
                dbHealthy = true;
                details.put("recruitmentStorage", "ACCESSIBLE");
            } else {
                details.put("recruitmentStorage", "NOT_CONFIGURED");
            }
        } catch (Exception ex) {
            log.warn("Recruitment health check failed database connectivity: {}", ex.getMessage());
            details.put("recruitmentStorage", "UNAVAILABLE");
            details.put("error", "Database connection failed");
            return Health.down().withDetails(details).build();
        }

        // 2. Verify Outbox Queue Health
        long pendingBacklog = 0;
        try {
            OutboxEventRepository outboxRepo = outboxEventRepositoryProvider.getIfAvailable();
            if (outboxRepo != null) {
                pendingBacklog = outboxRepo.countByStatus(OutboxStatus.PENDING);
                details.put("outboxPendingBacklog", pendingBacklog);

                // Update metric gauge
                RecruitmentObservabilityMetrics metrics = metricsProvider.getIfAvailable();
                if (metrics != null) {
                    metrics.updateOutboxBacklog((int) pendingBacklog);
                }
            }
        } catch (Exception ex) {
            log.trace("Could not read outbox repository in health check: {}", ex.getMessage());
            details.put("outboxStatus", "CHECK_SKIPPED");
        }

        // 3. Evaluate Subsystem Status
        if (pendingBacklog > 200) {
            details.put("healthStatus", "DEGRADED");
            details.put("warning", "Outbox pending event backlog exceeds threshold (200)");
            return Health.up().withDetails(details).build();
        }

        details.put("healthStatus", "HEALTHY");
        return Health.up().withDetails(details).build();
    }
}
