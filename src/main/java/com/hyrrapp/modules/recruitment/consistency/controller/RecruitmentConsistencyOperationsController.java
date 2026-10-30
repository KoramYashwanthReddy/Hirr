package com.hyrrapp.modules.recruitment.consistency.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.recruitment.consistency.dto.*;
import com.hyrrapp.modules.recruitment.consistency.service.RecruitmentDistributedConsistencyService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * Operational Controller for Distributed Consistency, Reconciliation Sweeps, and Compensations (Module 31).
 */
@RestController
@RequestMapping({"/api/v1/recruiter/consistency", "/api/v1/admin/recruitment/consistency"})
@PreAuthorize("hasAnyRole('RECRUITER', 'COMPANY_ADMIN', 'COMPANY_OWNER', 'ADMIN', 'SUPER_ADMIN')")
@RequiredArgsConstructor
@Slf4j
public class RecruitmentConsistencyOperationsController {

    private final RecruitmentDistributedConsistencyService consistencyService;

    /**
     * Reports health telemetry across distributed recruitment workflows and Sagas.
     */
    @GetMapping({"/health", "/status"})
    public ResponseEntity<ApiResponse<DistributedWorkflowHealthDto>> getWorkflowHealth(
            @RequestParam(required = false) Long companyId
    ) {
        DistributedWorkflowHealthDto health = consistencyService.getWorkflowHealth(companyId);
        return ResponseEntity.ok(ApiResponse.success(health));
    }

    /**
     * Lists recent reconciliation findings and discrepancies for operator review.
     */
    @GetMapping("/discrepancies")
    public ResponseEntity<ApiResponse<List<ReconciliationDiscrepancyDto>>> getDiscrepancies(
            @RequestParam(required = false) Long companyId
    ) {
        List<ReconciliationDiscrepancyDto> list = consistencyService.getRecentDiscrepancies(companyId);
        return ResponseEntity.ok(ApiResponse.success(list));
    }

    /**
     * Triggers an automated reconciliation sweep across all three real recruitment workflows.
     */
    @PostMapping("/reconcile/sweep")
    public ResponseEntity<ApiResponse<ReconciliationSummaryDto>> executeReconciliationSweep(
            @RequestParam(required = false) Long companyId,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        String operator = principal != null ? principal.getUsername() : "RECRUITER";
        ReconciliationSummaryDto summary = consistencyService.executeReconciliationSweep(companyId, operator);
        return ResponseEntity.ok(ApiResponse.success(summary));
    }

    /**
     * Reconciles a single JobOffer acceptance against downstream PreHireWorkflow staging.
     */
    @PostMapping("/reconcile/offer/{offerId}")
    public ResponseEntity<ApiResponse<ReconciliationDiscrepancyDto>> reconcileOffer(
            @PathVariable Long offerId,
            @RequestParam(required = false) Long companyId,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        String operator = principal != null ? principal.getUsername() : "RECRUITER";
        ReconciliationDiscrepancyDto dto = consistencyService.reconcileOfferAcceptance(companyId, offerId, operator);
        return ResponseEntity.ok(ApiResponse.success(dto));
    }

    /**
     * Reconciles a single FinalHiringConfirmation against target JobApplication status.
     */
    @PostMapping("/reconcile/hiring/{confirmationId}")
    public ResponseEntity<ApiResponse<ReconciliationDiscrepancyDto>> reconcileHiring(
            @PathVariable Long confirmationId,
            @RequestParam(required = false) Long companyId,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        String operator = principal != null ? principal.getUsername() : "RECRUITER";
        ReconciliationDiscrepancyDto dto = consistencyService.reconcileFinalHiring(companyId, confirmationId, operator);
        return ResponseEntity.ok(ApiResponse.success(dto));
    }

    /**
     * Reconciles a scheduled Interview against external calendar sync mappings.
     */
    @PostMapping("/reconcile/interview/{interviewId}")
    public ResponseEntity<ApiResponse<ReconciliationDiscrepancyDto>> reconcileInterview(
            @PathVariable Long interviewId,
            @RequestParam(required = false) Long companyId,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        String operator = principal != null ? principal.getUsername() : "RECRUITER";
        ReconciliationDiscrepancyDto dto = consistencyService.reconcileInterviewCalendarSync(companyId, interviewId, operator);
        return ResponseEntity.ok(ApiResponse.success(dto));
    }

    /**
     * Executes an authorized compensating action for interview cancellation.
     */
    @PostMapping("/compensate/interview/{interviewId}")
    public ResponseEntity<ApiResponse<CompensationResultDto>> compensateInterview(
            @PathVariable Long interviewId,
            @RequestParam(defaultValue = "Recruiter requested interview cancellation") String reason,
            @RequestParam(required = false) Long companyId,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        String operator = principal != null ? principal.getUsername() : "RECRUITER";
        CompensationResultDto result = consistencyService.compensateInterviewCancellation(companyId, interviewId, reason, operator);
        return ResponseEntity.ok(ApiResponse.success(result));
    }

    /**
     * Executes an authorized compensating action for pre-acceptance offer retraction.
     */
    @PostMapping("/compensate/offer/{offerId}")
    public ResponseEntity<ApiResponse<CompensationResultDto>> compensateOffer(
            @PathVariable Long offerId,
            @RequestParam(defaultValue = "Recruiter retracted offer before candidate response") String reason,
            @RequestParam(required = false) Long companyId,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        String operator = principal != null ? principal.getUsername() : "RECRUITER";
        CompensationResultDto result = consistencyService.compensateOfferRetraction(companyId, offerId, reason, operator);
        return ResponseEntity.ok(ApiResponse.success(result));
    }
}

