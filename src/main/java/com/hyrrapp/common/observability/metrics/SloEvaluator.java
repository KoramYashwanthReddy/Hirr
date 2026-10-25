package com.hyrrapp.common.observability.metrics;

import lombok.Builder;
import lombok.Value;

import java.time.Duration;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Enterprise Service Level Objective (SLO) & Error Budget Evaluator (Module 24).
 * Implements Google SRE-standard SLI/SLO mathematical formulas and error budget burn rate calculations.
 */
public final class SloEvaluator {

    private SloEvaluator() {
        // utility class
    }

    @Value
    @Builder
    public static class SloDefinition {
        String journeyName;
        String operation;
        double targetAvailabilityPercent; // e.g. 99.9
        Duration p95LatencyThreshold;      // e.g. 300ms
        Duration measurementWindow;       // e.g. 30 days
        boolean isProvisional;           // true if historical baseline not yet certified
    }

    @Value
    @Builder
    public static class SloEvaluationResult {
        String journeyName;
        long totalEvents;
        long goodEvents;
        long badEvents;
        double currentSliPercent;
        double targetSloPercent;
        double remainingErrorBudgetPercent;
        double errorBudgetBurnRate; // 1.0 means consuming at 1x budget speed; >14.4 means burning 30-day budget in 2 days
        boolean inBreach;
        boolean budgetExhausted;
    }

    /**
     * Standard Catalog of HirrApp Critical User Journeys (CUJs) and Candidate SLOs.
     */
    public static Map<String, SloDefinition> getCanonicalSloCatalog() {
        Map<String, SloDefinition> catalog = new LinkedHashMap<>();

        catalog.put("AUTH_LOGIN", SloDefinition.builder()
                .journeyName("User Authentication & Session Validation")
                .operation("POST /api/auth/login")
                .targetAvailabilityPercent(99.9)
                .p95LatencyThreshold(Duration.ofMillis(300))
                .measurementWindow(Duration.ofDays(30))
                .isProvisional(true)
                .build());

        catalog.put("JOB_SEARCH", SloDefinition.builder()
                .journeyName("Job Discovery & Search Query Execution")
                .operation("GET /api/v1/jobs/search")
                .targetAvailabilityPercent(99.5)
                .p95LatencyThreshold(Duration.ofMillis(250))
                .measurementWindow(Duration.ofDays(30))
                .isProvisional(true)
                .build());

        catalog.put("JOB_APPLICATION_SUBMIT", SloDefinition.builder()
                .journeyName("Candidate Job Application Submission")
                .operation("POST /api/applications/submit")
                .targetAvailabilityPercent(99.9)
                .p95LatencyThreshold(Duration.ofMillis(500))
                .measurementWindow(Duration.ofDays(30))
                .isProvisional(true)
                .build());

        catalog.put("OUTBOX_RELAY", SloDefinition.builder()
                .journeyName("Transactional Outbox Event Publication Lag")
                .operation("outbox.relay.sweep")
                .targetAvailabilityPercent(99.9)
                .p95LatencyThreshold(Duration.ofSeconds(10))
                .measurementWindow(Duration.ofDays(30))
                .isProvisional(true)
                .build());

        catalog.put("INBOX_IDEMPOTENCY", SloDefinition.builder()
                .journeyName("Consumer Inbox Idempotency & Effectively-Once Processing")
                .operation("inbox.consumer.execute")
                .targetAvailabilityPercent(99.95)
                .p95LatencyThreshold(Duration.ofSeconds(2))
                .measurementWindow(Duration.ofDays(30))
                .isProvisional(true)
                .build());

        return Collections.unmodifiableMap(catalog);
    }

    /**
     * Evaluates SLI, remaining error budget, and burn rate for an operation.
     *
     * Mathematical Formulas:
     * - SLI (%) = (Good Events / Total Events) * 100.0
     * - Allowable Error Budget Fraction = 1.0 - (Target SLO / 100.0)
     * - Bad Event Fraction = Bad Events / Total Events
     * - Remaining Error Budget (%) = (1.0 - (Bad Event Fraction / Allowable Error Budget Fraction)) * 100.0
     * - Burn Rate = Bad Event Fraction / Allowable Error Budget Fraction
     */
    public static SloEvaluationResult evaluate(String journeyName,
                                              double targetSloPercent,
                                              long goodEvents,
                                              long badEvents) {
        long totalEvents = goodEvents + badEvents;
        if (totalEvents <= 0) {
            return SloEvaluationResult.builder()
                    .journeyName(journeyName)
                    .totalEvents(0)
                    .goodEvents(0)
                    .badEvents(0)
                    .currentSliPercent(100.0)
                    .targetSloPercent(targetSloPercent)
                    .remainingErrorBudgetPercent(100.0)
                    .errorBudgetBurnRate(0.0)
                    .inBreach(false)
                    .budgetExhausted(false)
                    .build();
        }

        double currentSliPercent = ((double) goodEvents / (double) totalEvents) * 100.0;
        double targetFraction = targetSloPercent / 100.0;
        double allowableErrorFraction = 1.0 - targetFraction;

        double badFraction = (double) badEvents / (double) totalEvents;
        double burnRate = allowableErrorFraction > 0 ? (badFraction / allowableErrorFraction) : 0.0;

        // If target is 99.9%, allowable error is 0.1% (0.001)
        // If 5 out of 1000 failed, badFraction = 0.005. Burn rate = 0.005 / 0.001 = 5.0x
        double consumedBudgetFraction = allowableErrorFraction > 0 ? (badFraction / allowableErrorFraction) : 0.0;
        double remainingErrorBudgetPercent = Math.max(0.0, (1.0 - consumedBudgetFraction) * 100.0);

        boolean inBreach = currentSliPercent < targetSloPercent;
        boolean budgetExhausted = remainingErrorBudgetPercent <= 0.0001;

        return SloEvaluationResult.builder()
                .journeyName(journeyName)
                .totalEvents(totalEvents)
                .goodEvents(goodEvents)
                .badEvents(badEvents)
                .currentSliPercent(currentSliPercent)
                .targetSloPercent(targetSloPercent)
                .remainingErrorBudgetPercent(remainingErrorBudgetPercent)
                .errorBudgetBurnRate(burnRate)
                .inBreach(inBreach)
                .budgetExhausted(budgetExhausted)
                .build();
    }
}
