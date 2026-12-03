package com.hyrrapp.modules.referral.dispute.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.modules.referral.dispute.dto.*;
import com.hyrrapp.modules.referral.dispute.enums.DisputeCategory;
import com.hyrrapp.modules.referral.dispute.enums.DisputeStatus;
import com.hyrrapp.modules.referral.dispute.service.ReferralCreditAdjustmentService;
import com.hyrrapp.modules.referral.dispute.service.ReferralDisputeService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.util.List;

/**
 * Super Admin Referral Dispute Resolution & Authorized Credit Adjustment Controller (Module 87).
 * Provides cross-tenant operational dispute investigation, authoritative evidence dossiers,
 * reviewer assignment, structured inquiries, explicit resolution outcomes, and authorized credit adjustments.
 */
@Slf4j
@RestController
@RequestMapping({"/api/v1/superadmin/referrals/disputes", "/api/superadmin/referrals/disputes"})
@RequiredArgsConstructor
@PreAuthorize("hasRole('SUPER_ADMIN') or hasRole('SYSTEM_ADMIN') or hasRole('ADMIN') or hasAuthority('REFERRAL_DISPUTE_INVESTIGATE')")
public class SuperAdminReferralDisputeController {

    private final ReferralDisputeService disputeService;
    private final ReferralCreditAdjustmentService creditAdjustmentService;

    @GetMapping("/metrics")
    public ResponseEntity<ApiResponse<DisputeMetricsDto>> getMetrics(Authentication authentication) {
        log.debug("SuperAdmin dispute metrics requested");
        DisputeMetricsDto metrics = disputeService.getDisputeMetrics(authentication);
        return ResponseEntity.ok(ApiResponse.success("Dispute metrics retrieved successfully", metrics));
    }

    @GetMapping("/queue")
    public ResponseEntity<ApiResponse<Page<ReferralDisputeSummaryDto>>> searchQueue(
            @RequestParam(required = false) DisputeStatus status,
            @RequestParam(required = false) DisputeCategory category,
            @RequestParam(required = false) Long companyId,
            @RequestParam(required = false) Long assignedToUserId,
            @RequestParam(required = false) String query,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime startDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime endDate,
            @PageableDefault(size = 20, sort = "createdAt", direction = Sort.Direction.DESC) Pageable pageable,
            Authentication authentication
    ) {
        log.debug("SuperAdmin search disputes: status={}, category={}, companyId={}, assignedTo={}",
                status, category, companyId, assignedToUserId);
        Page<ReferralDisputeSummaryDto> page = disputeService.searchSuperAdminQueue(
                status, category, companyId, assignedToUserId, query, startDate, endDate, pageable, authentication);
        return ResponseEntity.ok(ApiResponse.success("Dispute queue retrieved successfully", page));
    }

    @GetMapping("/{disputeReference}")
    public ResponseEntity<ApiResponse<ReferralDisputeDetailDto>> getDisputeDetail(
            @PathVariable String disputeReference,
            Authentication authentication
    ) {
        log.debug("SuperAdmin get dispute detail: ref={}", disputeReference);
        ReferralDisputeDetailDto detail = disputeService.getDisputeDetail(disputeReference, authentication);
        return ResponseEntity.ok(ApiResponse.success("Dispute detail retrieved successfully", detail));
    }

    @GetMapping("/{disputeReference}/evidence")
    public ResponseEntity<ApiResponse<DisputeEvidenceDossierDto>> getEvidenceDossier(
            @PathVariable String disputeReference,
            Authentication authentication
    ) {
        log.debug("SuperAdmin get dispute evidence dossier: ref={}", disputeReference);
        DisputeEvidenceDossierDto dossier = disputeService.getDisputeEvidence(disputeReference, authentication);
        return ResponseEntity.ok(ApiResponse.success("Dispute evidence dossier retrieved successfully", dossier));
    }

