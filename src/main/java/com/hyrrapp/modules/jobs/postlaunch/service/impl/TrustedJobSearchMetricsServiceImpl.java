package com.hyrrapp.modules.jobs.postlaunch.service.impl;

import com.hyrrapp.modules.application.repository.JobApplicationRepository;
import com.hyrrapp.modules.company.repository.CompanyVerificationRepository;
import com.hyrrapp.modules.jobs.postlaunch.dto.PostLaunchMetricsSummaryDto;
import com.hyrrapp.modules.jobs.postlaunch.enums.JourneyStage;
import com.hyrrapp.modules.jobs.postlaunch.service.TrustedJobSearchMetricsService;
import com.hyrrapp.modules.superadmin.repository.JobPostingRepository;
import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.atomic.AtomicLong;

@Slf4j
@Service
public class TrustedJobSearchMetricsServiceImpl implements TrustedJobSearchMetricsService {

    private final MeterRegistry meterRegistry;
    private final JobPostingRepository jobPostingRepository;
    private final JobApplicationRepository applicationRepository;
    private final CompanyVerificationRepository companyVerificationRepository;

    // In-memory thread-safe event counters
    private final AtomicLong totalSearches = new AtomicLong(0);
    private final AtomicLong successfulSearches = new AtomicLong(0);
    private final AtomicLong failedSearches = new AtomicLong(0);
    private final AtomicLong emptyResultSearches = new AtomicLong(0);

    private final AtomicLong totalDetailRequests = new AtomicLong(0);
    private final AtomicLong successfulDetailRequests = new AtomicLong(0);
    private final AtomicLong missingDetailRequests = new AtomicLong(0);
    private final AtomicLong failedDetailRequests = new AtomicLong(0);

    private final AtomicLong totalMatchEvaluations = new AtomicLong(0);
    private final AtomicLong successfulMatchEvaluations = new AtomicLong(0);
    private final AtomicLong failedMatchEvaluations = new AtomicLong(0);
    private final AtomicLong matchScoreSum = new AtomicLong(0);

    private final AtomicLong submissionAttempts = new AtomicLong(0);
    private final AtomicLong successfulSubmissions = new AtomicLong(0);
    private final AtomicLong validationFailures = new AtomicLong(0);
    private final AtomicLong duplicatePrevented = new AtomicLong(0);
    private final AtomicLong timelineRetrievals = new AtomicLong(0);

    private final Map<String, AtomicLong> filterUsageMap = new ConcurrentHashMap<>();
    private final Map<JourneyStage, AtomicLong> journeyFunnelMap = new ConcurrentHashMap<>();
    private final Map<String, AtomicLong> matchTiersMap = new ConcurrentHashMap<>();

    // Bounded queues for latency percentiles (max 1000 items)
    private final Queue<Long> searchLatencies = new ConcurrentLinkedQueue<>();
    private final Queue<Long> detailLatencies = new ConcurrentLinkedQueue<>();

    public TrustedJobSearchMetricsServiceImpl(
            @Autowired(required = false) MeterRegistry meterRegistry,
            @Autowired(required = false) JobPostingRepository jobPostingRepository,
            @Autowired(required = false) JobApplicationRepository applicationRepository,
            @Autowired(required = false) CompanyVerificationRepository companyVerificationRepository) {
        this.meterRegistry = meterRegistry != null ? meterRegistry : new SimpleMeterRegistry();
        this.jobPostingRepository = jobPostingRepository;
        this.applicationRepository = applicationRepository;
        this.companyVerificationRepository = companyVerificationRepository;

        for (JourneyStage stage : JourneyStage.values()) {
            journeyFunnelMap.put(stage, new AtomicLong(0));
        }
        matchTiersMap.put("STRONG_MATCH", new AtomicLong(0));
        matchTiersMap.put("GOOD_MATCH", new AtomicLong(0));
        matchTiersMap.put("MODERATE_MATCH", new AtomicLong(0));
        matchTiersMap.put("LOW_MATCH", new AtomicLong(0));
    }

