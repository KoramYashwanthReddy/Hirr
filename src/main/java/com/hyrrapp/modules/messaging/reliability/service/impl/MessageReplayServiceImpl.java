package com.hyrrapp.modules.messaging.reliability.service.impl;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.modules.automation.entity.OutboxEvent;
import com.hyrrapp.modules.automation.enums.EventType;
import com.hyrrapp.modules.automation.enums.OutboxStatus;
import com.hyrrapp.modules.automation.repository.OutboxEventRepository;
import com.hyrrapp.modules.automation.service.TransactionalOutboxService;
import com.hyrrapp.modules.messaging.reliability.dto.ReplayRequest;
import com.hyrrapp.modules.messaging.reliability.dto.ReplayResultDto;
import com.hyrrapp.modules.messaging.reliability.entity.DeadLetterMessageEntity;
import com.hyrrapp.modules.messaging.reliability.enums.DeadLetterStatus;
import com.hyrrapp.modules.messaging.reliability.repository.DeadLetterMessageRepository;
import com.hyrrapp.modules.messaging.reliability.service.MessageReplayService;
import com.hyrrapp.modules.superadmin.entity.AuditSeverity;
import com.hyrrapp.modules.superadmin.service.SuperAdminAuditLogService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.*;

@Service
@RequiredArgsConstructor
@Slf4j
public class MessageReplayServiceImpl implements MessageReplayService {

    private final DeadLetterMessageRepository dlqRepository;
    private final OutboxEventRepository outboxEventRepository;
    private final TransactionalOutboxService transactionalOutboxService;
    private final SuperAdminAuditLogService auditLogService;
    private final ObjectMapper objectMapper;

    private static final Set<String> HIGH_RISK_SIDE_EFFECT_EVENTS = Set.of(
            "SUBSCRIPTION_CHARGED",
            "PAYMENT_SUCCEEDED",
            "PAYMENT_FAILED",
            "INVOICE_GENERATED",
            "BILLING_UPGRADE",
            "SUBSCRIPTION_CANCELLED",
            "NOTIFICATION_DISPATCHED",
            "EMAIL_SENT",
            "SMS_SENT",
            "WEBHOOK_TRIGGERED",
            "SLACK_ALERT_SENT",
            "USER_DELETED",
            "COMPANY_DELETED"
    );

    @Override
    @Transactional(readOnly = true)
    public ReplayResultDto previewReplay(String dlqId, String actorEmail) {
        log.info("Dry-run preview requested for DLQ item: {} by actor: {}", dlqId, actorEmail);

        DeadLetterMessageEntity entity = findDlqEntity(dlqId);

        boolean eligible = entity.getStatus() == DeadLetterStatus.DEAD_LETTERED
                || entity.getStatus() == DeadLetterStatus.QUARANTINED
                || entity.getStatus() == DeadLetterStatus.REPLAY_PENDING;

        List<String> sideEffects = detectSideEffects(entity.getEventType(), entity.getPayloadPreview());

        String message;
        if (!eligible) {
            message = "Item is not eligible for replay. Current status is " + entity.getStatus();
        } else if (!sideEffects.isEmpty()) {
            message = "Eligible for replay with WARNING: High-risk external/financial side-effects detected.";
        } else {
            message = "Eligible for replay. Safe to proceed.";
        }

        return ReplayResultDto.builder()
                .replayRequestId("preview-" + UUID.randomUUID())
                .dlqId(entity.getDlqId() != null ? entity.getDlqId() : String.valueOf(entity.getId()))
                .eventId(entity.getEventId())
                .eventType(entity.getEventType())
                .dryRun(true)
                .eligible(eligible)
                .status(eligible ? "PREVIEW_ELIGIBLE" : "PREVIEW_INELIGIBLE")
                .message(message)
                .potentialSideEffects(sideEffects)
                .replayedCount(0)
                .skippedCount(eligible ? 0 : 1)
                .failedCount(0)
                .executedAt(LocalDateTime.now())
                .executedBy(actorEmail)
                .build();
    }

