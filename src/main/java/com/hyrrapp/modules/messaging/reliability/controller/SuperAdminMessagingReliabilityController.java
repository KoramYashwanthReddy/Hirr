package com.hyrrapp.modules.messaging.reliability.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.common.api.PageResponse;
import com.hyrrapp.modules.messaging.reliability.dto.*;
import com.hyrrapp.modules.messaging.reliability.enums.DeadLetterStatus;
import com.hyrrapp.modules.messaging.reliability.enums.FailureCategory;
import com.hyrrapp.modules.messaging.reliability.service.ConsumerBackpressureService;
import com.hyrrapp.modules.messaging.reliability.service.DeadLetterQueueService;
import com.hyrrapp.modules.messaging.reliability.service.EventReconciliationService;
import com.hyrrapp.modules.messaging.reliability.service.MessageReplayService;
import com.hyrrapp.modules.messaging.reliability.service.MessagingReliabilityService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/**
 * Super Admin REST Controller for Message Broker Reliability, DLQ Operations, Safe Replay,
 * Backpressure Controls, and Event Reconciliation.
 */
@Slf4j
@RestController
@RequestMapping({"/api/v1/admin/messaging", "/api/super-admin/messaging"})
@RequiredArgsConstructor
@PreAuthorize("hasAnyRole('SUPER_ADMIN', 'SYSTEM_ADMIN', 'ADMIN')")
public class SuperAdminMessagingReliabilityController {

    private final MessagingReliabilityService reliabilityService;
    private final DeadLetterQueueService dlqService;
    private final MessageReplayService replayService;
    private final ConsumerBackpressureService backpressureService;
    private final EventReconciliationService reconciliationService;

    // --- 1. Reliability Overview & Metrics ---

    @GetMapping("/summary")
    public ResponseEntity<ApiResponse<MessagingReliabilitySummaryDto>> getReliabilitySummary() {
        MessagingReliabilitySummaryDto summary = reliabilityService.getReliabilitySummary();
        return ResponseEntity.ok(ApiResponse.success("Messaging reliability summary retrieved successfully", summary));
    }

    // --- 2. Dead-Letter Queue (DLQ) Management ---

    @GetMapping("/dlq")
    public ResponseEntity<ApiResponse<PageResponse<DeadLetterMessageDto>>> listDeadLetters(
            @RequestParam(required = false) DeadLetterStatus status,
            @RequestParam(required = false) FailureCategory category,
            @RequestParam(required = false) String eventType,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        PageRequest pageRequest = PageRequest.of(page, Math.min(size, 100), Sort.by(Sort.Direction.DESC, "quarantinedAt"));
        PageResponse<DeadLetterMessageDto> response = dlqService.listDeadLetters(status, category, eventType, pageRequest);
        return ResponseEntity.ok(ApiResponse.success("DLQ messages retrieved successfully", response));
    }

    @GetMapping("/dlq/{id}")
    public ResponseEntity<ApiResponse<DeadLetterMessageDto>> getDeadLetterDetails(@PathVariable String id) {
        DeadLetterMessageDto dto = dlqService.getDeadLetterById(id);
        return ResponseEntity.ok(ApiResponse.success("DLQ message retrieved successfully", dto));
    }

    @PostMapping("/dlq/{id}/quarantine")
    public ResponseEntity<ApiResponse<DeadLetterMessageDto>> quarantineDeadLetter(
            @PathVariable String id,
            @RequestBody(required = false) Map<String, String> body,
            Authentication auth) {
        String actorEmail = auth != null ? auth.getName() : "superadmin@hyrrapp.internal";
        String reason = body != null ? body.getOrDefault("reason", "Operator manual quarantine") : "Operator manual quarantine";
        DeadLetterMessageDto dto = dlqService.quarantineMessage(id, reason, actorEmail);
        return ResponseEntity.ok(ApiResponse.success("Message successfully quarantined", dto));
    }

    @PostMapping("/dlq/{id}/discard")
    public ResponseEntity<ApiResponse<DeadLetterMessageDto>> discardDeadLetter(
            @PathVariable String id,
            @RequestBody(required = false) Map<String, String> body,
            Authentication auth) {
        String actorEmail = auth != null ? auth.getName() : "superadmin@hyrrapp.internal";
        String reason = body != null ? body.getOrDefault("reason", "Operator manual discard") : "Operator manual discard";
        DeadLetterMessageDto dto = dlqService.discardMessage(id, reason, actorEmail);
        return ResponseEntity.ok(ApiResponse.success("Message discarded from active processing", dto));
    }

    // --- 3. Safe Replay Operations ---

    @PostMapping("/dlq/{id}/preview-replay")
    public ResponseEntity<ApiResponse<ReplayResultDto>> previewReplay(
            @PathVariable String id,
            Authentication auth) {
        String actorEmail = auth != null ? auth.getName() : "superadmin@hyrrapp.internal";
        ReplayResultDto result = replayService.previewReplay(id, actorEmail);
        return ResponseEntity.ok(ApiResponse.success("Replay preview generated successfully", result));
    }

