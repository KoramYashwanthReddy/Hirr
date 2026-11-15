package com.hyrrapp.modules.support.billing.controller;

import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.support.billing.dto.SubscriptionAuditEventDto;
import com.hyrrapp.modules.support.billing.dto.SubscriptionInspectionResponse;
import com.hyrrapp.modules.support.billing.service.SupportSubscriptionAuditService;
import com.hyrrapp.modules.support.billing.service.SupportSubscriptionInspectionService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/support/billing/subscriptions")
@RequiredArgsConstructor
public class SupportSubscriptionInspectionController {

    private final SupportSubscriptionInspectionService inspectionService;
    private final SupportSubscriptionAuditService auditService;

    @GetMapping("/{id}/inspection")
    @PreAuthorize("@supportSecurityEvaluator.canInspectEntitlements()")
    public ResponseEntity<SubscriptionInspectionResponse> inspectSubscription(
            @PathVariable Long id,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(inspectionService.inspectSubscription(id, principal));
    }

    @GetMapping("/company/{companyId}/inspection")
    @PreAuthorize("@supportSecurityEvaluator.canInspectEntitlements()")
    public ResponseEntity<SubscriptionInspectionResponse> inspectSubscriptionByCompany(
            @PathVariable Long companyId,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(inspectionService.inspectSubscriptionByCompany(companyId, principal));
    }

    @GetMapping
    @PreAuthorize("@supportSecurityEvaluator.canViewSubscriptions()")
    public ResponseEntity<Page<SubscriptionInspectionResponse>> listSubscriptions(
            @RequestParam(required = false) String status,
            @RequestParam(required = false) Long companyId,
            @RequestParam(required = false) String query,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @AuthenticationPrincipal UserPrincipal principal) {
        Pageable pageable = PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "id"));
        return ResponseEntity.ok(inspectionService.listSubscriptions(status, companyId, query, pageable, principal));
    }

    @GetMapping("/{id}/audit-events")
    @PreAuthorize("@supportSecurityEvaluator.canViewSubscriptions()")
    public ResponseEntity<List<SubscriptionAuditEventDto>> getSubscriptionAuditEvents(
            @PathVariable Long id) {
        return ResponseEntity.ok(auditService.getAuditEventsForSubscription(id));
    }
}