    @Override
    @Transactional
    public ReplayResultDto replaySingle(String dlqId, ReplayRequest request, String actorEmail) {
        String replayRequestId = "replay-" + UUID.randomUUID();
        log.info("Executing single replay [{}] for DLQ item: {} requested by: {}", replayRequestId, dlqId, actorEmail);

        if (request == null || request.getReason() == null || request.getReason().trim().isBlank()) {
            throw new IllegalArgumentException("Operational justification (reason) is mandatory for message replay.");
        }

        DeadLetterMessageEntity entity = findDlqEntity(dlqId);

        if (entity.getStatus() == DeadLetterStatus.DISCARDED) {
            throw new IllegalStateException("Cannot replay discarded DLQ record: " + dlqId);
        }
        if (entity.getStatus() == DeadLetterStatus.REPLAYED) {
            throw new IllegalStateException("DLQ record has already been replayed: " + dlqId);
        }

        if (request.isDryRun()) {
            return previewReplay(dlqId, actorEmail);
        }

        List<String> sideEffects = detectSideEffects(entity.getEventType(), entity.getPayloadPreview());

        // Mark in-flight
        entity.setStatus(DeadLetterStatus.REPLAYING);
        dlqRepository.saveAndFlush(entity);

        try {
            // Re-enqueue into Outbox
            reEnqueueEvent(entity, request.getReason(), actorEmail);

            // Mark successfully replayed in DLQ record
            entity.setStatus(DeadLetterStatus.REPLAYED);
            entity.setReplayCount(entity.getReplayCount() + 1);
            entity.setLastReplayedAt(LocalDateTime.now());
            entity.setLastReplayedBy(actorEmail);
            dlqRepository.save(entity);

            // Audit
            auditLogService.logAction(
                    null,
                    actorEmail,
                    null,
                    entity.getTenantId(),
                    "MESSAGING_REPLAY_SINGLE",
                    String.format("Replayed DLQ [%s] eventId [%s] type [%s]. Reason: %s",
                            entity.getDlqId(), entity.getEventId(), entity.getEventType(), request.getReason()),
                    "MESSAGING_RELIABILITY",
                    AuditSeverity.HIGH,
                    "SUCCESS",
                    parseTenantId(entity.getTenantId()),
                    String.format("{\"replayRequestId\":\"%s\",\"sideEffects\":%d}", replayRequestId, sideEffects.size())
            );

            return ReplayResultDto.builder()
                    .replayRequestId(replayRequestId)
                    .dlqId(entity.getDlqId() != null ? entity.getDlqId() : String.valueOf(entity.getId()))
                    .eventId(entity.getEventId())
                    .eventType(entity.getEventType())
                    .dryRun(false)
                    .eligible(true)
                    .status("REPLAYED")
                    .message("Message successfully re-enqueued for delivery.")
                    .potentialSideEffects(sideEffects)
                    .replayedCount(1)
                    .skippedCount(0)
                    .failedCount(0)
                    .executedAt(LocalDateTime.now())
                    .executedBy(actorEmail)
                    .build();

        } catch (Exception ex) {
            log.error("Failed to re-enqueue DLQ message: {}", dlqId, ex);
            entity.setStatus(DeadLetterStatus.DEAD_LETTERED);
            dlqRepository.save(entity);

            auditLogService.logAction(
                    null,
                    actorEmail,
                    null,
                    entity.getTenantId(),
                    "MESSAGING_REPLAY_FAILED",
                    String.format("Failed replaying DLQ [%s]. Error: %s", entity.getDlqId(), ex.getMessage()),
                    "MESSAGING_RELIABILITY",
                    AuditSeverity.CRITICAL,
                    "FAILURE",
                    parseTenantId(entity.getTenantId()),
                    null
            );

            throw new RuntimeException("Replay failed for DLQ ID " + dlqId + ": " + ex.getMessage(), ex);
        }
    }

