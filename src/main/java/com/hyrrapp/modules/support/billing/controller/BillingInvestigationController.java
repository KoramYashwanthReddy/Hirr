package com.hyrrapp.modules.support.billing.controller;

import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.support.billing.dto.BillingInvestigationResponse;
import com.hyrrapp.modules.support.billing.dto.CreateBillingInvestigationRequest;
import com.hyrrapp.modules.support.billing.dto.SubscriptionDiagnosticSummaryDto;
import com.hyrrapp.modules.support.billing.service.BillingInvestigationService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@Slf4j
@RestController
@RequestMapping("/api/v1/support/billing")
@RequiredArgsConstructor
public class BillingInvestigationController {

    private final BillingInvestigationService investigationService;

    @PostMapping("/cases/{caseId}/investigations")
    @PreAuthorize("@supportSecurity.canInvestigateBilling()")
    public ResponseEntity<BillingInvestigationResponse> recordInvestigation(
            @PathVariable Long caseId,
            @Valid @RequestBody CreateBillingInvestigationRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        BillingInvestigationResponse response = investigationService.recordInvestigation(caseId, request, principal);
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    @GetMapping("/cases/{caseId}/investigations")
    @PreAuthorize("@supportSecurity.canViewBillingCases()")
    public ResponseEntity<List<BillingInvestigationResponse>> getInvestigationsByCase(
            @PathVariable Long caseId) {
        return ResponseEntity.ok(investigationService.getInvestigationsByCase(caseId));
    }

    @GetMapping("/subscriptions/{subscriptionId}/diagnose")
    @PreAuthorize("@supportSecurity.canViewBillingCases()")
    public ResponseEntity<SubscriptionDiagnosticSummaryDto> diagnoseSubscription(
            @PathVariable Long subscriptionId) {
        return ResponseEntity.ok(investigationService.diagnoseSubscription(subscriptionId));
    }
}
