package com.hyrrapp.modules.referral.budget.concurrency;

import com.hyrrapp.modules.referral.budget.dto.ConcurrencyConflictRecord;
import com.hyrrapp.modules.referral.budget.dto.ReferralConcurrencyDiagnosticsDto;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentLinkedDeque;
import java.util.concurrent.atomic.AtomicLong;

@Component
@Slf4j
public class ReferralConcurrencyConflictRegistry {

    private static final int MAX_RECENT_CONFLICTS = 100;

    private final AtomicLong pessimisticLocksAcquired = new AtomicLong(0);
    private final AtomicLong optimisticConflictsDetected = new AtomicLong(0);
    private final AtomicLong optimisticRetriesSucceeded = new AtomicLong(0);
    private final AtomicLong optimisticRetriesExhausted = new AtomicLong(0);
    private final AtomicLong deadlocksSuppressed = new AtomicLong(0);
    private final AtomicLong idempotencyReplays = new AtomicLong(0);
    private final AtomicLong concurrentTransitionsBlocked = new AtomicLong(0);

    private final Map<String, AtomicLong> conflictsByType = new ConcurrentHashMap<>();
    private final ConcurrentLinkedDeque<ConcurrencyConflictRecord> recentConflicts = new ConcurrentLinkedDeque<>();

    public void recordPessimisticLock(String resourceType, String resourceKey) {
        pessimisticLocksAcquired.incrementAndGet();
        log.debug("[Module 49 Concurrency] Acquired pessimistic lock on {} key={}", resourceType, resourceKey);
    }

    public void recordOptimisticConflict(String resourceType, String resourceKey, String description) {
        optimisticConflictsDetected.incrementAndGet();
        recordConflict("OPTIMISTIC_LOCK_CONFLICT", resourceType, resourceKey, description);
    }

    public void recordOptimisticRetrySucceeded(String resourceType, String resourceKey) {
        optimisticRetriesSucceeded.incrementAndGet();
        log.info("[Module 49 Concurrency] Optimistic retry succeeded for {} key={}", resourceType, resourceKey);
    }

    public void recordOptimisticRetryExhausted(String resourceType, String resourceKey, String description) {
        optimisticRetriesExhausted.incrementAndGet();
        recordConflict("OPTIMISTIC_RETRY_EXHAUSTED", resourceType, resourceKey, description);
    }

    public void recordDeadlockSuppressed(String resourceType, String resourceKey, String description) {
        deadlocksSuppressed.incrementAndGet();
        recordConflict("DEADLOCK_SUPPRESSED", resourceType, resourceKey, description);
    }

    public void recordIdempotencyReplay(String resourceKey, String description) {
        idempotencyReplays.incrementAndGet();
        recordConflict("IDEMPOTENCY_REPLAY", "OPERATION_IDENTITY", resourceKey, description);
    }

    public void recordConcurrentTransitionBlocked(String resourceType, String resourceKey, String description) {
        concurrentTransitionsBlocked.incrementAndGet();
        recordConflict("CONCURRENT_TRANSITION_BLOCKED", resourceType, resourceKey, description);
    }

    public ReferralConcurrencyDiagnosticsDto getDiagnostics() {
        Map<String, Long> counts = new ConcurrentHashMap<>();
        conflictsByType.forEach((k, v) -> counts.put(k, v.get()));

        List<ConcurrencyConflictRecord> conflicts = new ArrayList<>(recentConflicts);
        Collections.reverse(conflicts);

        return ReferralConcurrencyDiagnosticsDto.builder()
                .totalPessimisticLocksAcquired(pessimisticLocksAcquired.get())
                .totalOptimisticConflictsDetected(optimisticConflictsDetected.get())
                .totalOptimisticRetriesSucceeded(optimisticRetriesSucceeded.get())
                .totalOptimisticRetriesExhausted(optimisticRetriesExhausted.get())
                .totalDeadlocksSuppressed(deadlocksSuppressed.get())
                .totalIdempotencyReplays(idempotencyReplays.get())
                .totalConcurrentTransitionsBlocked(concurrentTransitionsBlocked.get())
                .conflictsByType(counts)
                .recentConflicts(conflicts)
                .build();
    }

    public void reset() {
        pessimisticLocksAcquired.set(0);
        optimisticConflictsDetected.set(0);
        optimisticRetriesSucceeded.set(0);
        optimisticRetriesExhausted.set(0);
        deadlocksSuppressed.set(0);
        idempotencyReplays.set(0);
        concurrentTransitionsBlocked.set(0);
        conflictsByType.clear();
        recentConflicts.clear();
        log.info("[Module 49 Concurrency] Conflict registry reset.");
    }

    private void recordConflict(String conflictType, String resourceType, String resourceKey, String description) {
        conflictsByType.computeIfAbsent(conflictType, k -> new AtomicLong(0)).incrementAndGet();

        ConcurrencyConflictRecord record = ConcurrencyConflictRecord.builder()
                .conflictType(conflictType)
                .resourceType(resourceType)
                .resourceKey(resourceKey)
                .description(description)
                .occurredAt(LocalDateTime.now())
                .build();

        recentConflicts.addFirst(record);
        while (recentConflicts.size() > MAX_RECENT_CONFLICTS) {
            recentConflicts.pollLast();
        }

        log.warn("[Module 49 Concurrency] Conflict recorded: [{}] on {} key={} - {}",
                conflictType, resourceType, resourceKey, description);
    }
}