    @Override
    @Transactional
    public ReplayResultDto replayBatch(ReplayRequest request, String actorEmail) {
        String replayRequestId = "batch-replay-" + UUID.randomUUID();
        log.info("Executing batch replay [{}] by actor: {}", replayRequestId, actorEmail);

        if (request == null || request.getReason() == null || request.getReason().trim().isBlank()) {
            throw new IllegalArgumentException("Operational justification (reason) is mandatory for batch replay.");
        }

        List<String> targetIds = request.getTargetDlqIds();
        if (targetIds == null || targetIds.isEmpty()) {
            throw new IllegalArgumentException("targetDlqIds must not be empty for batch replay.");
        }

        int maxLimit = Math.min(request.getBatchLimit() > 0 ? request.getBatchLimit() : 50, 100);
        if (targetIds.size() > maxLimit) {
            targetIds = targetIds.subList(0, maxLimit);
        }

        int replayedCount = 0;
        int skippedCount = 0;
        int failedCount = 0;
        List<String> combinedSideEffects = new ArrayList<>();

        for (String dlqId : targetIds) {
            DeadLetterMessageEntity entity;
            try {
                entity = findDlqEntity(dlqId);
            } catch (Exception ignored) {
                skippedCount++;
                continue;
            }

            if (entity.getStatus() == DeadLetterStatus.DISCARDED || entity.getStatus() == DeadLetterStatus.REPLAYED) {
                skippedCount++;
                continue;
            }

            if (request.isDryRun()) {
                replayedCount++;
                combinedSideEffects.addAll(detectSideEffects(entity.getEventType(), entity.getPayloadPreview()));
                continue;
            }

            try {
                entity.setStatus(DeadLetterStatus.REPLAYING);
                dlqRepository.saveAndFlush(entity);

                reEnqueueEvent(entity, request.getReason(), actorEmail);

                entity.setStatus(DeadLetterStatus.REPLAYED);
                entity.setReplayCount(entity.getReplayCount() + 1);
                entity.setLastReplayedAt(LocalDateTime.now());
                entity.setLastReplayedBy(actorEmail);
                dlqRepository.save(entity);

                replayedCount++;
                combinedSideEffects.addAll(detectSideEffects(entity.getEventType(), entity.getPayloadPreview()));
            } catch (Exception ex) {
                log.error("Batch replay failure on DLQ ID: {}", dlqId, ex);
                entity.setStatus(DeadLetterStatus.DEAD_LETTERED);
                dlqRepository.save(entity);
                failedCount++;
            }
        }

        auditLogService.logAction(
                null,
                actorEmail,
                null,
                null,
                "MESSAGING_REPLAY_BATCH",
                String.format("Batch replay executed. Processed: %d, Skipped: %d, Failed: %d. Reason: %s",
                        replayedCount, skippedCount, failedCount, request.getReason()),
                "MESSAGING_RELIABILITY",
                AuditSeverity.HIGH,
                failedCount > 0 ? "PARTIAL_SUCCESS" : "SUCCESS",
                null,
                String.format("{\"replayRequestId\":\"%s\",\"dryRun\":%s}", replayRequestId, request.isDryRun())
        );

        return ReplayResultDto.builder()
                .replayRequestId(replayRequestId)
                .dryRun(request.isDryRun())
                .eligible(replayedCount > 0)
                .status(failedCount > 0 ? "PARTIAL_SUCCESS" : "COMPLETED")
                .message(String.format("Batch replay executed: %d replayed, %d skipped, %d failed.",
                        replayedCount, skippedCount, failedCount))
                .potentialSideEffects(combinedSideEffects.stream().distinct().toList())
                .replayedCount(replayedCount)
                .skippedCount(skippedCount)
                .failedCount(failedCount)
                .executedAt(LocalDateTime.now())
                .executedBy(actorEmail)
                .build();
    }

