package com.hyrrapp.common.iam.certification;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.Instant;

/**
 * Lock-coordinated scheduler for Module 47 overdue certification escalation and fail-closed remediation.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class AccessCertificationScheduler {
    private final AccessCertificationService certificationService;

    @Scheduled(fixedDelayString = "${hyrrapp.iam.certification.poll-ms:60000}")
    public void processOverdueCertifications() {
        int processed = certificationService.processScheduledAndOverdue(Instant.now());
        if (processed > 0) {
            log.info("Processed {} overdue access certification campaigns", processed);
        }
    }
}
