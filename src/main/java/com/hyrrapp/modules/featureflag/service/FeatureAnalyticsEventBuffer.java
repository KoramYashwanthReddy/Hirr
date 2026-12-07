package com.hyrrapp.modules.featureflag.service;

import com.hyrrapp.modules.featureflag.dto.EvaluationOutcome;
import com.hyrrapp.modules.featureflag.entity.FeatureEvaluationDailyAggregate;
import com.hyrrapp.modules.featureflag.entity.FeatureEvaluationEvent;
import com.hyrrapp.modules.featureflag.repository.FeatureEvaluationDailyAggregateRepository;
import com.hyrrapp.modules.featureflag.repository.FeatureEvaluationEventRepository;
import jakarta.annotation.PreDestroy;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.*;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.BlockingQueue;

@Slf4j
@Component
@RequiredArgsConstructor
public class FeatureAnalyticsEventBuffer {

    public static final int BUFFER_CAPACITY = 10_000;
    private static final int BATCH_SIZE = 500;

    private final java.util.concurrent.atomic.AtomicBoolean isShuttingDown = new java.util.concurrent.atomic.AtomicBoolean(false);
    private final BlockingQueue<FeatureEvaluationEvent> queue = new ArrayBlockingQueue<>(BUFFER_CAPACITY);
    private final FeatureEvaluationEventRepository eventRepository;
    private final FeatureEvaluationDailyAggregateRepository aggregateRepository;
    private final FeatureEvaluationMetrics metrics;

    private volatile Instant lastFlushTimestamp = Instant.now();

    public boolean enqueue(FeatureEvaluationEvent event) {
        if (event == null || isShuttingDown.get()) return false;

        boolean added = queue.offer(event);
        if (!added) {
            metrics.recordQueueDrop();
            log.warn("Feature evaluation analytics buffer queue is full (size={}). Event for '{}' dropped.",
                    BUFFER_CAPACITY, event.getFeatureKey());
        }
        return added;
    }

    @Scheduled(fixedDelayString = "${hyrrapp.featureflag.analytics-flush-ms:15000}")
    public void scheduledFlush() {
        if (queue.isEmpty()) return;
        flushBatch();
    }

    @PreDestroy
    public void onShutdown() {
        isShuttingDown.set(true);
        log.info("Flushing remaining feature evaluation analytics events on shutdown (remaining={})...", queue.size());
        int maxIterations = 50;
        int previousSize = -1;
        while (!queue.isEmpty() && maxIterations-- > 0) {
            int currentSize = queue.size();
            flushBatch();
            if (queue.size() >= currentSize && currentSize == previousSize) {
                try {
                    Thread.sleep(10);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    break;
                }
            }
            previousSize = currentSize;
        }
        if (!queue.isEmpty()) {
            log.warn("Shutdown flush completed with {} events discarded to prevent process hang", queue.size());
            queue.clear();
        }
    }

    public synchronized void flushSync() {
        int maxIterations = 50;
        while (!queue.isEmpty() && maxIterations-- > 0) {
            flushBatch();
        }
    }

    public int getQueueSize() {
        return queue.size();
    }

    public int getBufferCapacity() {
        return BUFFER_CAPACITY;
    }

    public Instant getLastFlushTimestamp() {
        return lastFlushTimestamp;
    }

    @Transactional
    public synchronized void flushBatch() {
        List<FeatureEvaluationEvent> batch = new ArrayList<>(BATCH_SIZE);
        queue.drainTo(batch, BATCH_SIZE);

        if (batch.isEmpty()) {
            return;
        }

        try {
            eventRepository.saveAll(batch);
            updateDailyAggregates(batch);
            lastFlushTimestamp = Instant.now();
            log.trace("Flushed {} feature evaluation events to durable storage", batch.size());
        } catch (Exception ex) {
            log.error("Failed to persist feature evaluation analytics batch: {}", ex.getMessage(), ex);
            // Re-enqueue or discard to protect application flow
        }
    }

    private void updateDailyAggregates(List<FeatureEvaluationEvent> events) {
        // Group batch by (bucketDate, featureKey, environmentKey, companyId)
        record AggregateKey(LocalDate date, String featureKey, String envKey, Long companyId) {}

        Map<AggregateKey, List<FeatureEvaluationEvent>> groups = new HashMap<>();
        for (FeatureEvaluationEvent e : events) {
            LocalDate date = e.getEvaluatedAt() != null ? e.getEvaluatedAt().atZone(ZoneOffset.UTC).toLocalDate() : LocalDate.now(ZoneOffset.UTC);
            Long compId = e.getCompanyId() != null ? e.getCompanyId() : 0L;
            AggregateKey key = new AggregateKey(date, e.getFeatureKey(), e.getEnvironmentKey(), compId);
            groups.computeIfAbsent(key, k -> new ArrayList<>()).add(e);
        }

        for (Map.Entry<AggregateKey, List<FeatureEvaluationEvent>> entry : groups.entrySet()) {
            AggregateKey k = entry.getKey();
            List<FeatureEvaluationEvent> evList = entry.getValue();

            Optional<FeatureEvaluationDailyAggregate> aggOpt = aggregateRepository
                    .findByBucketDateAndFeatureKeyAndEnvironmentKeyAndCompanyId(k.date, k.featureKey, k.envKey, k.companyId);

            FeatureEvaluationDailyAggregate agg = aggOpt.orElseGet(() -> FeatureEvaluationDailyAggregate.builder()
                    .bucketDate(k.date)
                    .featureKey(k.featureKey)
                    .environmentKey(k.envKey)
                    .companyId(k.companyId)
                    .totalEvaluations(0L)
                    .enabledEvaluations(0L)
                    .disabledEvaluations(0L)
                    .errorEvaluations(0L)
                    .dependencyFailureEvaluations(0L)
                    .totalLatencyMs(0L)
                    .minLatencyMs(Long.MAX_VALUE)
                    .maxLatencyMs(0L)
                    .build());

            long total = agg.getTotalEvaluations();
            long enabled = agg.getEnabledEvaluations();
            long disabled = agg.getDisabledEvaluations();
            long errors = agg.getErrorEvaluations();
            long depFails = agg.getDependencyFailureEvaluations();
            long totalLat = agg.getTotalLatencyMs();
            long minLat = agg.getMinLatencyMs();
            long maxLat = agg.getMaxLatencyMs();

            for (FeatureEvaluationEvent ev : evList) {
                total++;
                if (ev.getOutcome() == EvaluationOutcome.ENABLED) {
                    enabled++;
                } else {
                    disabled++;
                }

                if (ev.getReasonCode() != null) {
                    if (ev.getReasonCode().isError()) {
                        errors++;
                    }
                    if (ev.getReasonCode().isDependencyFailure()) {
                        depFails++;
                    }
                }

                long lat = Math.max(0, ev.getLatencyMs());
                totalLat += lat;
                if (lat < minLat) minLat = lat;
                if (lat > maxLat) maxLat = lat;
            }

            agg.setTotalEvaluations(total);
            agg.setEnabledEvaluations(enabled);
            agg.setDisabledEvaluations(disabled);
            agg.setErrorEvaluations(errors);
            agg.setDependencyFailureEvaluations(depFails);
            agg.setTotalLatencyMs(totalLat);
            agg.setMinLatencyMs(minLat == Long.MAX_VALUE ? 0 : minLat);
            agg.setMaxLatencyMs(maxLat);

            aggregateRepository.save(agg);
        }
    }
}
