package com.hyrrapp.common.iam.compliance;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.Instant;

/**
 * Lock-coordinated scheduler for Module 49 evidence freshness and compliance control review monitoring.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class ComplianceGovernanceScheduler {
    private final ComplianceGovernanceService complianceService;

    @Scheduled(fixedDelayString = "${hyrrapp.iam.compliance.poll-ms:300000}")
    public void monitorEvidenceFreshness() {
        int expired = complianceService.processScheduledFreshnessAndReviews(Instant.now());
        if (expired > 0) {
            log.info("Module 49 compliance freshness monitor marked {} evidence items OUTDATED", expired);
        }
    }
}
