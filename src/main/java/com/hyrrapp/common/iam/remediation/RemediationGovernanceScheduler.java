package com.hyrrapp.common.iam.remediation;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.Instant;

/**
 * Lock-coordinated scheduler for Module 50 exception expiration and overdue remediation escalation.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class RemediationGovernanceScheduler {
    private final RemediationGovernanceService remediationService;

    @Scheduled(fixedDelayString = "${hyrrapp.iam.remediation.poll-ms:60000}")
    public void processExpirationsAndEscalations() {
        int processed = remediationService.processScheduledExpirationsAndEscalations(Instant.now());
        if (processed > 0) {
            log.info("Module 50 scheduler processed {} exception expirations / overdue case escalations", processed);
        }
    }
}
