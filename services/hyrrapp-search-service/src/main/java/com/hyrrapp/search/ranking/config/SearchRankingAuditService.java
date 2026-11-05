package com.hyrrapp.search.ranking.config;

import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.ConcurrentLinkedDeque;

/**
 * Thread-safe audit log service for ranking configuration and feature management mutations (Module 30).
 *
 * <p>Preserves an in-memory audit trail of all configuration mutations, flag toggles, and resets.
 * Implements bounded retention to prevent unbounded memory growth while retaining sufficient history
 * for operational audits and diagnostics.
 */
@Slf4j
@Service
public class SearchRankingAuditService {

    public static final int MAX_AUDIT_LOG_ENTRIES = 200;

    private final Deque<SearchRankingAuditRecord> auditBuffer = new ConcurrentLinkedDeque<>();

    public SearchRankingAuditRecord recordSuccess(
            String actor,
            String action,
            String targetProperty,
            String previousValue,
            String newValue,
            String details) {
        return record(actor, action, targetProperty, previousValue, newValue, "SUCCESS", details);
    }

    public SearchRankingAuditRecord recordRejected(
            String actor,
            String action,
            String targetProperty,
            String attemptedValue,
            String reason) {
        return record(actor, action, targetProperty, null, attemptedValue, "REJECTED", reason);
    }

    public SearchRankingAuditRecord record(
            String actor,
            String action,
            String targetProperty,
            String previousValue,
            String newValue,
            String status,
            String details) {

        String safeActor = (actor != null && !actor.isBlank()) ? actor : "system";
        SearchRankingAuditRecord record = SearchRankingAuditRecord.builder()
                .auditId(UUID.randomUUID().toString())
                .timestamp(Instant.now())
                .actor(safeActor)
                .action(action)
                .targetProperty(targetProperty)
                .previousValue(previousValue)
                .newValue(newValue)
                .status(status)
                .details(details)
                .build();

        auditBuffer.addFirst(record);
        while (auditBuffer.size() > MAX_AUDIT_LOG_ENTRIES) {
            auditBuffer.pollLast();
        }

        log.info("HUSP Ranking Config Audit: [action={}, property={}, actor={}, status={}, details={}]",
                action, targetProperty, safeActor, status, details);

        return record;
    }

    public List<SearchRankingAuditRecord> getRecentRecords() {
        return new ArrayList<>(auditBuffer);
    }

    public void clear() {
        auditBuffer.clear();
    }
}

