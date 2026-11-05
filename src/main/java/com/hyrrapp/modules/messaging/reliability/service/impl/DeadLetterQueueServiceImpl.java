package com.hyrrapp.modules.messaging.reliability.service.impl;

import com.hyrrapp.common.observability.logging.SensitiveDataRedactor;
import com.hyrrapp.modules.messaging.reliability.dto.DeadLetterMessageDto;
import com.hyrrapp.modules.messaging.reliability.entity.DeadLetterMessageEntity;
import com.hyrrapp.modules.messaging.reliability.enums.DeadLetterStatus;
import com.hyrrapp.modules.messaging.reliability.enums.FailureCategory;
import com.hyrrapp.modules.messaging.reliability.repository.DeadLetterMessageRepository;
import com.hyrrapp.modules.messaging.reliability.service.DeadLetterQueueService;
import com.hyrrapp.modules.superadmin.entity.AuditSeverity;
import com.hyrrapp.modules.superadmin.service.SuperAdminAuditLogService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Optional;
import java.util.UUID;

@Slf4j
@Service
@RequiredArgsConstructor
public class DeadLetterQueueServiceImpl implements DeadLetterQueueService {

    private final DeadLetterMessageRepository dlqRepository;
    private final SuperAdminAuditLogService auditLogService;

