package com.hyrrapp.modules.referral.outbox.service.impl;

import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.automation.entity.OutboxEvent;
import com.hyrrapp.modules.automation.enums.EventType;
import com.hyrrapp.modules.automation.enums.OutboxStatus;
import com.hyrrapp.modules.automation.repository.OutboxEventRepository;
import com.hyrrapp.modules.automation.service.ReliableOutboxEventPublisher;
import com.hyrrapp.modules.referral.exception.ReferralValidationException;
import com.hyrrapp.modules.referral.outbox.dto.ReferralOutboxEventItemDto;
import com.hyrrapp.modules.referral.outbox.dto.ReferralOutboxMetricsDto;
import com.hyrrapp.modules.referral.outbox.dto.ReplayOutboxEventResponse;
import com.hyrrapp.modules.referral.outbox.service.ReferralOutboxRecoveryService;
import com.hyrrapp.modules.referral.security.ReferralSecurityInputValidator;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.Optional;
import java.util.Set;

@Service
@RequiredArgsConstructor
@Slf4j
public class ReferralOutboxRecoveryServiceImpl implements ReferralOutboxRecoveryService {

    private static final Set<String> ALLOWED_SORT_PROPERTIES = Set.of(
            "id", "createdAt", "availableAt", "status", "attemptCount"
    );

    private final OutboxEventRepository outboxEventRepository;
    private final ReliableOutboxEventPublisher reliableOutboxEventPublisher;
    private final ReferralSecurityInputValidator inputValidator;

    @Override
    @Transactional(readOnly = true)
    public ReferralOutboxMetricsDto getMetrics() {
        long pending = outboxEventRepository.countByStatus(OutboxStatus.PENDING);
        long processing = outboxEventRepository.countByStatus(OutboxStatus.PROCESSING);
        long deadLetter = outboxEventRepository.countByStatus(OutboxStatus.DEAD_LETTER);
        long processed = outboxEventRepository.countByStatus(OutboxStatus.PROCESSED);

        Optional<OutboxEvent> oldestPending = outboxEventRepository.findFirstByStatusOrderByCreatedAtAsc(OutboxStatus.PENDING);
        Long oldestAgeSeconds = null;
        if (oldestPending.isPresent() && oldestPending.get().getCreatedAt() != null) {
            oldestAgeSeconds = Math.max(0, Duration.between(oldestPending.get().getCreatedAt(), LocalDateTime.now()).toSeconds());
        }

        long successCount = reliableOutboxEventPublisher.getPublishedSuccessCount().get();
        long replayedCount = reliableOutboxEventPublisher.getReplayedEventCount().get();

        return ReferralOutboxMetricsDto.builder()
                .pendingCount(pending)
                .processingCount(processing)
                .deadLetterCount(deadLetter)
                .processedCount(processed)
                .oldestUnpublishedAgeSeconds(oldestAgeSeconds)
                .totalPublishedSuccessCount(successCount)
                .totalReplayedCount(replayedCount)
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public Page<ReferralOutboxEventItemDto> getOutboxEvents(OutboxStatus status, String eventType, Pageable pageable) {
        Pageable safePageable = inputValidator.validateAndSanitizePageable(pageable, ALLOWED_SORT_PROPERTIES);

        Page<OutboxEvent> events;
        if (status != null) {
            events = outboxEventRepository.findByStatusOrderByCreatedAtDesc(status, safePageable);
        } else if (eventType != null && !eventType.isBlank()) {
            try {
                EventType type = EventType.valueOf(eventType.trim().toUpperCase());
                events = outboxEventRepository.findByEventTypeOrderByCreatedAtDesc(type, safePageable);
            } catch (IllegalArgumentException ex) {
                throw new ReferralValidationException("ERR_INVALID_EVENT_TYPE", "Invalid event type: " + eventType);
            }
        } else {
            events = outboxEventRepository.findAll(safePageable);
        }

        return events.map(this::mapToItemDto);
    }

    @Override
    @Transactional
    public ReplayOutboxEventResponse replayEvent(String eventId, String reason, Authentication authentication) {
        if (eventId == null || eventId.isBlank()) {
            throw new ReferralValidationException("ERR_MISSING_EVENT_ID", "Event ID is required for replay");
        }

        String operator = "SYSTEM";
        if (authentication != null && authentication.getPrincipal() instanceof UserPrincipal principal) {
            operator = principal.getEmail();
        }

        OutboxEvent event = outboxEventRepository.findByEventId(eventId)
                .orElseThrow(() -> new ResourceNotFoundException("Outbox event not found with ID: " + eventId));

        if (event.getStatus() != OutboxStatus.DEAD_LETTER && event.getStatus() != OutboxStatus.FAILED) {
            throw new ReferralValidationException(
                    "ERR_INVALID_EVENT_REPLAY_STATE",
                    "Only DEAD_LETTER or FAILED outbox events can be replayed. Current status: " + event.getStatus()
            );
        }

        boolean replayed = reliableOutboxEventPublisher.replayPoisonedEvent(
                eventId,
                reason != null ? reason : "Operator replay via administrative console",
                operator
        );

        log.info("Administrator [{}] triggered replay for outbox event [{}] - result: {}", operator, eventId, replayed);

        return ReplayOutboxEventResponse.builder()
                .eventId(eventId)
                .replayed(replayed)
                .status("PENDING")
                .message("Outbox event successfully queued for replay")
                .build();
    }

    private ReferralOutboxEventItemDto mapToItemDto(OutboxEvent entity) {
        return ReferralOutboxEventItemDto.builder()
                .eventId(entity.getEventId())
                .eventType(entity.getEventType() != null ? entity.getEventType().name() : null)
                .aggregateType(entity.getAggregateType())
                .aggregateId(entity.getAggregateId())
                .userId(entity.getUserId())
                .tenantId(entity.getTenantId())
                .status(entity.getStatus() != null ? entity.getStatus().name() : null)
                .attemptCount(entity.getAttemptCount())
                .availableAt(entity.getAvailableAt())
                .occurredAt(entity.getOccurredAt())
                .failureReason(entity.getFailureReason())
                .createdAt(entity.getCreatedAt())
                .build();
    }
}

