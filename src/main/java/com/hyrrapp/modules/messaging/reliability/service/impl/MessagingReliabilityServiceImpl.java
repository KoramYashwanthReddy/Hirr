package com.hyrrapp.modules.messaging.reliability.service.impl;

import com.hyrrapp.modules.automation.entity.OutboxEvent;
import com.hyrrapp.modules.automation.enums.OutboxStatus;
import com.hyrrapp.modules.automation.repository.OutboxEventRepository;
import com.hyrrapp.modules.messaging.reliability.dto.BackpressureStatusDto;
import com.hyrrapp.modules.messaging.reliability.dto.MessagingReliabilitySummaryDto;
import com.hyrrapp.modules.messaging.reliability.entity.EventReconciliationRunEntity;
import com.hyrrapp.modules.messaging.reliability.enums.DeadLetterStatus;
import com.hyrrapp.modules.messaging.reliability.repository.DeadLetterMessageRepository;
import com.hyrrapp.modules.messaging.reliability.repository.EventReconciliationRunRepository;
import com.hyrrapp.modules.messaging.reliability.service.ConsumerBackpressureService;
import com.hyrrapp.modules.messaging.reliability.service.MessagingReliabilityService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.Optional;

@Service
@RequiredArgsConstructor
@Slf4j
public class MessagingReliabilityServiceImpl implements MessagingReliabilityService {

    private final OutboxEventRepository outboxEventRepository;
    private final DeadLetterMessageRepository dlqRepository;
    private final EventReconciliationRunRepository runRepository;
    private final ConsumerBackpressureService backpressureService;

    @Override
    @Transactional(readOnly = true)
    public MessagingReliabilitySummaryDto getReliabilitySummary() {
        LocalDateTime now = LocalDateTime.now();

        // 1. Outbox counts
        long pending = outboxEventRepository.countByStatus(OutboxStatus.PENDING);
        long processing = outboxEventRepository.countByStatus(OutboxStatus.PROCESSING);
        long deadLetter = outboxEventRepository.countByStatus(OutboxStatus.DEAD_LETTER);

        // Oldest pending event age
        long oldestAgeSeconds = 0;
        Optional<OutboxEvent> oldestPending = outboxEventRepository.findFirstByStatusOrderByCreatedAtAsc(OutboxStatus.PENDING);
        if (oldestPending.isPresent() && oldestPending.get().getCreatedAt() != null) {
            oldestAgeSeconds = Math.max(0, Duration.between(oldestPending.get().getCreatedAt(), now).getSeconds());
        }

        // 2. DLQ counts
        long activeDlq = dlqRepository.countByStatus(DeadLetterStatus.DEAD_LETTERED);
        long quarantined = dlqRepository.countByStatus(DeadLetterStatus.QUARANTINED);
        long replayed = dlqRepository.countByStatus(DeadLetterStatus.REPLAYED);

        // 3. Backpressure status
        BackpressureStatusDto bp = backpressureService.getBackpressureStatus();

        // 4. Reconciliation runs
        Optional<EventReconciliationRunEntity> latestRun = runRepository.findFirstByOrderByStartedAtDesc();
        long lastReconInconsistencies = 0;
        String lastReconStatus = "NONE";
        LocalDateTime lastReconTime = null;

        if (latestRun.isPresent()) {
            EventReconciliationRunEntity r = latestRun.get();
            lastReconInconsistencies = r.getInconsistentCount() != null ? r.getInconsistentCount() : 0;
            lastReconStatus = r.getStatus() != null ? r.getStatus().name() : "UNKNOWN";
            lastReconTime = r.getCompletedAt() != null ? r.getCompletedAt() : r.getStartedAt();
        }

        // 5. Determine overall broker status
        String brokerStatus = "UP";
        if (!bp.isDatabaseHealthy() || bp.isSystemThrottled() || activeDlq > 100 || oldestAgeSeconds > 3600) {
            brokerStatus = "DEGRADED";
        }
        if (!bp.isDatabaseHealthy() && !bp.isRedisHealthy()) {
            brokerStatus = "DOWN";
        }

        return MessagingReliabilitySummaryDto.builder()
                .brokerStatus(brokerStatus)
                .outboxPendingCount(pending)
                .outboxProcessingCount(processing)
                .outboxDeadLetterCount(deadLetter)
                .oldestOutboxAgeSeconds(oldestAgeSeconds)
                .dlqActiveCount(activeDlq)
                .dlqQuarantinedCount(quarantined)
                .totalReplayedCount(replayed)
                .lastReconciliationInconsistencies(lastReconInconsistencies)
                .lastReconciliationStatus(lastReconStatus)
                .lastReconciliationTime(lastReconTime)
                .backpressureActive(bp.isSystemThrottled())
                .pausedConsumersCount(bp.getPausedConsumers() != null ? bp.getPausedConsumers().size() : 0)
                .timestamp(now)
                .build();
    }
}