    @PostMapping("/dlq/{id}/replay")
    public ResponseEntity<ApiResponse<ReplayResultDto>> replaySingle(
            @PathVariable String id,
            @Valid @RequestBody ReplayRequest request,
            Authentication auth) {
        String actorEmail = auth != null ? auth.getName() : "superadmin@hyrrapp.internal";
        ReplayResultDto result = replayService.replaySingle(id, request, actorEmail);
        return ResponseEntity.ok(ApiResponse.success("Message replayed successfully", result));
    }

    @PostMapping("/dlq/batch-replay")
    public ResponseEntity<ApiResponse<ReplayResultDto>> replayBatch(
            @Valid @RequestBody ReplayRequest request,
            Authentication auth) {
        String actorEmail = auth != null ? auth.getName() : "superadmin@hyrrapp.internal";
        ReplayResultDto result = replayService.replayBatch(request, actorEmail);
        return ResponseEntity.ok(ApiResponse.success("Batch replay executed successfully", result));
    }

    // --- 4. Backpressure & Consumer Control ---

    @GetMapping("/backpressure")
    public ResponseEntity<ApiResponse<BackpressureStatusDto>> getBackpressureStatus() {
        BackpressureStatusDto status = backpressureService.getBackpressureStatus();
        return ResponseEntity.ok(ApiResponse.success("Backpressure status retrieved successfully", status));
    }

    @PostMapping("/backpressure/pause")
    public ResponseEntity<ApiResponse<Void>> pauseConsumer(
            @RequestBody Map<String, String> body,
            Authentication auth) {
        String actorEmail = auth != null ? auth.getName() : "superadmin@hyrrapp.internal";
        String consumerGroup = body != null ? body.get("consumerGroup") : null;
        String reason = body != null ? body.getOrDefault("reason", "Operator pause") : "Operator pause";
        backpressureService.pauseConsumer(consumerGroup, reason, actorEmail);
        return ResponseEntity.ok(ApiResponse.success("Consumer group paused successfully", null));
    }

    @PostMapping("/backpressure/resume")
    public ResponseEntity<ApiResponse<Void>> resumeConsumer(
            @RequestBody Map<String, String> body,
            Authentication auth) {
        String actorEmail = auth != null ? auth.getName() : "superadmin@hyrrapp.internal";
        String consumerGroup = body != null ? body.get("consumerGroup") : null;
        backpressureService.resumeConsumer(consumerGroup, actorEmail);
        return ResponseEntity.ok(ApiResponse.success("Consumer group resumed successfully", null));
    }

    // --- 5. Event Reconciliation Engine ---

    @PostMapping("/reconciliation/trigger")
    public ResponseEntity<ApiResponse<ReconciliationRunDto>> triggerReconciliation(
            @Valid @RequestBody ReconciliationTriggerRequest request,
            Authentication auth) {
        String actorEmail = auth != null ? auth.getName() : "superadmin@hyrrapp.internal";
        ReconciliationRunDto run = reconciliationService.triggerReconciliation(request, actorEmail);
        return ResponseEntity.ok(ApiResponse.success("Reconciliation initiated successfully", run));
    }

    @GetMapping("/reconciliation/runs")
    public ResponseEntity<ApiResponse<PageResponse<ReconciliationRunDto>>> listReconciliationRuns(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size) {
        PageRequest pageRequest = PageRequest.of(page, Math.min(size, 50), Sort.by(Sort.Direction.DESC, "startedAt"));
        PageResponse<ReconciliationRunDto> response = reconciliationService.listReconciliationRuns(pageRequest);
        return ResponseEntity.ok(ApiResponse.success("Reconciliation runs retrieved successfully", response));
    }

    @GetMapping("/reconciliation/runs/{runId}")
    public ResponseEntity<ApiResponse<ReconciliationRunDto>> getReconciliationRun(@PathVariable String runId) {
        ReconciliationRunDto run = reconciliationService.getReconciliationRun(runId);
        return ResponseEntity.ok(ApiResponse.success("Reconciliation run details retrieved", run));
    }

    @GetMapping("/reconciliation/runs/{runId}/items")
    public ResponseEntity<ApiResponse<List<ReconciliationItemDto>>> getReconciliationItems(@PathVariable String runId) {
        List<ReconciliationItemDto> items = reconciliationService.getRunItems(runId);
        return ResponseEntity.ok(ApiResponse.success("Reconciliation items retrieved", items));
    }

    @PostMapping("/reconciliation/items/{itemId}/repair")
    public ResponseEntity<ApiResponse<ReconciliationItemDto>> repairItem(
            @PathVariable Long itemId,
            Authentication auth) {
        String actorEmail = auth != null ? auth.getName() : "superadmin@hyrrapp.internal";
        ReconciliationItemDto item = reconciliationService.repairItem(itemId, actorEmail);
        return ResponseEntity.ok(ApiResponse.success("Reconciliation item repaired successfully", item));
    }
}

