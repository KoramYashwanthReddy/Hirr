package com.hyrrapp.modules.support.billing.controller;

import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.support.billing.dto.*;
import com.hyrrapp.modules.support.billing.service.SupportPlanChangeRequestService;
import com.hyrrapp.modules.support.billing.service.SupportSubscriptionAuditService;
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
@RequestMapping("/api/v1/support/billing/plan-changes")
@RequiredArgsConstructor
public class SupportPlanChangeRequestController {

    private final SupportPlanChangeRequestService planChangeService;
    private final SupportSubscriptionAuditService auditService;

    @GetMapping("/preview")
    @PreAuthorize("@supportSecurityEvaluator.canViewSubscriptions()")
    public ResponseEntity<PlanChangePreviewResponse> previewPlanChange(
            @RequestParam Long subscriptionId,
            @RequestParam Long targetPlanId,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(planChangeService.previewPlanChange(subscriptionId, targetPlanId, principal));
    }

    @PostMapping
    @PreAuthorize("@supportSecurityEvaluator.canRequestPlanChange()")
    public ResponseEntity<PlanChangeRequestResponse> createPlanChangeRequest(
            @Valid @RequestBody CreateSupportPlanChangeRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(planChangeService.createPlanChangeRequest(request, principal));
    }

    @GetMapping
    @PreAuthorize("@supportSecurityEvaluator.canViewSubscriptions()")
    public ResponseEntity<Page<PlanChangeRequestResponse>> searchPlanChangeRequests(
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String changeType,
            @RequestParam(required = false) Long subscriptionId,
            @RequestParam(required = false) Long companyId,
            @RequestParam(required = false) String query,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @AuthenticationPrincipal UserPrincipal principal) {
        Pageable pageable = PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "createdAt"));
        return ResponseEntity.ok(planChangeService.searchPlanChangeRequests(
                status, changeType, subscriptionId, companyId, query, pageable));
    }

    @GetMapping("/{id}")
    @PreAuthorize("@supportSecurityEvaluator.canViewSubscriptions()")
    public ResponseEntity<PlanChangeRequestResponse> getPlanChangeRequestById(
            @PathVariable Long id) {
        return ResponseEntity.ok(planChangeService.getPlanChangeRequestById(id));
    }

    @PostMapping("/{id}/approve")
    @PreAuthorize("@supportSecurityEvaluator.canApprovePlanChange()")
    public ResponseEntity<PlanChangeRequestResponse> approvePlanChange(
            @PathVariable Long id,
            @Valid @RequestBody ApprovePlanChangeRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(planChangeService.approvePlanChange(id, request, principal));
    }

    @PostMapping("/{id}/reject")
    @PreAuthorize("@supportSecurityEvaluator.canApprovePlanChange()")
    public ResponseEntity<PlanChangeRequestResponse> rejectPlanChange(
            @PathVariable Long id,
            @Valid @RequestBody RejectPlanChangeRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(planChangeService.rejectPlanChange(id, request, principal));
    }

    @PostMapping("/{id}/cancel")
    @PreAuthorize("@supportSecurityEvaluator.canRequestPlanChange()")
    public ResponseEntity<PlanChangeRequestResponse> cancelPlanChange(
            @PathVariable Long id,
            @Valid @RequestBody CancelPlanChangeRequestDto request,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(planChangeService.cancelPlanChange(id, request, principal));
    }

    @PostMapping("/{id}/apply")
    @PreAuthorize("@supportSecurityEvaluator.canExecutePlanChange()")
    public ResponseEntity<PlanChangeRequestResponse> applyPlanChange(
            @PathVariable Long id,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(planChangeService.applyPlanChange(id, principal));
    }

    @GetMapping("/{id}/audit-events")
    @PreAuthorize("@supportSecurityEvaluator.canViewSubscriptions()")
    public ResponseEntity<List<SubscriptionAuditEventDto>> getPlanChangeAuditEvents(
            @PathVariable Long id) {
        return ResponseEntity.ok(auditService.getAuditEventsForPlanChange(id));
    }
}
