package com.hyrrapp.modules.featureflag.service.impl;

import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.modules.featureflag.dto.*;
import com.hyrrapp.modules.featureflag.entity.*;
import com.hyrrapp.modules.featureflag.repository.*;
import com.hyrrapp.modules.featureflag.service.FeatureAnalyticsEventBuffer;
import com.hyrrapp.modules.featureflag.service.FeatureAnalyticsService;
import com.hyrrapp.modules.featureflag.service.FeatureEvaluationMetrics;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.*;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class FeatureAnalyticsServiceImpl implements FeatureAnalyticsService {

    private final FeatureEvaluationEventRepository eventRepository;
    private final FeatureEvaluationDailyAggregateRepository aggregateRepository;
    private final FeatureFlagRepository featureFlagRepository;
    private final EnvironmentRepository environmentRepository;
    private final FeatureFlagRolloutRepository rolloutRepository;
    private final FeatureEvaluationMetrics metrics;
    private final FeatureAnalyticsEventBuffer eventBuffer;

    private static final DateTimeFormatter HOURLY_FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:00").withZone(ZoneOffset.UTC);
    private static final DateTimeFormatter DAILY_FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd").withZone(ZoneOffset.UTC);

    @Override
    @Transactional(readOnly = true)
    public FeatureAnalyticsSummaryResponse getSummary(Instant start, Instant end, String environmentKey, Long companyId) {
        TimeRange range = validateTimeRange(start, end);

        // Make sure buffer is flushed so recent evaluations are visible
        eventBuffer.flushBatch();

        String safeEnv = sanitizeFilter(environmentKey);

        long total = eventRepository.countEvaluations(range.start, range.end, safeEnv, companyId);
        long enabled = eventRepository.countByOutcome(range.start, range.end, EvaluationOutcome.ENABLED, safeEnv, companyId);
        long disabled = eventRepository.countByOutcome(range.start, range.end, EvaluationOutcome.DISABLED, safeEnv, companyId);

        Double avgLatObj = eventRepository.getAverageLatency(range.start, range.end, safeEnv, companyId);
        double avgLatency = avgLatObj != null ? round2(avgLatObj) : 0.0;

        // Query events to calculate error counts and percentiles accurately
        List<FeatureEvaluationEvent> sample = eventRepository.findEventsFiltered(
                range.start, range.end, null, safeEnv, companyId, PageRequest.of(0, 5000));

        long errorCount = sample.stream().filter(e -> e.getReasonCode() != null && e.getReasonCode().isError()).count();
        long depFailureCount = sample.stream().filter(e -> e.getReasonCode() != null && e.getReasonCode().isDependencyFailure()).count();

        double enabledPct = total > 0 ? round2(((double) enabled / total) * 100.0) : 0.0;
        double disabledPct = total > 0 ? round2(((double) disabled / total) * 100.0) : 0.0;
        double errorPct = total > 0 ? round2(((double) errorCount / total) * 100.0) : 0.0;

        double p95 = calculateP95(sample.stream().map(FeatureEvaluationEvent::getLatencyMs).toList());

        return FeatureAnalyticsSummaryResponse.builder()
                .totalEvaluations(total)
                .enabledEvaluations(enabled)
                .disabledEvaluations(disabled)
                .errorEvaluations(errorCount)
                .dependencyFailureEvaluations(depFailureCount)
                .enabledPercentage(enabledPct)
                .disabledPercentage(disabledPct)
                .errorPercentage(errorPct)
                .averageLatencyMs(avgLatency)
                .p95LatencyMs(p95)
                .periodStart(range.start)
                .periodEnd(range.end)
                .environmentKey(safeEnv)
                .companyId(companyId)
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public FeatureDetailAnalyticsResponse getFeatureAnalytics(Long featureId, Instant start, Instant end, String environmentKey) {
        FeatureFlag flag = featureFlagRepository.findById(featureId)
                .orElseThrow(() -> new ResourceNotFoundException("Feature flag not found with ID: " + featureId));

        TimeRange range = validateTimeRange(start, end);
        eventBuffer.flushBatch();

        String safeEnv = sanitizeFilter(environmentKey);
        String featureKey = flag.getFlagKey();

        List<FeatureEvaluationEvent> events = eventRepository.findEventsFiltered(
                range.start, range.end, featureKey, safeEnv, null, PageRequest.of(0, 5000));

        long total = events.size();
        long enabled = events.stream().filter(e -> e.getOutcome() == EvaluationOutcome.ENABLED).count();
        long disabled = events.stream().filter(e -> e.getOutcome() == EvaluationOutcome.DISABLED).count();
        long errors = events.stream().filter(e -> e.getReasonCode() != null && e.getReasonCode().isError()).count();
        long depFailures = events.stream().filter(e -> e.getReasonCode() != null && e.getReasonCode().isDependencyFailure()).count();

        double avgLat = total > 0 ? round2(events.stream().mapToLong(FeatureEvaluationEvent::getLatencyMs).average().orElse(0.0)) : 0.0;
        double p95 = calculateP95(events.stream().map(FeatureEvaluationEvent::getLatencyMs).toList());

        double enabledPct = total > 0 ? round2(((double) enabled / total) * 100.0) : 0.0;
        double disabledPct = total > 0 ? round2(((double) disabled / total) * 100.0) : 0.0;
        double errorPct = total > 0 ? round2(((double) errors / total) * 100.0) : 0.0;

        Map<String, Long> reasons = new HashMap<>();
        for (FeatureEvaluationEvent e : events) {
            String code = e.getReasonCode() != null ? e.getReasonCode().name() : "UNKNOWN";
            reasons.put(code, reasons.getOrDefault(code, 0L) + 1L);
        }

        List<EvaluationEventItemDto> recent = events.stream()
                .limit(20)
                .map(this::mapEventToDto)
                .toList();

        return FeatureDetailAnalyticsResponse.builder()
                .featureId(flag.getId())
                .featureKey(flag.getFlagKey())
                .featureName(flag.getName())
                .status(flag.getStatus().name())
                .totalEvaluations(total)
                .enabledEvaluations(enabled)
                .disabledEvaluations(disabled)
                .errorEvaluations(errors)
                .dependencyFailures(depFailures)
                .enabledPercentage(enabledPct)
                .disabledPercentage(disabledPct)
                .errorPercentage(errorPct)
                .averageLatencyMs(avgLat)
                .p95LatencyMs(p95)
                .reasonDistribution(reasons)
                .recentEvents(recent)
                .periodStart(range.start)
                .periodEnd(range.end)
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public List<EvaluationTimeSeriesPointResponse> getTimeSeries(
            Instant start,
            Instant end,
            String granularity,
            String featureKey,
            String environmentKey,
            Long companyId
    ) {
        TimeRange range = validateTimeRange(start, end);
        eventBuffer.flushBatch();

        String safeFeature = sanitizeFilter(featureKey);
        String safeEnv = sanitizeFilter(environmentKey);

        boolean isHourly = "HOURLY".equalsIgnoreCase(granularity) || Duration.between(range.start, range.end).toHours() <= 48;

        List<FeatureEvaluationEvent> events = eventRepository.findEventsFiltered(
                range.start, range.end, safeFeature, safeEnv, companyId, PageRequest.of(0, 10000));

        Map<String, List<FeatureEvaluationEvent>> buckets = new LinkedHashMap<>();

        // Pre-populate time buckets to prevent gaps while never fabricating data
        Instant curr = isHourly ? range.start.truncatedTo(ChronoUnit.HOURS) : range.start.truncatedTo(ChronoUnit.DAYS);
        Instant stop = range.end;

        DateTimeFormatter fmt = isHourly ? HOURLY_FMT : DAILY_FMT;
        ChronoUnit step = isHourly ? ChronoUnit.HOURS : ChronoUnit.DAYS;

        while (!curr.isAfter(stop)) {
            buckets.put(fmt.format(curr), new ArrayList<>());
            curr = curr.plus(1, step);
        }

        for (FeatureEvaluationEvent e : events) {
            if (e.getEvaluatedAt() != null) {
                String label = fmt.format(e.getEvaluatedAt());
                if (buckets.containsKey(label)) {
                    buckets.get(label).add(e);
                }
            }
        }

        List<EvaluationTimeSeriesPointResponse> points = new ArrayList<>();
        for (Map.Entry<String, List<FeatureEvaluationEvent>> entry : buckets.entrySet()) {
            String label = entry.getKey();
            List<FeatureEvaluationEvent> list = entry.getValue();

            long total = list.size();
            long enabled = list.stream().filter(e -> e.getOutcome() == EvaluationOutcome.ENABLED).count();
            long disabled = list.stream().filter(e -> e.getOutcome() == EvaluationOutcome.DISABLED).count();
            long errors = list.stream().filter(e -> e.getReasonCode() != null && e.getReasonCode().isError()).count();
            double avgLat = total > 0 ? round2(list.stream().mapToLong(FeatureEvaluationEvent::getLatencyMs).average().orElse(0.0)) : 0.0;

            Instant pointTime = parseBucketTime(label, isHourly);

            points.add(EvaluationTimeSeriesPointResponse.builder()
                    .timestamp(pointTime)
                    .bucketLabel(label)
                    .totalEvaluations(total)
                    .enabledEvaluations(enabled)
                    .disabledEvaluations(disabled)
                    .errorEvaluations(errors)
                    .averageLatencyMs(avgLat)
                    .build());
        }

        return points;
    }

    @Override
    @Transactional(readOnly = true)
    public List<EnvironmentAnalyticsResponse> getEnvironmentAnalytics(Instant start, Instant end) {
        TimeRange range = validateTimeRange(start, end);
        eventBuffer.flushBatch();

        List<Environment> environments = environmentRepository.findAll();
        List<EnvironmentAnalyticsResponse> responses = new ArrayList<>();

        for (Environment env : environments) {
            long total = eventRepository.countEvaluations(range.start, range.end, env.getKey(), null);
            long enabled = eventRepository.countByOutcome(range.start, range.end, EvaluationOutcome.ENABLED, env.getKey(), null);
            long disabled = eventRepository.countByOutcome(range.start, range.end, EvaluationOutcome.DISABLED, env.getKey(), null);
            Double avgLat = eventRepository.getAverageLatency(range.start, range.end, env.getKey(), null);

            double enabledPct = total > 0 ? round2(((double) enabled / total) * 100.0) : 0.0;

            responses.add(EnvironmentAnalyticsResponse.builder()
                    .environmentKey(env.getKey())
                    .environmentName(env.getName())
                    .status(env.getStatus().name())
                    .totalEvaluations(total)
                    .enabledEvaluations(enabled)
                    .disabledEvaluations(disabled)
                    .errorEvaluations(Math.max(0, total - (enabled + disabled)))
                    .enabledPercentage(enabledPct)
                    .averageLatencyMs(avgLat != null ? round2(avgLat) : 0.0)
                    .build());
        }

        return responses;
    }

    @Override
    @Transactional(readOnly = true)
    public RolloutAnalyticsResponse getRolloutAnalytics(Long rolloutId, Instant start, Instant end) {
        FeatureFlagRollout rollout = rolloutRepository.findById(rolloutId)
                .orElseThrow(() -> new ResourceNotFoundException("Rollout not found with ID: " + rolloutId));

        TimeRange range = validateTimeRange(start, end);
        eventBuffer.flushBatch();

        List<FeatureEvaluationEvent> events = eventRepository.findByRolloutId(rolloutId, range.start, range.end);
        long total = events.size();
        long qualified = events.stream().filter(e -> e.getOutcome() == EvaluationOutcome.ENABLED).count();
        long excluded = events.stream().filter(e -> e.getOutcome() == EvaluationOutcome.DISABLED).count();
        long errors = events.stream().filter(e -> e.getReasonCode() != null && e.getReasonCode().isError()).count();

        double observedPct = total > 0 ? round2(((double) qualified / total) * 100.0) : 0.0;

        return RolloutAnalyticsResponse.builder()
                .rolloutId(rollout.getId())
                .rolloutName(rollout.getName())
                .configuredPercentage(rollout.getRolloutPercentage())
                .rolloutUnit(rollout.getRolloutUnit().name())
                .status(rollout.getStatus().name())
                .totalEvaluations(total)
                .qualifiedEvaluations(qualified)
                .excludedEvaluations(excluded)
                .errorEvaluations(errors)
                .observedQualifiedPercentage(observedPct)
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public DependencyFailureAnalyticsResponse getDependencyAnalytics(Instant start, Instant end, String environmentKey) {
        TimeRange range = validateTimeRange(start, end);
        eventBuffer.flushBatch();

        String safeEnv = sanitizeFilter(environmentKey);
        List<FeatureEvaluationEvent> events = eventRepository.findEventsFiltered(
                range.start, range.end, null, safeEnv, null, PageRequest.of(0, 5000));

        List<FeatureEvaluationEvent> depEvents = events.stream()
                .filter(e -> e.getReasonCode() != null && e.getReasonCode().isDependencyFailure())
                .toList();

        Map<String, Long> reasonMap = new HashMap<>();
        Map<String, List<FeatureEvaluationEvent>> byFeature = new HashMap<>();

        for (FeatureEvaluationEvent e : depEvents) {
            String code = e.getReasonCode().name();
            reasonMap.put(code, reasonMap.getOrDefault(code, 0L) + 1L);
            byFeature.computeIfAbsent(e.getFeatureKey(), k -> new ArrayList<>()).add(e);
        }

        List<DependencyFailureAnalyticsResponse.FailingDependencyItem> frequent = byFeature.entrySet().stream()
                .map(entry -> {
                    String feature = entry.getKey();
                    List<FeatureEvaluationEvent> evs = entry.getValue();
                    String topReason = evs.get(0).getReasonCode().name();
                    return DependencyFailureAnalyticsResponse.FailingDependencyItem.builder()
                            .featureKey(feature)
                            .reasonCode(topReason)
                            .failureCount(evs.size())
                            .sampleReason(evs.get(0).getReason())
                            .build();
                })
                .sorted((a, b) -> Long.compare(b.getFailureCount(), a.getFailureCount()))
                .limit(10)
                .toList();

        return DependencyFailureAnalyticsResponse.builder()
                .totalBlockedEvaluations(depEvents.size())
                .reasonBreakdown(reasonMap)
                .frequentFailures(frequent)
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public EvaluationErrorAnalyticsResponse getErrorAnalytics(Instant start, Instant end, String environmentKey) {
        TimeRange range = validateTimeRange(start, end);
        eventBuffer.flushBatch();

        String safeEnv = sanitizeFilter(environmentKey);
        List<FeatureEvaluationEvent> events = eventRepository.findEventsFiltered(
                range.start, range.end, null, safeEnv, null, PageRequest.of(0, 5000));

        List<FeatureEvaluationEvent> errors = events.stream()
                .filter(e -> e.getReasonCode() != null && e.getReasonCode().isError())
                .toList();

        Map<String, Long> errorReasons = new HashMap<>();
        for (FeatureEvaluationEvent e : errors) {
            String code = e.getReasonCode().name();
            errorReasons.put(code, errorReasons.getOrDefault(code, 0L) + 1L);
        }

        double ratePct = !events.isEmpty() ? round2(((double) errors.size() / events.size()) * 100.0) : 0.0;

        List<EvaluationEventItemDto> recent = errors.stream()
                .limit(20)
                .map(this::mapEventToDto)
                .toList();

        return EvaluationErrorAnalyticsResponse.builder()
                .totalErrors(errors.size())
                .errorRatePercentage(ratePct)
                .errorReasonDistribution(errorReasons)
                .recentErrors(recent)
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public List<EvaluationEventItemDto> getRecentEvents(
            String featureKey,
            String environmentKey,
            String outcome,
            Long companyId,
            int limit
    ) {
        eventBuffer.flushBatch();

        int max = (limit <= 0 || limit > 100) ? 25 : limit;
        Instant start = Instant.now().minus(7, ChronoUnit.DAYS);
        Instant end = Instant.now();

        String safeFeature = sanitizeFilter(featureKey);
        String safeEnv = sanitizeFilter(environmentKey);

        List<FeatureEvaluationEvent> events = eventRepository.findEventsFiltered(
                start, end, safeFeature, safeEnv, companyId, PageRequest.of(0, max));

        if (outcome != null && !outcome.isBlank()) {
            events = events.stream()
                    .filter(e -> e.getOutcome().name().equalsIgnoreCase(outcome.trim()))
                    .toList();
        }

        return events.stream().map(this::mapEventToDto).toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<TopFeatureMetricResponse> getTopFeatures(Instant start, Instant end, String environmentKey, Long companyId, int limit) {
        TimeRange range = validateTimeRange(start, end);
        eventBuffer.flushBatch();

        int max = (limit <= 0 || limit > 50) ? 10 : limit;
        String safeEnv = sanitizeFilter(environmentKey);

        List<Object[]> rows = eventRepository.findTopFeatures(range.start, range.end, safeEnv, companyId, PageRequest.of(0, max));

        List<TopFeatureMetricResponse> list = new ArrayList<>();
        for (Object[] r : rows) {
            String fKey = (String) r[0];
            long total = ((Number) r[1]).longValue();
            long enabled = ((Number) r[2]).longValue();
            long disabled = ((Number) r[3]).longValue();
            double avgLat = r[4] != null ? round2(((Number) r[4]).doubleValue()) : 0.0;
            double enabledPct = total > 0 ? round2(((double) enabled / total) * 100.0) : 0.0;

            String name = featureFlagRepository.findByFlagKey(fKey)
                    .map(FeatureFlag::getName)
                    .orElse(fKey);

            list.add(TopFeatureMetricResponse.builder()
                    .featureKey(fKey)
                    .featureName(name)
                    .totalEvaluations(total)
                    .enabledEvaluations(enabled)
                    .disabledEvaluations(disabled)
                    .enabledPercentage(enabledPct)
                    .averageLatencyMs(avgLat)
                    .build());
        }

        return list;
    }

    @Override
    public EvaluationOperationalHealthResponse getOperationalHealth() {
        int queueSize = eventBuffer.getQueueSize();
        int capacity = eventBuffer.getBufferCapacity();
        long dropped = metrics.getTotalDroppedEvents();
        long totalEvaluations = metrics.getTotalEvaluations();
        long totalErrors = metrics.getTotalErrors();
        double avgLat = round2(metrics.getAverageLatencyMs());
        Instant lastFlush = eventBuffer.getLastFlushTimestamp();

        String status = (dropped > 0 || (queueSize > (capacity * 0.8))) ? "DEGRADED" : "HEALTHY";

        return EvaluationOperationalHealthResponse.builder()
                .status(status)
                .bufferQueueSize(queueSize)
                .bufferQueueCapacity(capacity)
                .droppedEventsCount(dropped)
                .totalEvaluationsRecorded(totalEvaluations)
                .totalErrorsRecorded(totalErrors)
                .averageLatencyMs(avgLat)
                .lastFlushTimestamp(lastFlush)
                .metricsEnabled(metrics.isMeterRegistryAvailable())
                .build();
    }

    @Override
    @Transactional
    public int cleanupOldEvents(int retentionDays) {
        int days = retentionDays > 0 ? retentionDays : 30;
        Instant cutoff = Instant.now().minus(days, ChronoUnit.DAYS);
        int deleted = eventRepository.deleteEventsOlderThan(cutoff);
        log.info("Purged {} raw evaluation analytics events older than {} days (cutoff: {})", deleted, days, cutoff);
        return deleted;
    }

    private EvaluationEventItemDto mapEventToDto(FeatureEvaluationEvent e) {
        return EvaluationEventItemDto.builder()
                .id(e.getId())
                .eventId(e.getEventId())
                .featureKey(e.getFeatureKey())
                .environmentKey(e.getEnvironmentKey())
                .outcome(e.getOutcome() != null ? e.getOutcome().name() : "UNKNOWN")
                .reasonCode(e.getReasonCode() != null ? e.getReasonCode().name() : "UNKNOWN")
                .reason(e.getReason())
                .latencyMs(e.getLatencyMs())
                .companyId(e.getCompanyId())
                .rolloutId(e.getRolloutId())
                .evaluatedAt(e.getEvaluatedAt())
                .build();
    }

    private double calculateP95(List<Long> latencies) {
        if (latencies == null || latencies.isEmpty()) return 0.0;
        List<Long> sorted = new ArrayList<>(latencies);
        Collections.sort(sorted);
        int index = (int) Math.ceil(0.95 * sorted.size()) - 1;
        if (index < 0) index = 0;
        if (index >= sorted.size()) index = sorted.size() - 1;
        return (double) sorted.get(index);
    }

    private double round2(double val) {
        return Math.round(val * 100.0) / 100.0;
    }

    private String sanitizeFilter(String val) {
        if (val == null || val.isBlank() || "ALL".equalsIgnoreCase(val.trim())) return null;
        return val.trim();
    }

    private TimeRange validateTimeRange(Instant start, Instant end) {
        Instant effectiveEnd = (end != null) ? end : Instant.now();
        Instant effectiveStart = (start != null) ? start : effectiveEnd.minus(24, ChronoUnit.HOURS);

        if (effectiveStart.isAfter(effectiveEnd)) {
            throw new BadRequestException("Start time cannot be after end time");
        }

        if (Duration.between(effectiveStart, effectiveEnd).toDays() > 90) {
            throw new BadRequestException("Time range cannot exceed 90 days");
        }

        return new TimeRange(effectiveStart, effectiveEnd);
    }

    private Instant parseBucketTime(String label, boolean isHourly) {
        try {
            if (isHourly) {
                java.time.LocalDateTime ldt = java.time.LocalDateTime.parse(label + ":00", java.time.format.DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss"));
                return ldt.toInstant(ZoneOffset.UTC);
            } else {
                java.time.LocalDate ld = java.time.LocalDate.parse(label, java.time.format.DateTimeFormatter.ISO_LOCAL_DATE);
                return ld.atStartOfDay().toInstant(ZoneOffset.UTC);
            }
        } catch (Exception ex) {
            return Instant.now();
        }
    }

    private record TimeRange(Instant start, Instant end) {}
}
