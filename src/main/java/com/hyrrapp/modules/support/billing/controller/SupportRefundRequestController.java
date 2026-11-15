package com.hyrrapp.modules.support.billing.controller;

import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.support.billing.dto.*;
import com.hyrrapp.modules.support.billing.service.SupportRefundAuditService;
import com.hyrrapp.modules.support.billing.service.SupportRefundRequestService;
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
@RequestMapping("/api/v1/support/billing/refund-requests")
@RequiredArgsConstructor
public class SupportRefundRequestController {

    private final SupportRefundRequestService refundRequestService;
    private final SupportRefundAuditService auditService;

    @PostMapping
    @PreAuthorize("@supportSecurityEvaluator.canRequestRefund()")
    public ResponseEntity<RefundRequestResponse> createRefundRequest(
            @Valid @RequestBody CreateSupportRefundRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(refundRequestService.createRefundRequest(request, principal));
    }

    @GetMapping
    @PreAuthorize("@supportSecurityEvaluator.canViewRefunds()")
    public ResponseEntity<Page<RefundRequestResponse>> searchRefundRequests(
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String category,
            @RequestParam(required = false) Long customerId,
            @RequestParam(required = false) Long transactionId,
            @RequestParam(required = false) String query,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @AuthenticationPrincipal UserPrincipal principal) {
        Pageable pageable = PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "createdAt"));
        return ResponseEntity.ok(refundRequestService.searchRefundRequests(
                status, category, customerId, transactionId, query, pageable, principal));
    }

    @GetMapping("/stats")
    @PreAuthorize("@supportSecurityEvaluator.canViewRefunds()")
    public ResponseEntity<RefundDisputeStatsResponse> getStats(
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(refundRequestService.getStats(principal));
    }

    @GetMapping("/{id}")
    @PreAuthorize("@supportSecurityEvaluator.canViewRefunds()")
    public ResponseEntity<RefundRequestResponse> getRefundRequestById(
            @PathVariable Long id,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(refundRequestService.getRefundRequestById(id, principal));
    }

    @GetMapping("/reference/{reference}")
    @PreAuthorize("@supportSecurityEvaluator.canViewRefunds()")
    public ResponseEntity<RefundRequestResponse> getRefundRequestByReference(
            @PathVariable String reference,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(refundRequestService.getRefundRequestByReference(reference, principal));
    }

    @GetMapping("/eligibility/{transactionId}")
    @PreAuthorize("@supportSecurityEvaluator.canViewRefunds()")
    public ResponseEntity<RefundEligibilityAssessmentDto> assessEligibility(
            @PathVariable Long transactionId,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(refundRequestService.assessEligibility(transactionId, principal));
    }

    @PostMapping("/{id}/cancel")
    @PreAuthorize("@supportSecurityEvaluator.canRequestRefund()")
    public ResponseEntity<RefundRequestResponse> cancelRefundRequest(
            @PathVariable Long id,
            @Valid @RequestBody CancelRefundRequestDto cancelDto,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(refundRequestService.cancelRefundRequest(id, cancelDto, principal));
    }

    @GetMapping("/{id}/audit-events")
    @PreAuthorize("@supportSecurityEvaluator.canViewRefunds()")
    public ResponseEntity<List<RefundAuditEventDto>> getRefundAuditEvents(
            @PathVariable Long id) {
        return ResponseEntity.ok(auditService.getRefundAuditEvents(id));
    }
}