    @Override
    @Transactional
    public DeadLetterMessageDto recordDeadLetter(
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
            String traceId) {

        // Check if event already has a DLQ record
        Optional<DeadLetterMessageEntity> existing = dlqRepository.findByEventId(eventId);
        if (existing.isPresent()) {
            DeadLetterMessageEntity entity = existing.get();
            entity.setAttemptCount(entity.getAttemptCount() + 1);
            entity.setFailureCategory(failureCategory != null ? failureCategory : entity.getFailureCategory());
            entity.setFailureReason(SensitiveDataRedactor.redact(failureReason));
            entity.setErrorDetails(SensitiveDataRedactor.redact(errorDetails));
            entity.setUpdatedAt(LocalDateTime.now());
            DeadLetterMessageEntity saved = dlqRepository.save(entity);
            log.warn("[DLQ-UPDATED] Event {} already dead-lettered, updated attempt to {}", eventId, entity.getAttemptCount());
            return toDto(saved);
        }

        String dlqId = "DLQ-" + LocalDate.now().format(DateTimeFormatter.BASIC_ISO_DATE) + "-" +
                       UUID.randomUUID().toString().substring(0, 6).toUpperCase();

        String safeReason = SensitiveDataRedactor.redact(failureReason);
        String safeError = SensitiveDataRedactor.redact(errorDetails);
        String safePayload = rawPayload != null ? SensitiveDataRedactor.redact(rawPayload) : null;
        if (safePayload != null && safePayload.length() > 2000) {
            safePayload = safePayload.substring(0, 2000) + "... [TRUNCATED]";
        }

        DeadLetterMessageEntity entity = DeadLetterMessageEntity.builder()
                .dlqId(dlqId)
                .eventId(eventId != null ? eventId : UUID.randomUUID().toString())
                .eventType(eventType != null ? eventType : "UNKNOWN_EVENT")
                .eventVersion(eventVersion != null ? eventVersion : 1)
                .producer(producer != null ? producer : "UNKNOWN_PRODUCER")
                .consumerName(consumerName != null ? consumerName : "UNKNOWN_CONSUMER")
                .destination(destination)
                .failureCategory(failureCategory != null ? failureCategory : FailureCategory.UNRESOLVED)
                .failureReason(safeReason != null ? safeReason : "Unspecified message failure")
                .errorDetails(safeError)
                .attemptCount(Math.max(1, attemptCount))
                .payloadPreview(safePayload)
                .status(DeadLetterStatus.DEAD_LETTERED)
                .tenantId(tenantId)
                .correlationId(correlationId)
                .traceId(traceId)
                .quarantinedAt(LocalDateTime.now())
                .updatedAt(LocalDateTime.now())
                .build();

        DeadLetterMessageEntity saved = dlqRepository.save(entity);

        auditLogService.logAction(
                null,
                "SYSTEM",
                null,
                null,
                "MESSAGE_DEAD_LETTERED",
                "Message routed to DLQ: " + dlqId + " (Event: " + eventId + ", Type: " + eventType + ")",
                "MESSAGING_RELIABILITY",
                AuditSeverity.HIGH,
                "SUCCESS",
                null,
                "{\"dlqId\":\"" + dlqId + "\",\"category\":\"" + failureCategory + "\"}"
        );

        log.error("[DLQ-RECORDED] Dead-letter message recorded: dlqId={}, eventId={}, type={}, category={}, consumer={}",
                dlqId, eventId, eventType, failureCategory, consumerName);

        return toDto(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public DeadLetterMessageDto getDeadLetterById(String dlqId) {
        return dlqRepository.findByDlqId(dlqId)
                .map(this::toDto)
                .orElseThrow(() -> new IllegalArgumentException("Dead-letter record not found: " + dlqId));
    }

    @Override
    @Transactional(readOnly = true)
    public Page<DeadLetterMessageDto> searchDeadLetters(
            DeadLetterStatus status,
            FailureCategory failureCategory,
            String consumerName,
            String eventType,
            String tenantId,
            Pageable pageable) {
        return dlqRepository.searchDeadLetters(status, failureCategory, consumerName, eventType, tenantId, pageable)
                .map(this::toDto);
    }

    @Override
    @Transactional
    public DeadLetterMessageDto quarantine(String dlqId, String reason, String actorEmail) {
        DeadLetterMessageEntity entity = dlqRepository.findByDlqId(dlqId)
                .orElseThrow(() -> new IllegalArgumentException("Dead-letter record not found: " + dlqId));

        entity.setStatus(DeadLetterStatus.QUARANTINED);
        entity.setFailureReason("QUARANTINED: " + SensitiveDataRedactor.redact(reason));
        entity.setUpdatedAt(LocalDateTime.now());
        DeadLetterMessageEntity saved = dlqRepository.save(entity);

        auditLogService.logAction(
                null,
                actorEmail != null ? actorEmail : "admin@hyrrapp.com",
                null,
                null,
                "MESSAGE_QUARANTINED",
                "Message quarantined: " + dlqId + ". Reason: " + reason,
                "MESSAGING_RELIABILITY",
                AuditSeverity.MEDIUM,
                "SUCCESS",
                null,
                "{\"dlqId\":\"" + dlqId + "\"}"
        );

        return toDto(saved);
    }

    @Override
    @Transactional
    public DeadLetterMessageDto discard(String dlqId, String reason, String actorEmail) {
        DeadLetterMessageEntity entity = dlqRepository.findByDlqId(dlqId)
                .orElseThrow(() -> new IllegalArgumentException("Dead-letter record not found: " + dlqId));

        entity.setStatus(DeadLetterStatus.DISCARDED);
        entity.setFailureReason("DISCARDED: " + SensitiveDataRedactor.redact(reason));
        entity.setUpdatedAt(LocalDateTime.now());
        DeadLetterMessageEntity saved = dlqRepository.save(entity);

        auditLogService.logAction(
                null,
                actorEmail != null ? actorEmail : "admin@hyrrapp.com",
                null,
                null,
                "MESSAGE_DISCARDED",
                "Dead-letter message marked DISCARDED: " + dlqId + ". Reason: " + reason,
                "MESSAGING_RELIABILITY",
                AuditSeverity.HIGH,
                "SUCCESS",
                null,
                "{\"dlqId\":\"" + dlqId + "\"}"
        );

        return toDto(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public long countActiveDeadLetters() {
        return dlqRepository.countByStatus(DeadLetterStatus.DEAD_LETTERED);
    }

    @Override
    @Transactional(readOnly = true)
    public long countQuarantined() {
        return dlqRepository.countByStatus(DeadLetterStatus.QUARANTINED);
    }

    private DeadLetterMessageDto toDto(DeadLetterMessageEntity entity) {
        return DeadLetterMessageDto.builder()
                .id(entity.getId())
                .dlqId(entity.getDlqId())
                .eventId(entity.getEventId())
                .eventType(entity.getEventType())
                .eventVersion(entity.getEventVersion())
                .producer(entity.getProducer())
                .consumerName(entity.getConsumerName())
                .destination(entity.getDestination())
                .failureCategory(entity.getFailureCategory())
                .failureReason(entity.getFailureReason())
                .errorDetails(entity.getErrorDetails())
                .attemptCount(entity.getAttemptCount())
                .payloadPreview(entity.getPayloadPreview())
                .payloadReference(entity.getPayloadReference())
                .status(entity.getStatus())
                .tenantId(entity.getTenantId())
                .correlationId(entity.getCorrelationId())
                .traceId(entity.getTraceId())
                .replayCount(entity.getReplayCount())
                .lastReplayedAt(entity.getLastReplayedAt())
                .lastReplayedBy(entity.getLastReplayedBy())
                .quarantinedAt(entity.getQuarantinedAt())
                .updatedAt(entity.getUpdatedAt())
                .build();
    }
}

