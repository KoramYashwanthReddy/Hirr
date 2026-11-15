package com.hyrrapp.modules.support.delivery.controller;

import com.hyrrapp.modules.support.delivery.dto.*;
import com.hyrrapp.modules.support.delivery.service.ReliableDeliveryService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/support/delivery")
@RequiredArgsConstructor
@PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN')")
public class ReliableDeliveryController {

    private final ReliableDeliveryService reliableDeliveryService;

    @GetMapping("/summary")
    public ResponseEntity<DeliveryGovernanceSummaryDto> getSummary() {
        return ResponseEntity.ok(reliableDeliveryService.getSummary());
    }

    @GetMapping("/outbox")
    public ResponseEntity<List<OutboxEventDto>> getOutboxEvents(
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String eventType,
            @RequestParam(required = false) String tenantId) {
        return ResponseEntity.ok(reliableDeliveryService.getOutboxEvents(status, eventType, tenantId));
    }

    @GetMapping("/outbox/{eventId}")
    public ResponseEntity<OutboxEventDto> getOutboxEventById(@PathVariable String eventId) {
        return reliableDeliveryService.getOutboxEventById(eventId)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }

    @GetMapping("/inbox")
    public ResponseEntity<List<ConsumerInboxDto>> getConsumerInboxRecords(
            @RequestParam(required = false) String consumerName,
            @RequestParam(required = false) String status) {
        return ResponseEntity.ok(reliableDeliveryService.getConsumerInboxRecords(consumerName, status));
    }

    @GetMapping("/failures")
    public ResponseEntity<List<DeliveryFailureDto>> getDeliveryFailures() {
        return ResponseEntity.ok(reliableDeliveryService.getDeliveryFailures());
    }

    @PostMapping("/retry/{eventId}")
    public ResponseEntity<DeliveryRetryResultDto> retryOutboxEvent(
            @PathVariable String eventId,
            Authentication authentication) {
        String actor = (authentication != null) ? authentication.getName() : "ADMIN_OPERATOR";
        DeliveryRetryResultDto result = reliableDeliveryService.retryOutboxEvent(eventId, actor);
        if ("NOT_FOUND".equals(result.getStatus())) {
            return ResponseEntity.notFound().build();
        }
        return ResponseEntity.ok(result);
    }
}