    @PostMapping("/{disputeReference}/assign")
    public ResponseEntity<ApiResponse<ReferralDisputeDetailDto>> assignInvestigator(
            @PathVariable String disputeReference,
            @Valid @RequestBody AssignDisputeRequest request,
            Authentication authentication
    ) {
        log.info("SuperAdmin assign dispute ref={} to user #{}", disputeReference, request.getAssignedToUserId());
        ReferralDisputeDetailDto updated = disputeService.assignInvestigator(disputeReference, request, authentication);
        return ResponseEntity.ok(ApiResponse.success("Investigator assigned successfully", updated));
    }

    @PostMapping("/{disputeReference}/status")
    public ResponseEntity<ApiResponse<ReferralDisputeDetailDto>> updateStatus(
            @PathVariable String disputeReference,
            @Valid @RequestBody UpdateDisputeStatusRequest request,
            Authentication authentication
    ) {
        log.info("SuperAdmin update dispute ref={} status to {}", disputeReference, request.getTargetStatus());
        ReferralDisputeDetailDto updated = disputeService.updateStatus(disputeReference, request, authentication);
        return ResponseEntity.ok(ApiResponse.success("Dispute status updated successfully", updated));
    }

    @PostMapping("/{disputeReference}/request-information")
    public ResponseEntity<ApiResponse<ReferralDisputeDetailDto>> requestInformation(
            @PathVariable String disputeReference,
            @Valid @RequestBody RequestDisputeInformationRequest request,
            Authentication authentication
    ) {
        log.info("SuperAdmin request information for dispute ref={}", disputeReference);
        ReferralDisputeDetailDto updated = disputeService.requestInformation(disputeReference, request, authentication);
        return ResponseEntity.ok(ApiResponse.success("Information request submitted successfully", updated));
    }

    @PostMapping("/{disputeReference}/escalate")
    public ResponseEntity<ApiResponse<ReferralDisputeDetailDto>> escalateDispute(
            @PathVariable String disputeReference,
            @RequestParam(required = false) String notes,
            Authentication authentication
    ) {
        log.info("SuperAdmin escalate dispute ref={}", disputeReference);
        ReferralDisputeDetailDto updated = disputeService.escalateDispute(disputeReference, notes, authentication);
        return ResponseEntity.ok(ApiResponse.success("Dispute escalated successfully", updated));
    }

    @PostMapping("/{disputeReference}/resolve")
    public ResponseEntity<ApiResponse<ReferralDisputeDetailDto>> resolveDispute(
            @PathVariable String disputeReference,
            @Valid @RequestBody ResolveDisputeRequest request,
            Authentication authentication
    ) {
        log.info("SuperAdmin resolve dispute ref={} with outcome={}", disputeReference, request.getOutcome());
        ReferralDisputeDetailDto updated = disputeService.resolveDispute(disputeReference, request, authentication);
        return ResponseEntity.ok(ApiResponse.success("Dispute resolved successfully", updated));
    }

    @PostMapping("/{disputeReference}/reject")
    public ResponseEntity<ApiResponse<ReferralDisputeDetailDto>> rejectDispute(
            @PathVariable String disputeReference,
            @RequestParam String rationale,
            Authentication authentication
    ) {
        log.info("SuperAdmin reject dispute ref={}", disputeReference);
        ReferralDisputeDetailDto updated = disputeService.rejectDispute(disputeReference, rationale, authentication);
        return ResponseEntity.ok(ApiResponse.success("Dispute rejected successfully", updated));
    }

    @PostMapping("/{disputeReference}/reopen")
    public ResponseEntity<ApiResponse<ReferralDisputeDetailDto>> reopenDispute(
            @PathVariable String disputeReference,
            @Valid @RequestBody ReopenDisputeRequest request,
            Authentication authentication
    ) {
        log.info("SuperAdmin reopen dispute ref={}", disputeReference);
        ReferralDisputeDetailDto updated = disputeService.reopenDispute(disputeReference, request, authentication);
        return ResponseEntity.ok(ApiResponse.success("Dispute reopened successfully", updated));
    }

