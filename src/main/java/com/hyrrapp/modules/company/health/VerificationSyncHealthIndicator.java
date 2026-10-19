package com.hyrrapp.modules.company.health;

import com.hyrrapp.modules.company.repository.CompanyVerificationSyncEventRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.health.contributor.Health;
import org.springframework.boot.health.contributor.HealthIndicator;
import org.springframework.stereotype.Component;

/**
 * Health indicator for Company Verification Status Synchronization and Event Processing (Module 29).
 */
@Slf4j
@Component("verificationStatusSync")
@RequiredArgsConstructor
public class VerificationSyncHealthIndicator implements HealthIndicator {

    private final CompanyVerificationSyncEventRepository syncEventRepository;

    @Override
    public Health health() {
        try {
            long totalEvents = syncEventRepository.count();

            return Health.up()
                    .withDetail("syncLedgerRecords", totalEvents)
                    .withDetail("syncEngine", "OPERATIONAL")
                    .build();
        } catch (Exception ex) {
            log.error("Verification status sync health check failed: {}", ex.getMessage());
            return Health.down(ex)
                    .withDetail("error", "Database check failed for status sync events")
                    .build();
        }
    }
}