    @Override
    public void recordSearch(boolean success, int resultCount, long latencyMs, Map<String, Boolean> filtersUsed) {
        totalSearches.incrementAndGet();
        recordJourneyStage(JourneyStage.SEARCH_INITIATED);

        if (success) {
            successfulSearches.incrementAndGet();
            recordJourneyStage(JourneyStage.SEARCH_RESULTS_VIEWED);
            if (resultCount == 0) {
                emptyResultSearches.incrementAndGet();
            }
        } else {
            failedSearches.incrementAndGet();
        }

        if (filtersUsed != null) {
            filtersUsed.forEach((filter, used) -> {
                if (Boolean.TRUE.equals(used)) {
                    filterUsageMap.computeIfAbsent(filter, k -> new AtomicLong(0)).incrementAndGet();
                }
            });
        }

        appendLatency(searchLatencies, latencyMs);

        try {
            Counter.builder("hyrrapp.search.requests.total")
                    .tag("outcome", success ? (resultCount == 0 ? "EMPTY" : "SUCCESS") : "FAILURE")
                    .register(meterRegistry)
                    .increment();
        } catch (Exception ex) {
            log.trace("Metric register skipped: {}", ex.getMessage());
        }
    }

    @Override
    public void recordJobDetail(boolean success, boolean missing, long latencyMs) {
        totalDetailRequests.incrementAndGet();
        recordJourneyStage(JourneyStage.JOB_DETAIL_OPENED);

        if (success) {
            successfulDetailRequests.incrementAndGet();
            recordJourneyStage(JourneyStage.TRUST_EVIDENCE_REVIEWED);
        } else if (missing) {
            missingDetailRequests.incrementAndGet();
        } else {
            failedDetailRequests.incrementAndGet();
        }

        appendLatency(detailLatencies, latencyMs);

        try {
            Counter.builder("hyrrapp.jobs.detail.requests.total")
                    .tag("outcome", success ? "SUCCESS" : (missing ? "NOT_FOUND" : "FAILURE"))
                    .register(meterRegistry)
                    .increment();
        } catch (Exception ex) {
            log.trace("Metric register skipped: {}", ex.getMessage());
        }
    }

    @Override
    public void recordMatchEvaluation(boolean success, Integer score, long latencyMs) {
        totalMatchEvaluations.incrementAndGet();
        if (success && score != null) {
            successfulMatchEvaluations.incrementAndGet();
            matchScoreSum.addAndGet(score);

            if (score >= 80) matchTiersMap.get("STRONG_MATCH").incrementAndGet();
            else if (score >= 60) matchTiersMap.get("GOOD_MATCH").incrementAndGet();
            else if (score >= 40) matchTiersMap.get("MODERATE_MATCH").incrementAndGet();
            else matchTiersMap.get("LOW_MATCH").incrementAndGet();
        } else {
            failedMatchEvaluations.incrementAndGet();
        }
    }

    @Override
    public void recordApplicationSubmission(boolean success, boolean isValidationFailed, boolean duplicate) {
        submissionAttempts.incrementAndGet();
        recordJourneyStage(JourneyStage.APPLICATION_STARTED);

        if (success) {
            successfulSubmissions.incrementAndGet();
            recordJourneyStage(JourneyStage.APPLICATION_SUBMITTED);
        } else if (duplicate) {
            duplicatePrevented.incrementAndGet();
        } else if (isValidationFailed) {
            validationFailures.incrementAndGet();
        }
    }

    @Override
    public void recordTimelineRetrieval() {
        timelineRetrievals.incrementAndGet();
        recordJourneyStage(JourneyStage.TIMELINE_VIEWED);
    }

    @Override
    public void recordJourneyStage(JourneyStage stage) {
        if (stage != null) {
            journeyFunnelMap.computeIfAbsent(stage, k -> new AtomicLong(0)).incrementAndGet();
        }
    }

