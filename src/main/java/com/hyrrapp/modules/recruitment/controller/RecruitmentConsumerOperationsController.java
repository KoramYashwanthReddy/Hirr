package com.hyrrapp.modules.recruitment.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.common.inbox.ConsumerInboxService;
import com.hyrrapp.common.inbox.ConsumerInboxStatus;
import com.hyrrapp.modules.automation.entity.ConsumerInboxEntity;
import com.hyrrapp.modules.automation.repository.ConsumerInboxRepository;
import com.hyrrapp.modules.recruitment.consumer.dto.ConsumerHealthDto;
import com.hyrrapp.modules.recruitment.consumer.dto.ConsumerInboxDto;
import com.hyrrapp.modules.recruitment.consumer.dto.ConsumerReplayResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.*;

/**
 * Operational Controller for Consumer Inbox Health, Telemetry, and Quarantine Management (Module 30).
 */
@RestController
@RequestMapping({"/api/v1/recruiter/consumer-inbox", "/api/v1/admin/recruitment/consumer-inbox"})
@PreAuthorize("hasAnyRole('RECRUITER', 'COMPANY_ADMIN', 'COMPANY_OWNER', 'ADMIN', 'SUPER_ADMIN')")
@RequiredArgsConstructor
@Slf4j
public class RecruitmentConsumerOperationsController {

    private final ConsumerInboxRepository consumerInboxRepository;
    private final ConsumerInboxService consumerInboxService;

    /**
     * Reports health telemetry, total inbox events, and status breakdown.
     */
    @GetMapping({"/health", "/metrics"})
    public ResponseEntity<ApiResponse<ConsumerHealthDto>> getConsumerHealth() {
        long total = consumerInboxRepository.count();
        long processed = consumerInboxRepository.countByStatus("PROCESSED") + consumerInboxRepository.countByStatus("COMPLETED");
        long retryPending = consumerInboxRepository.countByStatus("RETRY_PENDING");
        long quarantined = consumerInboxRepository.countByStatus("QUARANTINED");
        long deadLetter = consumerInboxRepository.countByStatus("DEAD_LETTER");
        long activeLeases = consumerInboxRepository.countByStatus("PROCESSING");

        Map<String, Long> breakdown = new HashMap<>();
        breakdown.put("PROCESSED", processed);
        breakdown.put("RETRY_PENDING", retryPending);
        breakdown.put("QUARANTINED", quarantined);
        breakdown.put("DEAD_LETTER", deadLetter);
        breakdown.put("PROCESSING", activeLeases);

        String healthStatus = (quarantined > 0 || deadLetter > 0) ? "DEGRADED" : "HEALTHY";

        ConsumerHealthDto dto = ConsumerHealthDto.builder()
                .status(healthStatus)
                .totalRecords(total)
                .processedCount(processed)
                .retryPendingCount(retryPending)
                .quarantinedCount(quarantined)
                .deadLetterCount(deadLetter)
                .activeLeaseCount(activeLeases)
                .statusBreakdown(breakdown)
                .timestamp(LocalDateTime.now())
                .build();

        return ResponseEntity.ok(ApiResponse.success(dto));
    }

