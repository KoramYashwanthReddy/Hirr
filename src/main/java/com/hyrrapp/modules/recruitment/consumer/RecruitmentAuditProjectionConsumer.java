package com.hyrrapp.modules.recruitment.consumer;

import com.hyrrapp.common.event.EventEnvelope;
import com.hyrrapp.modules.automation.enums.EventType;
import com.hyrrapp.modules.recruitment.governance.enums.AuditActorType;
import com.hyrrapp.modules.recruitment.governance.enums.AuditDataClassification;
import com.hyrrapp.modules.recruitment.governance.service.RecruitmentAuditLogService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Consumer that maintains an auditable timeline projection of all recruitment lifecycle events (Module 30 & Module 33).
 *
 * Consumer Name: hyrrapp-recruitment.audit-projection
 *
 * Responsibilities:
 * - Subscribed to all canonical recruitment domain events.
 * - Idempotently records an audit trail entry for cross-module governance and compliance.
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class RecruitmentAuditProjectionConsumer implements RecruitmentEventConsumer {

    public static final String CONSUMER_NAME = "hyrrapp-recruitment.audit-projection";

    // In-memory projection store for fast auditing / query verification
    private final Map<String, String> auditLog = new ConcurrentHashMap<>();

    @Autowired(required = false)
    private RecruitmentAuditLogService auditLogService;

    @Override
    public String getConsumerName() {
        return CONSUMER_NAME;
    }

    @Override
    public boolean supports(EventType eventType) {
        if (eventType == null) return false;
        String name = eventType.name();
        return name.startsWith("HIRING_DECISION_")
                || name.startsWith("JOB_OFFER_")
                || name.startsWith("PRE_HIRE_")
                || name.startsWith("FINAL_HIRING_")
                || name.startsWith("RECRUITMENT_COMMUNICATION_")
                || eventType == EventType.APPLICATION_STATUS_CHANGED
                || eventType == EventType.INTERVIEW_COMPLETED;
    }

    @Override
    public void processEvent(EventEnvelope<Map<String, Object>> envelope) {
        if (envelope == null) return;

        String key = envelope.getEventId();
        String summary = String.format("Type=%s|Tenant=%s|Aggregate=%s:%s|Time=%s",
                envelope.getEventType(),
                envelope.getTenantId(),
                envelope.getAggregateType(),
                envelope.getAggregateId(),
                envelope.getOccurredAt());

        auditLog.put(key, summary);
        log.info("RecruitmentAuditProjection: recorded audit projection for event [{}] -> {}", key, summary);

        if (auditLogService != null) {
            try {
                Long tenantId = envelope.getTenantId() != null ? envelope.getTenantId() : 0L;
                Long aggregateId = 0L;
                try {
                    if (envelope.getAggregateId() != null) {
                        aggregateId = Long.parseLong(envelope.getAggregateId());
                    }
                } catch (NumberFormatException ignored) {}

                auditLogService.logEvent(
                        tenantId,
                        envelope.getEventType() != null ? envelope.getEventType() : "UNKNOWN_EVENT",
                        AuditActorType.SYSTEM,
                        null,
                        "event-consumer@hyrrapp.internal",
                        envelope.getAggregateType() != null ? envelope.getAggregateType() : "RECRUITMENT_EVENT",
                        aggregateId,
                        "CONSUME_EVENT",
                        "SUCCESS",
                        AuditDataClassification.INTERNAL,
                        "Recruitment event consumed into audit projection: " + key,
                        envelope.getPayload(),
                        envelope.getCorrelationId() != null ? envelope.getCorrelationId() : key
                );
            } catch (Exception e) {
                log.warn("Failed to persist audit log entry for event [{}]: {}", key, e.getMessage());
            }
        }
    }

    public boolean hasRecordedEvent(String eventId) {
        return auditLog.containsKey(eventId);
    }

    public String getAuditSummary(String eventId) {
        return auditLog.get(eventId);
    }
}