    @Override
    public PostLaunchMetricsSummaryDto getMetricsSummary(String timeWindow) {
        long searches = totalSearches.get();
        long sSucc = successfulSearches.get();
        long sFail = failedSearches.get();
        long sEmpty = emptyResultSearches.get();

        double searchErrRate = searches > 0 ? (double) sFail / searches : 0.0;
        double emptyRate = searches > 0 ? (double) sEmpty / searches : 0.0;

        double[] searchPercentiles = computePercentiles(searchLatencies);
        double[] detailPercentiles = computePercentiles(detailLatencies);

        long dTot = totalDetailRequests.get();
        long dSucc = successfulDetailRequests.get();
        long dMiss = missingDetailRequests.get();
        long dFail = failedDetailRequests.get();

        double sToDConversion = sSucc > 0 ? (double) dSucc / sSucc : 0.0;

        // Authoritative Database Counts
        long verifiedJobs = 0;
        long pendingReviewJobs = 0;
        long unverifiedJobs = 0;
        long rejectedJobs = 0;
        if (companyVerificationRepository != null) {
            try {
                verifiedJobs = companyVerificationRepository.countByStatus(
                        com.hyrrapp.modules.company.entity.VerificationStatus.APPROVED
                );
                pendingReviewJobs = companyVerificationRepository.countByStatus(
                        com.hyrrapp.modules.company.entity.VerificationStatus.UNDER_REVIEW
                );
                rejectedJobs = companyVerificationRepository.countByStatus(
                        com.hyrrapp.modules.company.entity.VerificationStatus.REJECTED
                );
            } catch (Exception ex) {
                log.debug("Could not count company verification states: {}", ex.getMessage());
            }
        }
        if (jobPostingRepository != null) {
            try {
                unverifiedJobs = jobPostingRepository.countByStatus("ACTIVE");
            } catch (Exception ex) {
                log.debug("Could not count active jobs: {}", ex.getMessage());
            }
        }

        // Matching metrics
        long mTot = totalMatchEvaluations.get();
        long mSucc = successfulMatchEvaluations.get();
        long mFail = failedMatchEvaluations.get();
        double avgScore = mSucc > 0 ? (double) matchScoreSum.get() / mSucc : 0.0;

        Map<String, Long> matchDist = new LinkedHashMap<>();
        matchTiersMap.forEach((tier, cnt) -> matchDist.put(tier, cnt.get()));

        // Application metrics
        long subAtt = submissionAttempts.get();
        long subSucc = successfulSubmissions.get();
        long valFail = validationFailures.get();
        long dupPrev = duplicatePrevented.get();
        long timeRet = timelineRetrievals.get();
        double appCompRate = subAtt > 0 ? (double) subSucc / subAtt : 0.0;

        // Funnel map
        Map<JourneyStage, Long> funnel = new LinkedHashMap<>();
        for (JourneyStage stage : JourneyStage.values()) {
            funnel.put(stage, journeyFunnelMap.getOrDefault(stage, new AtomicLong(0)).get());
        }

        // Conversions
        Map<String, Double> conversions = new LinkedHashMap<>();
        long searchResultsViewed = funnel.getOrDefault(JourneyStage.SEARCH_RESULTS_VIEWED, 0L);
        long detailOpened = funnel.getOrDefault(JourneyStage.JOB_DETAIL_OPENED, 0L);
        long appSubmitted = funnel.getOrDefault(JourneyStage.APPLICATION_SUBMITTED, 0L);
        long timelineViewed = funnel.getOrDefault(JourneyStage.TIMELINE_VIEWED, 0L);

        conversions.put("search_to_detail_rate", searchResultsViewed > 0 ? (double) detailOpened / searchResultsViewed : 0.0);
        conversions.put("detail_to_application_rate", detailOpened > 0 ? (double) appSubmitted / detailOpened : 0.0);
        conversions.put("application_to_timeline_rate", appSubmitted > 0 ? (double) timelineViewed / appSubmitted : 0.0);

        // Filter usage snapshot
        Map<String, Long> filters = new LinkedHashMap<>();
        filterUsageMap.forEach((k, v) -> filters.put(k, v.get()));

        // Friction observations
        List<String> frictionNotes = new ArrayList<>();
        if (emptyRate > 0.20) {
            frictionNotes.add("Empty result rate elevated (" + String.format("%.1f", emptyRate * 100) + "%); review keyword synonym coverage.");
        }
        if (valFail > 5) {
            frictionNotes.add("Application form validation failures detected (" + valFail + "); verify form answer completeness prompts.");
        }
        if (searchPercentiles[1] > 200.0) {
            frictionNotes.add("Search p95 latency is above 200ms (" + String.format("%.1f", searchPercentiles[1]) + "ms).");
        }
        if (frictionNotes.isEmpty()) {
            frictionNotes.add("Candidate journey operating smoothly within expected operational bounds.");
        }

        return PostLaunchMetricsSummaryDto.builder()
                .totalSearches(searches)
                .successfulSearches(sSucc)
                .failedSearches(sFail)
                .emptyResultSearches(sEmpty)
                .searchErrorRate(searchErrRate)
                .emptyResultRate(emptyRate)
                .searchLatencyP50Ms(searchPercentiles[0])
                .searchLatencyP95Ms(searchPercentiles[1])
                .searchLatencyP99Ms(searchPercentiles[2])
                .filterUsage(filters)
                .totalDetailRequests(dTot)
                .successfulDetailRequests(dSucc)
                .missingDetailRequests(dMiss)
                .failedDetailRequests(dFail)
                .detailLatencyP50Ms(detailPercentiles[0])
                .detailLatencyP95Ms(detailPercentiles[1])
                .searchToDetailConversionRate(sToDConversion)
                .verifiedJobsCount(verifiedJobs)
                .pendingReviewJobsCount(pendingReviewJobs)
                .unverifiedJobsCount(unverifiedJobs)
                .rejectedJobsCount(rejectedJobs)
                .conflictingSignalsDetected(0)
                .missingEvidenceDetected(0)
                .totalMatchEvaluations(mTot)
                .successfulMatchEvaluations(mSucc)
                .failedMatchEvaluations(mFail)
                .averageMatchScore(avgScore)
                .matchScoreDistribution(matchDist)
                .submissionAttempts(subAtt)
                .successfulSubmissions(subSucc)
                .validationFailures(valFail)
                .duplicatePrevented(dupPrev)
                .timelineRetrievals(timeRet)
                .applicationCompletionRate(appCompRate)
                .funnelCounts(funnel)
                .stageConversions(conversions)
                .repeatedEmptySearchCount(sEmpty)
                .repeatedValidationFailureCount(valFail)
                .frictionObservations(frictionNotes)
                .generatedAt(LocalDateTime.now())
                .environment("POST_LAUNCH")
                .aggregationWindow(timeWindow != null ? timeWindow : "LAST_24_HOURS")
                .simulatedBaseline(false)
                .build();
    }

