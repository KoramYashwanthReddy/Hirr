package com.hyrrapp.modules.support.billing.controller;

import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.support.billing.dto.RefundApprovalPolicyDto;
import com.hyrrapp.modules.support.billing.dto.RefundApprovalResponse;
import com.hyrrapp.modules.support.billing.dto.SubmitRefundApprovalRequest;
import com.hyrrapp.modules.support.billing.service.SupportRefundApprovalService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/support/billing/refund-approvals")
@RequiredArgsConstructor
public class SupportRefundApprovalController {

    private final SupportRefundApprovalService approvalService;

    @PostMapping("/{refundRequestId}")
    @PreAuthorize("@supportSecurityEvaluator.canApproveRefund()")
    public ResponseEntity<RefundApprovalResponse> submitApproval(
            @PathVariable Long refundRequestId,
            @Valid @RequestBody SubmitRefundApprovalRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(approvalService.submitApproval(refundRequestId, request, principal));
    }

    @GetMapping("/{refundRequestId}")
    @PreAuthorize("@supportSecurityEvaluator.canViewRefunds()")
    public ResponseEntity<List<RefundApprovalResponse>> getApprovalsForRequest(
            @PathVariable Long refundRequestId,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(approvalService.getApprovalsForRequest(refundRequestId, principal));
    }

    @GetMapping("/policies")
    @PreAuthorize("@supportSecurityEvaluator.canViewRefunds()")
    public ResponseEntity<List<RefundApprovalPolicyDto>> getApprovalPolicies(
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(approvalService.getApprovalPolicies(principal));
    }
}
