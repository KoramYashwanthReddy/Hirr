package com.hyrrapp.modules.support.billing.controller;

import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.support.billing.dto.*;
import com.hyrrapp.modules.support.billing.service.SupportSubscriptionAuditService;
import com.hyrrapp.modules.support.billing.service.SupportSubscriptionReconciliationService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/support/billing/reconciliations")
@RequiredArgsConstructor
public class SupportSubscriptionReconciliationController {

    private final SupportSubscriptionReconciliationService reconciliationService;
    private final SupportSubscriptionAuditService auditService;

    @PostMapping("/run")
    @PreAuthorize("@supportSecurityEvaluator.canExecuteReconciliation()")
    public ResponseEntity<SubscriptionReconciliationResponse> triggerReconciliation(
            @Valid @RequestBody TriggerReconciliationRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(reconciliationService.triggerReconciliation(request, principal));
    }

    @GetMapping
    @PreAuthorize("@supportSecurityEvaluator.canViewSubscriptions()")
    public ResponseEntity<Page<SubscriptionReconciliationResponse>> searchReconciliations(
            @RequestParam(required = false) String mode,
            @RequestParam(required = false) String status,
            @RequestParam(required = false) Long subscriptionId,
            @RequestParam(required = false) Long companyId,
            @RequestParam(required = false) String query,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        Pageable pageable = PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "startedAt"));
        return ResponseEntity.ok(reconciliationService.searchReconciliations(
                mode, status, subscriptionId, companyId, query, pageable));
    }

    @GetMapping("/{id}")
    @PreAuthorize("@supportSecurityEvaluator.canViewSubscriptions()")
    public ResponseEntity<SubscriptionReconciliationResponse> getReconciliationById(
            @PathVariable Long id) {
        return ResponseEntity.ok(reconciliationService.getReconciliationById(id));
    }

    @GetMapping("/stats")
    @PreAuthorize("@supportSecurityEvaluator.canViewSubscriptions()")
    public ResponseEntity<SubscriptionReconciliationStatsResponse> getStats() {
        return ResponseEntity.ok(reconciliationService.getStats());
    }

    @GetMapping("/discrepancies")
    @PreAuthorize("@supportSecurityEvaluator.canViewSubscriptions()")
    public ResponseEntity<Page<SubscriptionDiscrepancyResponse>> searchDiscrepancies(
            @RequestParam(required = false) String category,
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String severity,
            @RequestParam(required = false) Long subscriptionId,
            @RequestParam(required = false) String query,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        Pageable pageable = PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "createdAt"));
        return ResponseEntity.ok(reconciliationService.searchDiscrepancies(
                category, status, severity, subscriptionId, query, pageable));
    }

    @GetMapping("/discrepancies/{id}")
    @PreAuthorize("@supportSecurityEvaluator.canViewSubscriptions()")
    public ResponseEntity<SubscriptionDiscrepancyResponse> getDiscrepancyById(
            @PathVariable Long id) {
        return ResponseEntity.ok(reconciliationService.getDiscrepancyById(id));
    }

    @PostMapping("/discrepancies/{id}/remediate")
    @PreAuthorize("@supportSecurityEvaluator.canRemediateSubscription()")
    public ResponseEntity<SubscriptionDiscrepancyResponse> remediateDiscrepancy(
            @PathVariable Long id,
            @Valid @RequestBody RemediateDiscrepancyRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(reconciliationService.remediateDiscrepancy(id, request, principal));
    }

    @GetMapping("/{id}/audit-events")
    @PreAuthorize("@supportSecurityEvaluator.canViewSubscriptions()")
    public ResponseEntity<List<SubscriptionAuditEventDto>> getReconciliationAuditEvents(
            @PathVariable Long id) {
        return ResponseEntity.ok(auditService.getAuditEventsForReconciliation(id));
    }
}