    @Override
    public List<String> detectSideEffects(String eventType, String payload) {
        List<String> sideEffects = new ArrayList<>();
        if (eventType == null) {
            return sideEffects;
        }

        String normalized = eventType.trim().toUpperCase().replace('.', '_').replace('-', '_');
        for (String riskPattern : HIGH_RISK_SIDE_EFFECT_EVENTS) {
            if (normalized.contains(riskPattern)) {
                if (riskPattern.contains("PAYMENT") || riskPattern.contains("BILLING") || riskPattern.contains("SUBSCRIPTION")) {
                    sideEffects.add("FINANCIAL: Potential duplicate credit card charge, invoice, or balance mutation (" + riskPattern + ")");
                } else if (riskPattern.contains("NOTIFICATION") || riskPattern.contains("EMAIL") || riskPattern.contains("SMS") || riskPattern.contains("SLACK")) {
                    sideEffects.add("COMMUNICATION: Potential duplicate customer notification or email/SMS blast (" + riskPattern + ")");
                } else {
                    sideEffects.add("IRREVERSIBLE: Destructive entity modification or account state change (" + riskPattern + ")");
                }
            }
        }
        return sideEffects;
    }

    private DeadLetterMessageEntity findDlqEntity(String dlqId) {
        if (dlqId == null) {
            throw new NoSuchElementException("DLQ ID cannot be null");
        }
        Optional<DeadLetterMessageEntity> opt = dlqRepository.findByDlqId(dlqId);
        if (opt.isPresent()) {
            return opt.get();
        }
        try {
            Long numericId = Long.parseLong(dlqId);
            return dlqRepository.findById(numericId)
                    .orElseThrow(() -> new NoSuchElementException("DLQ record not found with ID: " + dlqId));
        } catch (NumberFormatException ignored) {
            throw new NoSuchElementException("DLQ record not found with ID: " + dlqId);
        }
    }

    private Long parseTenantId(String tenantIdStr) {
        if (tenantIdStr == null || tenantIdStr.isBlank()) return null;
        try {
            return Long.parseLong(tenantIdStr.trim());
        } catch (Exception ignored) {
            return null;
        }
    }

    private void reEnqueueEvent(DeadLetterMessageEntity dlqEntity, String reason, String actorEmail) {
        Optional<OutboxEvent> existingOpt = outboxEventRepository.findByEventId(dlqEntity.getEventId());

        if (existingOpt.isPresent()) {
            OutboxEvent event = existingOpt.get();
            event.setStatus(OutboxStatus.PENDING);
            event.setClaimToken(null);
            event.setClaimUntil(null);
            event.setAvailableAt(LocalDateTime.now());
            event.setFailureReason("Replayed by " + actorEmail + ". Reason: " + reason);
            outboxEventRepository.save(event);
            log.info("Re-enqueued existing outbox event: eventId={}", event.getEventId());
        } else {
            EventType resolvedType = transactionalOutboxService.resolveEventType(dlqEntity.getEventType());
            OutboxEvent newEvent = OutboxEvent.builder()
                    .eventId(dlqEntity.getEventId())
                    .eventType(resolvedType)
                    .aggregateType("REPLAY")
                    .aggregateId(0L)
                    .tenantId(dlqEntity.getTenantId())
                    .correlationId(dlqEntity.getCorrelationId())
                    .payload(dlqEntity.getPayloadPreview() != null ? dlqEntity.getPayloadPreview() : "{}")
                    .status(OutboxStatus.PENDING)
                    .attemptCount(0)
                    .occurredAt(LocalDateTime.now())
                    .availableAt(LocalDateTime.now())
                    .failureReason("Re-created and replayed by " + actorEmail + ". Reason: " + reason)
                    .build();
            outboxEventRepository.save(newEvent);
            log.info("Created and enqueued new outbox event from DLQ: eventId={}", newEvent.getEventId());
        }
    }
}
