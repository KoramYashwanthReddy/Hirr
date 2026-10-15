package com.hyrrapp.modules.company.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Slf4j
@Component
@RequiredArgsConstructor
public class VerificationSlaScheduler {

    private final VerificationSlaService slaService;

    @Scheduled(fixedDelayString = "${hirr.verification.sla.scheduler-rate-ms:60000}")
    public void monitorVerificationSlaDeadlines() {
        try {
            int processed = slaService.evaluateSlaForActiveCases();
            if (processed > 0) {
                log.info("Verification SLA Scheduler evaluated {} cases requiring reminder or escalation action.", processed);
            }
        } catch (Exception e) {
            log.error("Error executing Verification SLA Scheduler: {}", e.getMessage(), e);
        }
    }
}
