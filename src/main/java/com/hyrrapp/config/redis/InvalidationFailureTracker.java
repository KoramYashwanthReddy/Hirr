package com.hyrrapp.config.redis;

import lombok.Builder;
import lombok.Getter;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.ConcurrentLinkedDeque;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Enterprise Invalidation Failure Tracker (Module 14).
 * Records failed Redis cache invalidation attempts in a bounded, thread-safe memory ring
 * so that operators and reconciliation tasks can observe and remediate cache divergence
 * without failing committed database transactions.
 */
@Slf4j
@Component
public class InvalidationFailureTracker {

    private static final int MAX_RECORDED_FAILURES = 200;

    private final ConcurrentLinkedDeque<FailureRecord> failureLog = new ConcurrentLinkedDeque<>();
    private final AtomicLong totalFailureCount = new AtomicLong(0);

    @Getter
    @Builder
    public static class FailureRecord {
        private final String context;
        private final String errorMessage;
        private final Instant timestamp;
    }

    public void recordFailure(String context, String errorMessage) {
        totalFailureCount.incrementAndGet();
        FailureRecord record = FailureRecord.builder()
                .context(context != null ? context : "unknown")
                .errorMessage(errorMessage != null ? errorMessage : "unknown error")
                .timestamp(Instant.now())
                .build();

        failureLog.addFirst(record);
        while (failureLog.size() > MAX_RECORDED_FAILURES) {
            failureLog.pollLast();
        }

        log.warn("Recorded cache invalidation failure for context [{}]: {}", context, errorMessage);
    }

    public List<FailureRecord> getRecentFailures() {
        return Collections.unmodifiableList(new ArrayList<>(failureLog));
    }

    public long getTotalFailureCount() {
        return totalFailureCount.get();
    }

    public void clear() {
        failureLog.clear();
        totalFailureCount.set(0);
    }
}
