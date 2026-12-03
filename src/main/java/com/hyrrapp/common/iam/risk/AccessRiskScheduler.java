package com.hyrrapp.common.iam.risk;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.Instant;

/**
 * Lock-coordinated scheduler for Module 48 periodic access-risk detection scans.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class AccessRiskScheduler {
    private final AccessRiskService riskService;

    @Scheduled(fixedDelayString = "${hyrrapp.iam.risk.poll-ms:300000}")
    public void runScheduledRiskScan() {
        int detected = riskService.processScheduledScans(Instant.now());
        if (detected > 0) {
            log.info("Scheduled Module 48 access-risk scan detected {} new findings", detected);
        }
    }
}
