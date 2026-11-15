package com.hyrrapp.modules.support.monitoring.adapter;

import com.hyrrapp.modules.support.monitoring.dto.*;
import com.hyrrapp.modules.support.notification.entity.NotificationDeliveryEntity;
import com.hyrrapp.modules.support.notification.entity.NotificationRecordEntity;
import com.hyrrapp.modules.support.notification.repository.NotificationDeliveryRepository;
import com.hyrrapp.modules.support.notification.repository.NotificationRecordRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.*;
import java.util.stream.Collectors;

@Slf4j
@Component
@RequiredArgsConstructor
public class NotificationDeliverySourceAdapter implements AutomationSourceAdapter {

    private final NotificationDeliveryRepository deliveryRepository;
    private final NotificationRecordRepository recordRepository;

    @Override
    public AutomationSource getSource() {
        return AutomationSource.NOTIFICATION_DELIVERY;
    }

    @Override
    public List<UnifiedExecutionDto> findExecutions(MonitoringQueryFilter filter) {
        int limit = filter.getSize() != null ? filter.getSize() : 50;
        List<NotificationDeliveryEntity> deliveries = deliveryRepository.findAll(PageRequest.of(0, limit)).getContent();

        return deliveries.stream()
                .filter(d -> matchesFilter(d, filter))
                .map(this::toDto)
                .collect(Collectors.toList());
    }

    @Override
    public Optional<UnifiedExecutionDto> findExecutionById(String recordId) {
        return deliveryRepository.findById(recordId).map(this::toDto);
    }

    @Override
    public List<ExecutionTimelineEventDto> getTimelineEvents(String correlationId, String sourceRecordId) {
        List<ExecutionTimelineEventDto> events = new ArrayList<>();
        Optional<NotificationDeliveryEntity> deliveryOpt = Optional.empty();

        if (sourceRecordId != null && !sourceRecordId.isBlank()) {
            deliveryOpt = deliveryRepository.findById(sourceRecordId);
        } else if (correlationId != null && !correlationId.isBlank()) {
            List<NotificationRecordEntity> records = recordRepository.findByCorrelationId(correlationId);
            if (!records.isEmpty()) {
                List<NotificationDeliveryEntity> list = deliveryRepository.findByNotificationRecordId(records.get(0).getRecordId());
                if (!list.isEmpty()) deliveryOpt = Optional.of(list.get(0));
            }
        }

        if (deliveryOpt.isPresent()) {
            NotificationDeliveryEntity d = deliveryOpt.get();
            Optional<NotificationRecordEntity> recOpt = recordRepository.findById(d.getNotificationRecordId());
            String corr = recOpt.map(NotificationRecordEntity::getCorrelationId).orElse(correlationId);

            events.add(ExecutionTimelineEventDto.builder()
                    .timestamp(d.getCreatedAt())
                    .eventCategory("NOTIFICATION_DELIVERY")
                    .sourceModule("NOTIFICATION_DELIVERY")
                    .sourceRecordReference(d.getDeliveryId())
                    .outcome(d.getStatus())
                    .safeSummary("Notification channel " + d.getChannel() + " status " + d.getStatus() + (d.getFailureSummary() != null ? " (" + d.getFailureSummary() + ")" : ""))
                    .correlationId(corr)
                    .build());
        }
        return events;
    }

    @Override
    public boolean supportsRecovery() {
        return false;
    }

    @Override
    public RecoveryResultDto executeRecovery(RecoveryRequestDto request, String performedBy) {
        return RecoveryResultDto.builder()
                .success(false)
                .sourceModule(getSource().name())
                .sourceRecordId(request.getSourceRecordId())
                .recoveryAction(request.getRecoveryAction())
                .outcomeStatus("UNSUPPORTED")
                .message("Notification recovery is managed via Module 92 governance and preference redelivery")
                .executedAt(Instant.now())
                .build();
    }

    private boolean matchesFilter(NotificationDeliveryEntity entity, MonitoringQueryFilter filter) {
        if (filter.getStatus() != null && !filter.getStatus().isBlank()) {
            NormalizedExecutionStatus norm = normalizeStatus(entity.getStatus());
            if (!norm.name().equalsIgnoreCase(filter.getStatus()) && !entity.getStatus().equalsIgnoreCase(filter.getStatus())) {
                return false;
            }
        }
        if (filter.getFailureCategory() != null && !filter.getFailureCategory().isBlank()) {
            if (entity.getFailureCategory() == null || !entity.getFailureCategory().equalsIgnoreCase(filter.getFailureCategory())) {
                return false;
            }
        }
        return true;
    }

    private UnifiedExecutionDto toDto(NotificationDeliveryEntity d) {
        NormalizedExecutionStatus norm = normalizeStatus(d.getStatus());
        Optional<NotificationRecordEntity> recOpt = recordRepository.findById(d.getNotificationRecordId());
        String correlationId = recOpt.map(NotificationRecordEntity::getCorrelationId).orElse(null);
        Long tenantId = recOpt.map(NotificationRecordEntity::getCompanyId).orElse(null);
        String eventType = recOpt.map(NotificationRecordEntity::getEventType).orElse("NOTIFICATION_" + d.getChannel());

        return UnifiedExecutionDto.builder()
                .sourceModule(getSource().name())
                .sourceRecordId(d.getDeliveryId())
                .executionType(eventType)
                .normalizedStatus(norm.name())
                .canonicalStatus(d.getStatus())
                .startTime(d.getCreatedAt())
                .completionTime(d.getDeliveredAt())
                .durationMs(null)
                .attemptCount(1)
                .maxAttempts(1)
                .failureCategory(d.getFailureCategory() != null ? d.getFailureCategory() : "NONE")
                .safeErrorSummary(d.getFailureSummary())
                .correlationId(correlationId)
                .targetEntityReference(d.getDestination())
                .tenantId(tenantId)
                .recoverySupported(false)
                .availableRecoveryAction("NONE")
                .build();
    }

    private NormalizedExecutionStatus normalizeStatus(String status) {
        if (status == null) return NormalizedExecutionStatus.UNKNOWN;
        switch (status.toUpperCase()) {
            case "DELIVERED":
                return NormalizedExecutionStatus.SUCCEEDED;
            case "FAILED":
                return NormalizedExecutionStatus.FAILED;
            case "SUPPRESSED":
                return NormalizedExecutionStatus.CANCELLED;
            case "PENDING":
                return NormalizedExecutionStatus.PENDING;
            default:
                return NormalizedExecutionStatus.UNKNOWN;
        }
    }
}

