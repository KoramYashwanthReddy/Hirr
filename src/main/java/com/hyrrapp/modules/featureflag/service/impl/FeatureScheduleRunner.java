package com.hyrrapp.modules.featureflag.service.impl;

import com.hyrrapp.modules.featureflag.service.FeatureScheduleExecutionEngine;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
@Slf4j
public class FeatureScheduleRunner {

    private final FeatureScheduleExecutionEngine executionEngine;

    @Value("${hyrrapp.featureflag.scheduling.enabled:true}")
    private boolean schedulingEnabled;

    @Scheduled(fixedDelayString = "${hyrrapp.featureflag.schedule-poll-interval-ms:15000}")
    public void runScheduleExecutionCycle() {
        if (!schedulingEnabled) {
            return;
        }

        try {
            int executed = executionEngine.processDueSchedules();
            if (executed > 0) {
                log.info("Feature Flag Schedule runner processed {} due schedules", executed);
            }
        } catch (Exception ex) {
            log.error("Error during schedule execution cycle: {}", ex.getMessage(), ex);
        }
    }

    @Scheduled(fixedDelayString = "${hyrrapp.featureflag.schedule-recovery-interval-ms:180000}")
    public void runStaleClaimRecoveryCycle() {
        if (!schedulingEnabled) {
            return;
        }

        try {
            int recovered = executionEngine.recoverStaleExecutingClaims(5);
            if (recovered > 0) {
                log.warn("Feature Flag Schedule runner recovered {} stale executing schedules", recovered);
            }
        } catch (Exception ex) {
            log.error("Error during stale claim recovery cycle: {}", ex.getMessage(), ex);
        }
    }
}
