package com.hyrrapp.modules.support.monitoring.adapter;

import com.hyrrapp.modules.support.integration.dto.ReplayDeliveryRequest;
import com.hyrrapp.modules.support.integration.dto.WebhookDeliveryDto;
import com.hyrrapp.modules.support.integration.entity.WebhookDeliveryEntity;
import com.hyrrapp.modules.support.integration.repository.WebhookDeliveryRepository;
import com.hyrrapp.modules.support.integration.service.WebhookDeliveryService;
import com.hyrrapp.modules.support.monitoring.dto.*;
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
public class WebhookDeliverySourceAdapter implements AutomationSourceAdapter {

    private final WebhookDeliveryRepository deliveryRepository;
    private final WebhookDeliveryService webhookDeliveryService;

    @Override
    public AutomationSource getSource() {
        return AutomationSource.WEBHOOK_DELIVERY;
    }

    @Override
    public List<UnifiedExecutionDto> findExecutions(MonitoringQueryFilter filter) {
        int limit = filter.getSize() != null ? filter.getSize() : 50;
        List<WebhookDeliveryEntity> deliveries = deliveryRepository.findAll(PageRequest.of(0, limit)).getContent();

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
        Optional<WebhookDeliveryEntity> deliveryOpt = Optional.empty();

        if (sourceRecordId != null && !sourceRecordId.isBlank()) {
            deliveryOpt = deliveryRepository.findById(sourceRecordId);
        }

        if (deliveryOpt.isPresent()) {
            WebhookDeliveryEntity d = deliveryOpt.get();
            events.add(ExecutionTimelineEventDto.builder()
                    .timestamp(d.getCreatedAt())
                    .eventCategory("WEBHOOK_DISPATCH")
                    .sourceModule("WEBHOOK_DELIVERY")
                    .sourceRecordReference(d.getDeliveryId())
                    .outcome(d.getStatus())
                    .safeSummary("Webhook " + d.getEventType() + " to " + d.getDestinationUrl() + " status=" + d.getStatus() + (d.getHttpStatusCode() != null ? " (HTTP " + d.getHttpStatusCode() + ")" : ""))
                    .correlationId(d.getEventId())
                    .build());
        }
        return events;
    }

    @Override
    public boolean supportsRecovery() {
        return true;
    }

    @Override
    public RecoveryResultDto executeRecovery(RecoveryRequestDto request, String performedBy) {
        try {
            ReplayDeliveryRequest req = ReplayDeliveryRequest.builder()
                    .reason(request.getReason() != null ? request.getReason() : "Delegated replay from Module 95 investigation")
                    .build();

            WebhookDeliveryDto replayed = webhookDeliveryService.replayDelivery(request.getSourceRecordId(), req, performedBy);

            return RecoveryResultDto.builder()
                    .success(true)
                    .sourceModule(getSource().name())
                    .sourceRecordId(replayed.getDeliveryId())
                    .recoveryAction(request.getRecoveryAction())
                    .outcomeStatus(replayed.getStatus())
                    .message("Successfully triggered replay for webhook delivery " + replayed.getDeliveryId() + " via Module 94 (HTTP " + replayed.getHttpStatusCode() + ")")
                    .executedAt(Instant.now())
                    .correlationId(replayed.getEventId())
                    .build();
        } catch (Exception ex) {
            log.error("Failed to execute delegated recovery on webhook delivery {}: {}", request.getSourceRecordId(), ex.getMessage());
            return RecoveryResultDto.builder()
                    .success(false)
                    .sourceModule(getSource().name())
                    .sourceRecordId(request.getSourceRecordId())
                    .recoveryAction(request.getRecoveryAction())
                    .outcomeStatus("FAILED")
                    .message("Webhook replay delegation failed: " + ex.getMessage())
                    .executedAt(Instant.now())
                    .build();
        }
    }

    private boolean matchesFilter(WebhookDeliveryEntity entity, MonitoringQueryFilter filter) {
        if (filter.getStatus() != null && !filter.getStatus().isBlank()) {
            NormalizedExecutionStatus norm = normalizeStatus(entity.getStatus());
            if (!norm.name().equalsIgnoreCase(filter.getStatus()) && !entity.getStatus().equalsIgnoreCase(filter.getStatus())) {
                return false;
            }
        }
        if (filter.getFailureCategory() != null && !filter.getFailureCategory().isBlank()) {
            if (entity.getErrorCategory() == null || !entity.getErrorCategory().equalsIgnoreCase(filter.getFailureCategory())) {
                return false;
            }
        }
        return true;
    }

    private UnifiedExecutionDto toDto(WebhookDeliveryEntity d) {
        NormalizedExecutionStatus norm = normalizeStatus(d.getStatus());
        boolean canRecover = "FAILED".equalsIgnoreCase(d.getStatus()) || "RETRY_WAIT".equalsIgnoreCase(d.getStatus());

        return UnifiedExecutionDto.builder()
                .sourceModule(getSource().name())
                .sourceRecordId(d.getDeliveryId())
                .executionType(d.getEventType())
                .normalizedStatus(norm.name())
                .canonicalStatus(d.getStatus())
                .startTime(d.getCreatedAt())
                .completionTime(d.getDeliveredAt())
                .durationMs(d.getResponseDurationMs())
                .attemptCount(d.getAttemptCount())
                .maxAttempts(d.getMaxAttempts())
                .failureCategory(d.getErrorCategory() != null ? d.getErrorCategory() : "NONE")
                .safeErrorSummary(d.getSafeErrorSummary())
                .correlationId(d.getEventId())
                .targetEntityReference(d.getDestinationUrl())
                .tenantId(null)
                .recoverySupported(canRecover)
                .availableRecoveryAction(canRecover ? "REPLAY_DELIVERY" : "NONE")
                .build();
    }

    private NormalizedExecutionStatus normalizeStatus(String status) {
        if (status == null) return NormalizedExecutionStatus.UNKNOWN;
        switch (status.toUpperCase()) {
            case "QUEUED":
                return NormalizedExecutionStatus.PENDING;
            case "PROCESSING":
                return NormalizedExecutionStatus.RUNNING;
            case "RETRY_WAIT":
                return NormalizedExecutionStatus.RETRYING;
            case "SUCCEEDED":
                return NormalizedExecutionStatus.SUCCEEDED;
            case "FAILED":
                return NormalizedExecutionStatus.FAILED;
            case "CANCELLED":
                return NormalizedExecutionStatus.CANCELLED;
            default:
                return NormalizedExecutionStatus.UNKNOWN;
        }
    }
}

