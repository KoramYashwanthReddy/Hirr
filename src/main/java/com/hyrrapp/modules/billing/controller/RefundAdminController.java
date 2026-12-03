package com.hyrrapp.modules.billing.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.modules.billing.entity.RefundEntity;
import com.hyrrapp.modules.billing.refund.RefundApprovalService;
import com.hyrrapp.modules.billing.refund.RefundOrchestrationService;
import com.hyrrapp.modules.billing.refund.dto.RefundApprovalRequestDto;
import com.hyrrapp.modules.billing.refund.dto.RefundMetricsDto;
import com.hyrrapp.modules.billing.refund.dto.RefundRequestDto;
import com.hyrrapp.modules.billing.refund.dto.RefundResponseDto;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@Slf4j
@RestController
@RequestMapping("/api/super-admin/billing/refunds")
@RequiredArgsConstructor
@PreAuthorize("hasAnyRole('SUPER_ADMIN', 'SYSTEM_ADMIN', 'ADMIN', 'FINANCE_ADMIN')")
public class RefundAdminController {

    private final RefundOrchestrationService orchestrationService;
    private final RefundApprovalService approvalService;

    @GetMapping("/metrics")
    public ResponseEntity<ApiResponse<RefundMetricsDto>> getMetrics() {
        RefundMetricsDto metrics = orchestrationService.getMetrics();
        return ResponseEntity.ok(ApiResponse.success("Refund metrics retrieved", metrics));
    }

    @GetMapping({"", "/list"})
    public ResponseEntity<ApiResponse<List<RefundResponseDto>>> listRefunds(
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String customerType,
            @RequestParam(required = false) String search) {
        List<RefundResponseDto> refunds = orchestrationService.filterRefunds(status, customerType, search);
        return ResponseEntity.ok(ApiResponse.success("Refunds list retrieved", refunds));
    }

    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse<RefundResponseDto>> getRefund(@PathVariable Long id) {
        RefundResponseDto refund = orchestrationService.getRefundById(id);
        return ResponseEntity.ok(ApiResponse.success("Refund details retrieved", refund));
    }

    @PostMapping("/request")
    public ResponseEntity<ApiResponse<RefundResponseDto>> createAdminRefund(
            @Valid @RequestBody RefundRequestDto requestDto,
            Authentication auth,
            HttpServletRequest request) {
        String actor = (auth != null) ? auth.getName() : "superadmin@hyrrapp.com";
        String ipAddress = request.getRemoteAddr();

        RefundResponseDto created = orchestrationService.requestRefund(requestDto, null, actor, ipAddress);
        return ResponseEntity.ok(ApiResponse.success("Admin refund initiated successfully", created));
    }

    @PostMapping("/{id}/approve")
    public ResponseEntity<ApiResponse<RefundResponseDto>> approveRefund(
            @PathVariable Long id,
            @RequestBody(required = false) RefundApprovalRequestDto body,
            Authentication auth) {
        String actor = (auth != null) ? auth.getName() : "superadmin@hyrrapp.com";
        String notes = (body != null) ? body.getNotes() : "Approved by administrator";

        RefundEntity approved = approvalService.approveRefund(id, notes, null, actor);

        // Immediately attempt provider submission for approved refund
        RefundResponseDto result = orchestrationService.submitApprovedRefund(approved.getId(), null, actor);
        return ResponseEntity.ok(ApiResponse.success("Refund approved and submitted to payment provider", result));
    }

    @PostMapping("/{id}/reject")
    public ResponseEntity<ApiResponse<RefundResponseDto>> rejectRefund(
            @PathVariable Long id,
            @RequestBody(required = false) RefundApprovalRequestDto body,
            Authentication auth) {
        String actor = (auth != null) ? auth.getName() : "superadmin@hyrrapp.com";
        String reason = (body != null && body.getNotes() != null && !body.getNotes().isBlank()) ?
                body.getNotes() : "Rejected by administrator";

        RefundEntity rejected = approvalService.rejectRefund(id, reason, null, actor);
        return ResponseEntity.ok(ApiResponse.success("Refund rejected and reservation released", orchestrationService.toDto(rejected)));
    }

    @PostMapping("/{id}/submit")
    public ResponseEntity<ApiResponse<RefundResponseDto>> submitRefund(
            @PathVariable Long id,
            Authentication auth) {
        String actor = (auth != null) ? auth.getName() : "superadmin@hyrrapp.com";
        RefundResponseDto result = orchestrationService.submitApprovedRefund(id, null, actor);
        return ResponseEntity.ok(ApiResponse.success("Refund submitted to payment provider", result));
    }

    @PostMapping("/{id}/reconcile")
    public ResponseEntity<ApiResponse<RefundResponseDto>> reconcileRefund(
            @PathVariable Long id,
            Authentication auth) {
        String actor = (auth != null) ? auth.getName() : "superadmin@hyrrapp.com";
        RefundResponseDto result = orchestrationService.reconcileRefund(id, null, actor);
        return ResponseEntity.ok(ApiResponse.success("Refund reconciliation completed", result));
    }
}
