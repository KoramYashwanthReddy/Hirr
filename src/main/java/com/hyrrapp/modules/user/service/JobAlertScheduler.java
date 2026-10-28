package com.hyrrapp.modules.user.service;

import lombok.Getter;
import lombok.Setter;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Scheduled background processor for Job Alerts (Module 23).
 * Periodically evaluates active job alerts against new matching postings and dispatches deduplicated alerts.
 */
@Slf4j
@Service
public class JobAlertScheduler {

    private final JobAlertService jobAlertService;

    @Getter
    @Setter
    private Clock clock = Clock.systemDefaultZone();

    // Observability metrics
    @Getter private final AtomicLong evaluationsCount = new AtomicLong(0);
    @Getter private final AtomicLong schedulerErrorsCount = new AtomicLong(0);

    @Autowired
    public JobAlertScheduler(JobAlertService jobAlertService) {
        this.jobAlertService = jobAlertService;
    }

    /**
     * Periodically runs batch evaluation of active job alerts.
     */
    @Scheduled(fixedDelayString = "${hyrrapp.jobs.alerts.evaluation-interval-ms:300000}")
    public int pollAndEvaluateAlerts() {
        try {
            int evaluated = jobAlertService.evaluateAllActiveAlerts();
            if (evaluated > 0) {
                evaluationsCount.addAndGet(evaluated);
                log.info("JobAlertScheduler evaluated {} active alerts", evaluated);
            }
            return evaluated;
        } catch (Exception e) {
            schedulerErrorsCount.incrementAndGet();
            log.error("JobAlertScheduler error evaluating active alerts: {}", e.getMessage(), e);
            return 0;
        }
    }
}
