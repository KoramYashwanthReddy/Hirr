package com.hyrrapp.modules.support.delivery.controller;

import com.hyrrapp.modules.support.delivery.dto.*;
import com.hyrrapp.modules.support.delivery.service.CommunicationDeliveryService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping({"/api/v1/support/communication-delivery", "/api/v1/support/delivery/communications"})
@RequiredArgsConstructor
public class CommunicationDeliveryController {

    private final CommunicationDeliveryService communicationDeliveryService;

    @GetMapping("/summary")
    @PreAuthorize("@supportSecurityEvaluator.canViewDeliveryTracking()")
    public ResponseEntity<CommunicationDeliverySummaryDto> getSummary() {
        return ResponseEntity.ok(communicationDeliveryService.getOperationalSummary());
    }

    @GetMapping("/records")
    @PreAuthorize("@supportSecurityEvaluator.canViewDeliveryTracking()")
    public ResponseEntity<List<CommunicationDeliveryDto>> listDeliveries(
            @RequestParam(required = false) String channel,
            @RequestParam(required = false) DeliveryState status,
            @RequestParam(required = false) String ticketReference,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "50") int size) {
        return ResponseEntity.ok(communicationDeliveryService.listDeliveries(channel, status, ticketReference, page, size));
    }

    @GetMapping("/records/{deliveryId}")
    @PreAuthorize("@supportSecurityEvaluator.canViewDeliveryTracking()")
    public ResponseEntity<CommunicationDeliveryDto> getDeliveryById(@PathVariable String deliveryId) {
        return communicationDeliveryService.getDeliveryById(deliveryId)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }

    @PostMapping("/records")
    @PreAuthorize("@supportSecurityEvaluator.canManageDeliveryRecovery()")
    public ResponseEntity<CommunicationDeliveryDto> registerDelivery(
            @RequestBody CreateCommunicationDeliveryRequest request) {
        CommunicationDeliveryDto created = communicationDeliveryService.registerDelivery(request);
        return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }

    @PostMapping("/records/attempt")
    @PreAuthorize("@supportSecurityEvaluator.canManageDeliveryRecovery()")
    public ResponseEntity<CommunicationDeliveryDto> recordAttempt(
            @RequestBody RecordDeliveryAttemptRequest request) {
        return ResponseEntity.ok(communicationDeliveryService.recordAttempt(request));
    }

    @PostMapping("/records/{deliveryId}/retry")
    @PreAuthorize("@supportSecurityEvaluator.canManageDeliveryRecovery()")
    public ResponseEntity<CommunicationDeliveryDto> retryDelivery(
            @PathVariable String deliveryId,
            @RequestBody(required = false) DeliveryRecoveryActionRequest request,
            Authentication authentication) {
        String actor = (authentication != null) ? authentication.getName() : "SUPPORT_OPERATOR";
        String reason = (request != null && request.getReason() != null) ? request.getReason() : "Manual retry initiated by operator";
        return ResponseEntity.ok(communicationDeliveryService.retryDelivery(deliveryId, reason, actor));
    }

    @PostMapping("/records/{deliveryId}/cancel")
    @PreAuthorize("@supportSecurityEvaluator.canManageDeliveryRecovery()")
    public ResponseEntity<CommunicationDeliveryDto> cancelDelivery(
            @PathVariable String deliveryId,
            @RequestBody(required = false) DeliveryRecoveryActionRequest request,
            Authentication authentication) {
        String actor = (authentication != null) ? authentication.getName() : "SUPPORT_OPERATOR";
        String reason = (request != null && request.getReason() != null) ? request.getReason() : "Delivery cancelled by operator";
        return ResponseEntity.ok(communicationDeliveryService.cancelDelivery(deliveryId, reason, actor));
    }

    @PostMapping("/records/{deliveryId}/dead-letter")
    @PreAuthorize("@supportSecurityEvaluator.canManageDeliveryRecovery()")
    public ResponseEntity<CommunicationDeliveryDto> deadLetterDelivery(
            @PathVariable String deliveryId,
            @RequestBody(required = false) DeliveryRecoveryActionRequest request,
            Authentication authentication) {
        String actor = (authentication != null) ? authentication.getName() : "SUPPORT_OPERATOR";
        String reason = (request != null && request.getReason() != null) ? request.getReason() : "Quarantined directly to dead-letter";
        return ResponseEntity.ok(communicationDeliveryService.deadLetterDelivery(deliveryId, reason, actor));
    }

    @GetMapping("/policies")
    @PreAuthorize("@supportSecurityEvaluator.canViewDeliveryTracking()")
    public ResponseEntity<List<RetryPolicyConfigDto>> getPolicies() {
        return ResponseEntity.ok(communicationDeliveryService.getRetryPolicies());
    }

    @PutMapping("/policies/{channel}")
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'SUPPORT_ADMIN')")
    public ResponseEntity<RetryPolicyConfigDto> updatePolicy(
            @PathVariable String channel,
            @RequestBody RetryPolicyConfigDto updatedPolicy) {
        return ResponseEntity.ok(communicationDeliveryService.updateRetryPolicy(channel, updatedPolicy));
    }
}

