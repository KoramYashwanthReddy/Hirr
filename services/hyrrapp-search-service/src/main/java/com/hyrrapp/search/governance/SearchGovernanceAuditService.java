package com.hyrrapp.search.governance;

import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.ConcurrentLinkedDeque;
import java.util.stream.Collectors;

/**
 * Thread-safe audit log service for search platform governance and administrative mutations (Module 41).
 *
 * <p>Preserves an in-memory audit trail of all governance changes, policy adjustments,
 * index provisioning triggers, and reset events. Implements bounded retention to prevent
 * unbounded memory growth while retaining sufficient history for operational audits.
 */
@Slf4j
@Service
public class SearchGovernanceAuditService {

    public static final int MAX_AUDIT_LOG_ENTRIES = 500;

    private final Deque<SearchGovernanceAuditRecord> auditBuffer = new ConcurrentLinkedDeque<>();

    public SearchGovernanceAuditRecord recordSuccess(
            String actor,
            String action,
            String targetResource,
            String previousValue,
            String newValue,
            String details,
            String correlationId) {
        return record(actor, action, targetResource, previousValue, newValue, "SUCCESS", details, correlationId);
    }

    public SearchGovernanceAuditRecord recordRejected(
            String actor,
            String action,
            String targetResource,
            String attemptedValue,
            String reason,
            String correlationId) {
        return record(actor, action, targetResource, null, attemptedValue, "REJECTED", reason, correlationId);
    }

    public SearchGovernanceAuditRecord recordFailure(
            String actor,
            String action,
            String targetResource,
            String attemptedValue,
            String error,
            String correlationId) {
        return record(actor, action, targetResource, null, attemptedValue, "FAILED", error, correlationId);
    }

    public SearchGovernanceAuditRecord record(
            String actor,
            String action,
            String targetResource,
            String previousValue,
            String newValue,
            String status,
            String details,
            String correlationId) {

        String safeActor = (actor != null && !actor.isBlank()) ? actor : "system";
        SearchGovernanceAuditRecord record = SearchGovernanceAuditRecord.builder()
                .auditId(UUID.randomUUID().toString())
                .timestamp(Instant.now())
                .actor(safeActor)
                .action(action)
                .targetResource(targetResource)
                .previousValue(previousValue)
                .newValue(newValue)
                .status(status)
                .details(details)
                .correlationId(correlationId)
                .build();

        auditBuffer.addFirst(record);
        while (auditBuffer.size() > MAX_AUDIT_LOG_ENTRIES) {
            auditBuffer.pollLast();
        }

        log.info("HUSP Governance Audit: [action={}, target={}, actor={}, status={}, details={}, trace={}]",
                action, targetResource, safeActor, status, details, correlationId);

        return record;
    }

    public List<SearchGovernanceAuditRecord> getRecentRecords(Integer limit, String actionFilter, String statusFilter) {
        int max = (limit != null && limit > 0) ? Math.min(limit, MAX_AUDIT_LOG_ENTRIES) : 50;

        return auditBuffer.stream()
                .filter(r -> actionFilter == null || actionFilter.isBlank() || r.getAction().equalsIgnoreCase(actionFilter.trim()))
                .filter(r -> statusFilter == null || statusFilter.isBlank() || r.getStatus().equalsIgnoreCase(statusFilter.trim()))
                .limit(max)
                .collect(Collectors.toList());
    }

    public void clear() {
        auditBuffer.clear();
    }
}