    @Override
    public void resetTransientMetrics() {
        totalSearches.set(0);
        successfulSearches.set(0);
        failedSearches.set(0);
        emptyResultSearches.set(0);
        totalDetailRequests.set(0);
        successfulDetailRequests.set(0);
        missingDetailRequests.set(0);
        failedDetailRequests.set(0);
        totalMatchEvaluations.set(0);
        successfulMatchEvaluations.set(0);
        failedMatchEvaluations.set(0);
        matchScoreSum.set(0);
        submissionAttempts.set(0);
        successfulSubmissions.set(0);
        validationFailures.set(0);
        duplicatePrevented.set(0);
        timelineRetrievals.set(0);
        searchLatencies.clear();
        detailLatencies.clear();
        filterUsageMap.clear();
        for (JourneyStage stage : JourneyStage.values()) {
            journeyFunnelMap.put(stage, new AtomicLong(0));
        }
        matchTiersMap.values().forEach(cnt -> cnt.set(0));
    }

    private void appendLatency(Queue<Long> queue, long latencyMs) {
        if (queue.size() > 1000) {
            queue.poll();
        }
        queue.offer(latencyMs);
    }

    private double[] computePercentiles(Queue<Long> latencies) {
        if (latencies.isEmpty()) {
            return new double[]{0.0, 0.0, 0.0};
        }
        List<Long> list = new ArrayList<>(latencies);
        Collections.sort(list);
        int n = list.size();
        double p50 = list.get((int) (n * 0.50));
        double p95 = list.get(Math.min(n - 1, (int) (n * 0.95)));
        double p99 = list.get(Math.min(n - 1, (int) (n * 0.99)));
        return new double[]{p50, p95, p99};
    }
}
