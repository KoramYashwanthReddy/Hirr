package com.hyrrapp.modules.jobs.postlaunch.service.impl;

import com.hyrrapp.modules.jobs.postlaunch.dto.ImprovementSignalDto;
import com.hyrrapp.modules.jobs.postlaunch.dto.PostLaunchMetricsSummaryDto;
import com.hyrrapp.modules.jobs.postlaunch.enums.SignalSeverity;
import com.hyrrapp.modules.jobs.postlaunch.repository.CandidateExperienceFeedbackRepository;
import com.hyrrapp.modules.jobs.postlaunch.service.ImprovementSignalService;
import com.hyrrapp.modules.jobs.postlaunch.service.TrustedJobSearchMetricsService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Slf4j
@Service
@RequiredArgsConstructor
public class ImprovementSignalServiceImpl implements ImprovementSignalService {

    private final TrustedJobSearchMetricsService metricsService;
    private final CandidateExperienceFeedbackRepository feedbackRepository;

    @Override
    public List<ImprovementSignalDto> evaluateSignals() {
        List<ImprovementSignalDto> signals = new ArrayList<>();
        PostLaunchMetricsSummaryDto metrics = metricsService.getMetricsSummary("LAST_24_HOURS");
        LocalDateTime now = LocalDateTime.now();

        // 1. Search failure alert (Provisional threshold: 5%)
        if (metrics.getSearchErrorRate() > 0.05) {
            signals.add(ImprovementSignalDto.builder()
                    .code("SEARCH_FAILURE_ELEVATED")
                    .title("Search Error Rate Elevated")
                    .description("Search failure rate is " + String.format("%.2f%%", metrics.getSearchErrorRate() * 100) + ", exceeding provisional threshold.")
                    .severity(SignalSeverity.WARNING)
                    .metricObserved(String.format("%.2f%%", metrics.getSearchErrorRate() * 100))
                    .threshold("> 5.0%")
                    .measurementWindow("Rolling 24 Hours")
                    .recommendation("Inspect elastic/database connection pools and recent query log syntax errors.")
                    .provisional(true)
                    .detectedAt(now)
                    .build());
        }

        // 2. Empty search concentration alert (Provisional threshold: 25%)
        if (metrics.getEmptyResultRate() > 0.25) {
            signals.add(ImprovementSignalDto.builder()
                    .code("EMPTY_SEARCH_CONCENTRATION")
                    .title("High Empty Result Search Concentration")
                    .description("Empty result searches represent " + String.format("%.2f%%", metrics.getEmptyResultRate() * 100) + " of total discovery queries.")
                    .severity(SignalSeverity.INFO)
                    .metricObserved(String.format("%.2f%%", metrics.getEmptyResultRate() * 100))
                    .threshold("> 25.0%")
                    .measurementWindow("Rolling 24 Hours")
                    .recommendation("Review zero-result recovery dictionary, expand keyword synonym mappings, and tune filter presets.")
                    .provisional(true)
                    .detectedAt(now)
                    .build());
        }

        // 3. Application validation friction (Provisional threshold: > 5 validation failures)
        if (metrics.getValidationFailures() > 5) {
            signals.add(ImprovementSignalDto.builder()
                    .code("APPLICATION_VALIDATION_FRICTION")
                    .title("Candidate Application Form Validation Friction")
                    .description("Observed " + metrics.getValidationFailures() + " candidate application validation failures.")
                    .severity(SignalSeverity.WARNING)
                    .metricObserved(String.valueOf(metrics.getValidationFailures()))
                    .threshold("> 5 occurrences")
                    .measurementWindow("Rolling 24 Hours")
                    .recommendation("Improve candidate form UI field validation prompts, resume requirement hints, and auto-binding.")
                    .provisional(true)
                    .detectedAt(now)
                    .build());
        }

        // 4. Search response latency alert (Provisional threshold: p95 > 200ms)
        if (metrics.getSearchLatencyP95Ms() > 200.0) {
            signals.add(ImprovementSignalDto.builder()
                    .code("SLOW_SEARCH_DEGRADATION")
                    .title("Search p95 Latency Regression")
                    .description("Search p95 latency reached " + String.format("%.1fms", metrics.getSearchLatencyP95Ms()) + ".")
                    .severity(SignalSeverity.WARNING)
                    .metricObserved(String.format("%.1fms", metrics.getSearchLatencyP95Ms()))
                    .threshold("> 200.0ms")
                    .measurementWindow("Rolling 24 Hours")
                    .recommendation("Inspect query execution plans, missing database indexes on job facets, and Redis caching hit rates.")
                    .provisional(true)
                    .detectedAt(now)
                    .build());
        }

        // 5. Negative candidate feedback signal (Provisional threshold: avg < 3.0 or > 3 negative ratings)
        try {
            long negativeCount = feedbackRepository.countNegativeFeedbackSince(now.minusDays(1));
            Double avgRating = feedbackRepository.calculateAverageRatingSince(now.minusDays(1));
            if (negativeCount >= 3 || (avgRating != null && avgRating < 3.0)) {
                signals.add(ImprovementSignalDto.builder()
                        .code("NEGATIVE_FEEDBACK_SPIKE")
                        .title("Negative Candidate Experience Feedback Spike")
                        .description("Observed " + negativeCount + " low ratings with average rating " + (avgRating != null ? String.format("%.2f", avgRating) : "N/A") + ".")
                        .severity(SignalSeverity.WARNING)
                        .metricObserved("Negative Count: " + negativeCount)
                        .threshold(">= 3 negative ratings / avg < 3.0")
                        .measurementWindow("Rolling 24 Hours")
                        .recommendation("Audit candidate feedback review queue for recurring complaints regarding salary transparency or trust claims.")
                        .provisional(true)
                        .detectedAt(now)
                        .build());
            }
        } catch (Exception ex) {
            log.debug("Feedback signal calculation skipped: {}", ex.getMessage());
        }

        // 6. Conflicting trust signal alert
        if (metrics.getConflictingSignalsDetected() > 0) {
            signals.add(ImprovementSignalDto.builder()
                    .code("TRUST_CONFLICT_DETECTED")
                    .title("Conflicting Trust Signals Detected")
                    .description("Detected " + metrics.getConflictingSignalsDetected() + " jobs with divergent verification claims.")
                    .severity(SignalSeverity.CRITICAL)
                    .metricObserved(String.valueOf(metrics.getConflictingSignalsDetected()))
                    .threshold("> 0 occurrences")
                    .measurementWindow("Active Catalog")
                    .recommendation("Triage affected job listings and verify recruiter membership authorization immediately.")
                    .provisional(false)
                    .detectedAt(now)
                    .build());
        }

        return signals;
    }
}