    /**
     * Lists quarantined and dead-lettered events requiring operator inspection.
     */
    @GetMapping("/quarantined")
    public ResponseEntity<ApiResponse<Page<ConsumerInboxDto>>> getQuarantinedEvents(
            @RequestParam(required = false) String tenantId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size
    ) {
        PageRequest pageRequest = PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "createdAt"));
        List<String> problemStatuses = List.of(
                ConsumerInboxStatus.QUARANTINED.name(),
                ConsumerInboxStatus.DEAD_LETTER.name(),
                ConsumerInboxStatus.FAILED_PERMANENTLY.name()
        );

        Page<ConsumerInboxEntity> entities;
        if (tenantId != null && !tenantId.isBlank()) {
            entities = consumerInboxRepository.findByTenantIdAndStatusIn(tenantId, problemStatuses, pageRequest);
        } else {
            entities = consumerInboxRepository.findByStatusIn(problemStatuses, pageRequest);
        }

        Page<ConsumerInboxDto> dtos = entities.map(this::toDto);
        return ResponseEntity.ok(ApiResponse.success(dtos));
    }

    /**
     * Operator-initiated replay of a quarantined or dead-letter inbox event.
     */
    @PostMapping("/replay/{id}")
    public ResponseEntity<ApiResponse<ConsumerReplayResponse>> replayEvent(@PathVariable Long id) {
        Optional<ConsumerInboxEntity> opt = consumerInboxRepository.findById(id);
        if (opt.isEmpty()) {
            return ResponseEntity.notFound().build();
        }

        ConsumerInboxEntity entity = opt.get();
        String previousStatus = entity.getStatus();

        // Advance status to RETRY_PENDING and clear lease so it can be re-claimed
        entity.setStatus(ConsumerInboxStatus.RETRY_PENDING.name());
        entity.setLeaseUntil(null);
        entity.setLastError("Replay triggered by operator at " + LocalDateTime.now());
        consumerInboxRepository.save(entity);

        log.info("Operator replayed consumer inbox record [{}]: eventId={}, consumer={}",
                id, entity.getEventId(), entity.getConsumerName());

        ConsumerReplayResponse response = ConsumerReplayResponse.builder()
                .inboxId(entity.getId())
                .eventId(entity.getEventId())
                .consumerName(entity.getConsumerName())
                .previousStatus(previousStatus)
                .newStatus(entity.getStatus())
                .message("Event marked for re-delivery and retry processing")
                .replayedAt(LocalDateTime.now())
                .build();

        return ResponseEntity.ok(ApiResponse.success(response));
    }

    /**
     * Recovers abandoned processing claims from crashed worker instances whose leases expired.
     */
    @PostMapping("/recover-stale")
    public ResponseEntity<ApiResponse<Map<String, Object>>> recoverStaleClaims(
            @RequestParam(defaultValue = "5") int leaseMinutes
    ) {
        int recovered = consumerInboxService.recoverStaleProcessingClaims(Duration.ofMinutes(leaseMinutes));
        Map<String, Object> result = Map.of(
                "recoveredCount", recovered,
                "timestamp", LocalDateTime.now()
        );
        return ResponseEntity.ok(ApiResponse.success(result));
    }

    /**
     * Purges successfully processed/completed records older than retentionDays.
     */
    @PostMapping("/purge")
    public ResponseEntity<ApiResponse<Map<String, Object>>> purgeCompletedRecords(
            @RequestParam(defaultValue = "30") int retentionDays
    ) {
        int purged = consumerInboxService.purgeCompletedInboxRecords(retentionDays);
        Map<String, Object> result = Map.of(
                "purgedCount", purged,
                "retentionDays", retentionDays,
                "timestamp", LocalDateTime.now()
        );
        return ResponseEntity.ok(ApiResponse.success(result));
    }

    private ConsumerInboxDto toDto(ConsumerInboxEntity entity) {
        return ConsumerInboxDto.builder()
                .id(entity.getId())
                .eventId(entity.getEventId())
                .consumerName(entity.getConsumerName())
                .tenantId(entity.getTenantId())
                .eventType(entity.getEventType())
                .eventVersion(entity.getEventVersion())
                .aggregateId(entity.getAggregateId())
                .aggregateVersion(entity.getAggregateVersion())
                .status(entity.getStatus())
                .attemptCount(entity.getAttemptCount())
                .processingStartedAt(entity.getProcessingStartedAt())
                .processedAt(entity.getProcessedAt())
                .leaseUntil(entity.getLeaseUntil())
                .lastError(entity.getLastError())
                .metadata(entity.getMetadata())
                .createdAt(entity.getCreatedAt())
                .build();
    }
}

