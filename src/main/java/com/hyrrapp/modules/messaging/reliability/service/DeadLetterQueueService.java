package com.hyrrapp.modules.messaging.reliability.service;

import com.hyrrapp.common.api.PageResponse;
import com.hyrrapp.modules.messaging.reliability.dto.DeadLetterMessageDto;
import com.hyrrapp.modules.messaging.reliability.enums.DeadLetterStatus;
import com.hyrrapp.modules.messaging.reliability.enums.FailureCategory;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

public interface DeadLetterQueueService {

    DeadLetterMessageDto recordDeadLetter(
            String eventId,
            String eventType,
            Integer eventVersion,
            String producer,
            String consumerName,
            String destination,
            FailureCategory failureCategory,
            String failureReason,
            String errorDetails,
            int attemptCount,
            String rawPayload,
            String tenantId,
            String correlationId,
            String traceId
    );

    default DeadLetterMessageDto recordDeadLetter(
            String eventId,
            String eventType,
            String tenantId,
            String correlationId,
            String rawPayload,
            FailureCategory failureCategory,
            String failureReason,
            int attemptCount) {
        return recordDeadLetter(
                eventId,
                eventType,
                1,
                "UNKNOWN",
                "UNKNOWN",
                null,
                failureCategory,
                failureReason,
                null,
                attemptCount,
                rawPayload,
                tenantId,
                correlationId,
                null
        );
    }

    DeadLetterMessageDto getDeadLetterById(String dlqId);

    Page<DeadLetterMessageDto> searchDeadLetters(
            DeadLetterStatus status,
            FailureCategory failureCategory,
            String consumerName,
            String eventType,
            String tenantId,
            Pageable pageable
    );

    default PageResponse<DeadLetterMessageDto> listDeadLetters(
            DeadLetterStatus status,
            FailureCategory failureCategory,
            String eventType,
            Pageable pageable) {
        Page<DeadLetterMessageDto> page = searchDeadLetters(status, failureCategory, null, eventType, null, pageable);
        return PageResponse.of(page);
    }

    DeadLetterMessageDto quarantine(String dlqId, String reason, String actorEmail);

    default DeadLetterMessageDto quarantineMessage(String dlqId, String reason, String actorEmail) {
        return quarantine(dlqId, reason, actorEmail);
    }

    DeadLetterMessageDto discard(String dlqId, String reason, String actorEmail);

    default DeadLetterMessageDto discardMessage(String dlqId, String reason, String actorEmail) {
        return discard(dlqId, reason, actorEmail);
    }

    long countActiveDeadLetters();

    long countQuarantined();
}
