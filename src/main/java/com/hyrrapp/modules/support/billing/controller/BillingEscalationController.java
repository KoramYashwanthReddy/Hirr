package com.hyrrapp.modules.support.billing.controller;

import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.support.billing.dto.BillingEscalationResponse;
import com.hyrrapp.modules.support.billing.dto.CreateBillingEscalationRequest;
import com.hyrrapp.modules.support.billing.dto.ResolveBillingEscalationRequest;
import com.hyrrapp.modules.support.billing.service.BillingEscalationService;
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
public class BillingEscalationController {

    private final BillingEscalationService escalationService;

    @PostMapping("/cases/{caseId}/escalations")
    @PreAuthorize("@supportSecurity.canEscalateBillingCase()")
    public ResponseEntity<BillingEscalationResponse> escalateCase(
            @PathVariable Long caseId,
            @Valid @RequestBody CreateBillingEscalationRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        BillingEscalationResponse response = escalationService.escalateCase(caseId, request, principal);
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    @GetMapping("/cases/{caseId}/escalations")
    @PreAuthorize("@supportSecurity.canViewBillingCases()")
    public ResponseEntity<List<BillingEscalationResponse>> getEscalationsByCase(
            @PathVariable Long caseId) {
        return ResponseEntity.ok(escalationService.getEscalationsByCase(caseId));
    }

    @PostMapping("/escalations/{id}/resolve")
    @PreAuthorize("@supportSecurity.canEscalateBillingCase()")
    public ResponseEntity<BillingEscalationResponse> resolveEscalation(
            @PathVariable Long id,
            @Valid @RequestBody ResolveBillingEscalationRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(escalationService.resolveEscalation(id, request, principal));
    }
}