    @PostMapping("/{disputeReference}/close")
    public ResponseEntity<ApiResponse<ReferralDisputeDetailDto>> closeDispute(
            @PathVariable String disputeReference,
            @RequestParam(required = false) String notes,
            Authentication authentication
    ) {
        log.info("SuperAdmin close dispute ref={}", disputeReference);
        ReferralDisputeDetailDto updated = disputeService.closeDispute(disputeReference, notes, authentication);
        return ResponseEntity.ok(ApiResponse.success("Dispute closed successfully", updated));
    }

    // =========================================================================
    // Credit Adjustments Workflow Endpoints
    // =========================================================================

    @PostMapping("/{disputeReference}/adjustments")
    public ResponseEntity<ApiResponse<CreditAdjustmentDto>> requestAdjustment(
            @PathVariable String disputeReference,
            @Valid @RequestBody CreateCreditAdjustmentRequest request,
            Authentication authentication
    ) {
        log.info("SuperAdmin request credit adjustment for dispute ref={}: delta={}",
                disputeReference, request.getCreditDelta());
        CreditAdjustmentDto dto = creditAdjustmentService.requestAdjustment(disputeReference, request, authentication);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success("Credit adjustment requested successfully", dto));
    }

    @GetMapping("/{disputeReference}/adjustments")
    public ResponseEntity<ApiResponse<List<CreditAdjustmentDto>>> getDisputeAdjustments(
            @PathVariable String disputeReference,
            Authentication authentication
    ) {
        log.debug("SuperAdmin get adjustments for dispute ref={}", disputeReference);
        List<CreditAdjustmentDto> list = creditAdjustmentService.getAdjustmentsForDispute(disputeReference, authentication);
        return ResponseEntity.ok(ApiResponse.success("Adjustments retrieved successfully", list));
    }

    @PostMapping("/adjustments/{adjustmentReference}/authorize")
    public ResponseEntity<ApiResponse<CreditAdjustmentDto>> authorizeAdjustment(
            @PathVariable String adjustmentReference,
            @Valid @RequestBody(required = false) AuthorizeAdjustmentRequest request,
            Authentication authentication
    ) {
        log.info("SuperAdmin authorize credit adjustment ref={}", adjustmentReference);
        CreditAdjustmentDto dto = creditAdjustmentService.authorizeAdjustment(adjustmentReference, request, authentication);
        return ResponseEntity.ok(ApiResponse.success("Credit adjustment authorized successfully", dto));
    }

    @PostMapping("/adjustments/{adjustmentReference}/execute")
    @PreAuthorize("hasRole('SUPER_ADMIN') or hasRole('SYSTEM_ADMIN') or hasRole('ADMIN') or hasAuthority('REFERRAL_CREDIT_ADJUST')")
    public ResponseEntity<ApiResponse<CreditAdjustmentDto>> executeAdjustment(
            @PathVariable String adjustmentReference,
            @Valid @RequestBody(required = false) ExecuteAdjustmentRequest request,
            Authentication authentication
    ) {
        log.info("SuperAdmin execute credit adjustment ref={}", adjustmentReference);
        CreditAdjustmentDto dto = creditAdjustmentService.executeAdjustment(adjustmentReference, request, authentication);
        return ResponseEntity.ok(ApiResponse.success("Credit adjustment executed successfully on immutable ledger", dto));
    }

    @PostMapping("/adjustments/{adjustmentReference}/cancel")
    public ResponseEntity<ApiResponse<CreditAdjustmentDto>> cancelAdjustment(
            @PathVariable String adjustmentReference,
            @RequestParam(required = false) String cancellationReason,
            Authentication authentication
    ) {
        log.info("SuperAdmin cancel credit adjustment ref={}", adjustmentReference);
        CreditAdjustmentDto dto = creditAdjustmentService.cancelAdjustment(adjustmentReference, cancellationReason, authentication);
        return ResponseEntity.ok(ApiResponse.success("Credit adjustment cancelled successfully", dto));
    }
}

