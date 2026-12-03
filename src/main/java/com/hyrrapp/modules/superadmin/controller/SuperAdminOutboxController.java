package com.hyrrapp.modules.superadmin.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.modules.automation.entity.OutboxEvent;
import com.hyrrapp.modules.automation.enums.EventType;
import com.hyrrapp.modules.automation.enums.OutboxStatus;
import com.hyrrapp.modules.automation.repository.OutboxEventRepository;
import com.hyrrapp.modules.automation.service.ReliableOutboxEventPublisher;
import com.hyrrapp.modules.billing.scheduler.BillingDistributedJobCoordinator;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.Map;

/**
 * Super Admin Operational Controller for Transactional Outbox & Domain Event Publishing.
 * Supports /api/v1/billing/admin/outbox, /api/billing/admin/outbox, and /api/v1/admin/outbox routes.
 */
@Slf4j
@RestController
@RequestMapping({"/api/v1/billing/admin/outbox", "/api/billing/admin/outbox", "/api/v1/admin/outbox", "/api/super-admin/outbox"})
@PreAuthorize("hasAnyRole('ADMIN', 'SYSTEM_ADMIN', 'SUPER_ADMIN')")
public class SuperAdminOutboxController {

    private final OutboxEventRepository outboxEventRepository;
    private final ReliableOutboxEventPublisher outboxPublisher;
    private final ObjectProvider<BillingDistributedJobCoordinator> jobCoordinatorProvider;

    @org.springframework.beans.factory.annotation.Autowired
    public SuperAdminOutboxController(OutboxEventRepository outboxEventRepository,
                                      ReliableOutboxEventPublisher outboxPublisher,
                                      ObjectProvider<BillingDistributedJobCoordinator> jobCoordinatorProvider) {
        this.outboxEventRepository = outboxEventRepository;
        this.outboxPublisher = outboxPublisher;
        this.jobCoordinatorProvider = jobCoordinatorProvider;
    }

    public SuperAdminOutboxController(OutboxEventRepository outboxEventRepository,
                                      ReliableOutboxEventPublisher outboxPublisher) {
        this(outboxEventRepository, outboxPublisher, null);
    }

    @GetMapping("/metrics")
    public ResponseEntity<ApiResponse<Map<String, Object>>> getOutboxMetrics() {
        long pending = outboxEventRepository.countByStatus(OutboxStatus.PENDING);
        long processing = outboxEventRepository.countByStatus(OutboxStatus.PROCESSING);
        long processed = outboxEventRepository.countByStatus(OutboxStatus.PROCESSED);
        long failed = outboxEventRepository.countByStatus(OutboxStatus.FAILED);
        long deadLetter = outboxEventRepository.countByStatus(OutboxStatus.DEAD_LETTER);

        Long oldestPendingAgeSeconds = 0L;
        var oldest = outboxEventRepository.findFirstByStatusOrderByCreatedAtAsc(OutboxStatus.PENDING);
        if (oldest.isPresent() && oldest.get().getCreatedAt() != null) {
            oldestPendingAgeSeconds = Duration.between(oldest.get().getCreatedAt(), LocalDateTime.now()).getSeconds();
        }

        Map<String, Object> metrics = new HashMap<>();
        metrics.put("pendingCount", pending);
        metrics.put("processingCount", processing);
        metrics.put("processedCount", processed);
        metrics.put("failedCount", failed);
        metrics.put("deadLetterCount", deadLetter);
        metrics.put("oldestPendingAgeSeconds", Math.max(0, oldestPendingAgeSeconds));
        metrics.put("publishedSuccessCount", outboxPublisher.getPublishedSuccessCount().get());
        metrics.put("publishedFailureCount", outboxPublisher.getPublishedFailureCount().get());
        metrics.put("deadLetterCounter", outboxPublisher.getDeadLetterCount().get());
        metrics.put("reclaimedClaimsCount", outboxPublisher.getReclaimedClaimsCount().get());

        return ResponseEntity.ok(ApiResponse.success("Outbox operational metrics retrieved", metrics));
    }

