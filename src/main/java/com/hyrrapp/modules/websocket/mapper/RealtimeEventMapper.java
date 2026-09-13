package com.hyrrapp.modules.websocket.mapper;

import com.hyrrapp.modules.automation.event.DomainEvent;
import com.hyrrapp.modules.automation.enums.EventType;
import com.hyrrapp.modules.websocket.dto.*;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.Map;
import java.util.Optional;

@Component
@Slf4j
public class RealtimeEventMapper {

    public Optional<RealtimeMessage<?>> toRealtimeMessage(DomainEvent event) {
        if (event == null || event.getEventType() == null) {
            return Optional.empty();
        }

        RealtimeEventType realtimeType = mapEventType(event.getEventType());
        if (realtimeType == null) {
            return Optional.empty();
        }

        try {
            Object data = buildData(event.getEventType(), event.getPayload());
            RealtimeMessage<?> message = RealtimeMessage.builder()
                    .eventType(realtimeType)
                    .occurredAt(event.getOccurredAt() != null ? event.getOccurredAt() : LocalDateTime.now())
                    .aggregateType(event.getAggregateType())
                    .aggregateId(event.getAggregateId())
                    .data(data)
                    .build();
            return Optional.of(message);
        } catch (Exception ex) {
            log.warn("Failed to map DomainEvent {} to RealtimeMessage: {}", event.getEventId(), ex.getMessage());
            return Optional.empty();
        }
    }

    private RealtimeEventType mapEventType(EventType eventType) {
        return switch (eventType) {
            case APPLICATION_CREATED -> RealtimeEventType.APPLICATION_CREATED;
            case APPLICATION_STATUS_CHANGED -> RealtimeEventType.APPLICATION_STATUS_CHANGED;
            case INTERVIEW_CREATED -> RealtimeEventType.INTERVIEW_CREATED;
            case INTERVIEW_RESCHEDULED -> RealtimeEventType.INTERVIEW_RESCHEDULED;
            case INTERVIEW_CANCELLED -> RealtimeEventType.INTERVIEW_CANCELLED;
            case INTERVIEW_COMPLETED -> RealtimeEventType.INTERVIEW_COMPLETED;
            case INTERVIEW_NO_SHOW -> RealtimeEventType.INTERVIEW_NO_SHOW;
            case INTERVIEW_REMINDER_DUE -> RealtimeEventType.INTERVIEW_REMINDER_DUE;
            default -> null;
        };
    }

    private Object buildData(EventType eventType, Map<String, Object> payload) {
        return switch (eventType) {
            case APPLICATION_CREATED -> ApplicationCreatedData.builder()
                    .applicationId(toLong(payload.get("applicationId")))
                    .company(toString(payload.get("company")))
                    .jobTitle(toString(payload.get("jobTitle")))
                    .status(toString(payload.get("status")))
                    .build();
            case APPLICATION_STATUS_CHANGED -> ApplicationStatusData.builder()
                    .applicationId(toLong(payload.get("applicationId")))
                    .company(toString(payload.get("company")))
                    .jobTitle(toString(payload.get("jobTitle")))
                    .previousStatus(toString(payload.get("previousStatus")))
                    .newStatus(toString(payload.get("newStatus")))
                    .build();
            case INTERVIEW_CREATED, INTERVIEW_RESCHEDULED, INTERVIEW_CANCELLED,
                    INTERVIEW_COMPLETED, INTERVIEW_NO_SHOW, INTERVIEW_REMINDER_DUE -> InterviewData.builder()
                    .interviewId(toLong(payload.get("interviewId")))
                    .applicationId(toLong(payload.get("applicationId")))
                    .round(toString(payload.get("round")))
                    .interviewType(toString(payload.get("interviewType")))
                    .status(toString(payload.get("status")))
                    .scheduledAt(toLocalDateTime(payload.get("scheduledAt")))
                    .company(toString(payload.get("company")))
                    .jobTitle(toString(payload.get("jobTitle")))
                    .build();
            default -> payload;
        };
    }

    private Long toLong(Object value) {
        if (value == null) return null;
        if (value instanceof Long l) return l;
        if (value instanceof Integer i) return i.longValue();
        if (value instanceof Number n) return n.longValue();
        try { return Long.parseLong(value.toString()); } catch (Exception e) { return null; }
    }

    private String toString(Object value) {
        return value != null ? value.toString() : null;
    }

    private LocalDateTime toLocalDateTime(Object value) {
        if (value == null) return null;
        if (value instanceof LocalDateTime ldt) return ldt;
        try { return LocalDateTime.parse(value.toString()); } catch (Exception e) { return null; }
    }
}
