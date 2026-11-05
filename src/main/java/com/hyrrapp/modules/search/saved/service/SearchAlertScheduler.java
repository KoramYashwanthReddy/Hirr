package com.hyrrapp.modules.search.saved.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Scheduled background processor for automated search alerts (Module 72).
 * Periodically identifies due saved search alerts, evaluates search criteria against
 * updated index items, deduplicates previously notified results, and dispatches notifications.
 */
@Slf4j
@Component
@RequiredArgsConstructor
@ConditionalOnProperty(name = "hyrrapp.search.alerts.scheduler-enabled", havingValue = "true", matchIfMissing = true)
public class SearchAlertScheduler {

    private final SavedSearchService savedSearchService;

    @Scheduled(
            fixedDelayString = "${hyrrapp.search.alerts.poll-interval-ms:60000}",
            initialDelayString = "${hyrrapp.search.alerts.initial-delay-ms:30000}"
    )
    public void sweepAndProcessDueAlerts() {
        try {
            int evaluated = savedSearchService.evaluateAllDueAlerts();
            if (evaluated > 0) {
                log.info("[SearchAlertScheduler] Successfully evaluated and processed [{}] due search alerts", evaluated);
            }
        } catch (Exception ex) {
            log.error("[SearchAlertScheduler] Error occurred while sweeping due search alerts: {}", ex.getMessage(), ex);
        }
    }
}