    @GetMapping("/events")
    public ResponseEntity<ApiResponse<Page<OutboxEvent>>> listEvents(
            @RequestParam(required = false) OutboxStatus status,
            @RequestParam(required = false) EventType eventType,
            @RequestParam(required = false) String tenantId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size
    ) {
        PageRequest pageRequest = PageRequest.of(page, Math.min(size, 100), Sort.by(Sort.Direction.DESC, "createdAt"));
        Page<OutboxEvent> result;

        if (tenantId != null && status != null) {
            result = outboxEventRepository.findByTenantIdAndStatusOrderByCreatedAtDesc(tenantId, status, pageRequest);
        } else if (tenantId != null) {
            result = outboxEventRepository.findByTenantIdOrderByCreatedAtDesc(tenantId, pageRequest);
        } else if (status != null) {
            result = outboxEventRepository.findByStatusOrderByCreatedAtDesc(status, pageRequest);
        } else if (eventType != null) {
            result = outboxEventRepository.findByEventTypeOrderByCreatedAtDesc(eventType, pageRequest);
        } else {
            result = outboxEventRepository.findAll(pageRequest);
        }

        return ResponseEntity.ok(ApiResponse.success("Outbox events retrieved", result));
    }

    @GetMapping("/events/{eventId}")
    public ResponseEntity<ApiResponse<OutboxEvent>> getEventDetail(@PathVariable String eventId) {
        OutboxEvent event = outboxEventRepository.findByEventId(eventId)
                .orElseThrow(() -> new IllegalArgumentException("Outbox event not found: " + eventId));
        return ResponseEntity.ok(ApiResponse.success("Outbox event detail retrieved", event));
    }

    @PostMapping("/events/{eventId}/retry")
    @Transactional
    public ResponseEntity<ApiResponse<OutboxEvent>> retryEvent(@PathVariable String eventId, Authentication auth) {
        String actor = auth != null ? auth.getName() : "super-admin";
        OutboxEvent event = outboxEventRepository.findByEventId(eventId)
                .orElseThrow(() -> new IllegalArgumentException("Outbox event not found: " + eventId));

        event.setStatus(OutboxStatus.PENDING);
        event.setAvailableAt(LocalDateTime.now());
        event.setClaimToken(null);
        event.setClaimUntil(null);
        event.setFailureReason("Manual retry scheduled by " + actor);
        OutboxEvent saved = outboxEventRepository.save(event);

        log.info("Super admin {} scheduled immediate retry for outbox eventId={}", actor, eventId);
        return ResponseEntity.ok(ApiResponse.success("Event scheduled for retry", saved));
    }

    @PostMapping("/events/{eventId}/replay")
    @Transactional
    public ResponseEntity<ApiResponse<OutboxEvent>> replayEvent(@PathVariable String eventId, Authentication auth) {
        String actor = auth != null ? auth.getName() : "super-admin";
        OutboxEvent event = outboxEventRepository.findByEventId(eventId)
                .orElseThrow(() -> new IllegalArgumentException("Outbox event not found: " + eventId));

        // Administrative replay preserves the original event identity
        event.setStatus(OutboxStatus.PENDING);
        event.setAvailableAt(LocalDateTime.now());
        event.setClaimToken(null);
        event.setClaimUntil(null);
        event.setFailureReason("Manual replay initiated by " + actor);
        OutboxEvent saved = outboxEventRepository.save(event);

        log.info("Super admin {} replayed outbox eventId={}", actor, eventId);
        return ResponseEntity.ok(ApiResponse.success("Event replayed with original identity", saved));
    }

    @PostMapping("/publish-pending")
    public ResponseEntity<ApiResponse<Map<String, Object>>> forcePublishPending() {
        int processed = outboxPublisher.publishPendingEvents();
        return ResponseEntity.ok(ApiResponse.success("Outbox publication sweep completed", Map.of("processedEvents", processed)));
    }

    @PostMapping("/recover-stale-leases")
    public ResponseEntity<ApiResponse<Map<String, Object>>> recoverStaleLeases() {
        int recovered = outboxPublisher.recoverExpiredClaims();
        return ResponseEntity.ok(ApiResponse.success("Stale worker lease recovery completed", Map.of("recoveredLeases", recovered)));
    }

    @GetMapping("/jobs")
    public ResponseEntity<ApiResponse<Map<String, Object>>> getJobExecutionStats() {
        BillingDistributedJobCoordinator coordinator = jobCoordinatorProvider != null ? jobCoordinatorProvider.getIfAvailable() : null;
        Map<String, Object> stats = coordinator != null ? new HashMap<>(coordinator.getJobExecutionStats()) : Map.of();
        return ResponseEntity.ok(ApiResponse.success("Billing background job stats retrieved", stats));
    }
}
