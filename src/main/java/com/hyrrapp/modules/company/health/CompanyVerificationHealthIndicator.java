package com.hyrrapp.modules.company.health;

import com.hyrrapp.config.RateLimitService;
import com.hyrrapp.modules.company.repository.CompanyVerificationCaseRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.health.contributor.Health;
import org.springframework.boot.health.contributor.HealthIndicator;
import org.springframework.stereotype.Component;

/**
 * Composite health indicator for the overall Company Verification subsystem (Module 29).
 */
@Slf4j
@Component("companyVerification")
@RequiredArgsConstructor
public class CompanyVerificationHealthIndicator implements HealthIndicator {

    private final CompanyVerificationCaseRepository caseRepository;
    private final RateLimitService rateLimitService;

    @Override
    public Health health() {
        try {
            long totalCases = caseRepository.count();
            boolean rateLimitDegraded = rateLimitService.isDegraded();

            Health.Builder builder;
            if (rateLimitDegraded) {
                builder = Health.status("DEGRADED");
            } else {
                builder = Health.up();
            }

            return builder
                    .withDetail("subsystem", "COMPANY_VERIFICATION")
                    .withDetail("totalCasesManaged", totalCases)
                    .withDetail("rateLimitingMode", rateLimitDegraded ? "LOCAL_FALLBACK" : "REDIS_DISTRIBUTED")
                    .withDetail("status", "OPERATIONAL")
                    .build();

        } catch (Exception ex) {
            log.error("Company verification health check failed: {}", ex.getMessage());
            return Health.down(ex)
                    .withDetail("error", "Database repository check failed for verification cases")
                    .build();
        }
    }
}
